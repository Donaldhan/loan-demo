package com.loandemo.ledger;

import com.loandemo.common.error.DomainException;
import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * 复式记账核心：
 * 1. 幂等键唯一约束；
 * 2. 同一本地事务内写入交易头、分录、余额投影；
 * 3. 按币种校验借方合计 = 贷方合计；
 * 4. 余额行按 accountId 固定顺序加锁，降低死锁风险；
 * 5. 错误账务只能冲正，不能修改历史分录。
 */
@Service
public class LedgerService {

    private final LedgerAccountRepository accountRepository;
    private final LedgerAccountBalanceRepository balanceRepository;
    private final GlControlBalanceRepository controlRepository;
    private final LedgerTransactionRepository transactionRepository;
    private final LedgerEntryRepository entryRepository;
    private final BusinessClock clock;

    public LedgerService(LedgerAccountRepository accountRepository,
                         LedgerAccountBalanceRepository balanceRepository,
                         GlControlBalanceRepository controlRepository,
                         LedgerTransactionRepository transactionRepository,
                         LedgerEntryRepository entryRepository,
                         BusinessClock clock) {
        this.accountRepository = accountRepository;
        this.balanceRepository = balanceRepository;
        this.controlRepository = controlRepository;
        this.transactionRepository = transactionRepository;
        this.entryRepository = entryRepository;
        this.clock = clock;
    }

    @Transactional
    public void ensurePlatformAccounts(String currency) {
        Instant now = clock.now();
        for (AccountCode code : AccountCode.values()) {
            ensureAccount(code, currency, null, now);
        }
    }

    @Transactional
    public String post(PostingCommand command) {
        Optional<LedgerTransaction> existing = transactionRepository.findByIdempotencyKey(command.idempotencyKey());
        if (existing.isPresent()) {
            return existing.get().getId();
        }
        validate(command);

        Instant now = clock.now();
        LedgerTransaction transaction = transactionRepository.save(LedgerTransaction.init(
                Ids.uuid(),
                Ids.businessNo("LT"),
                command.businessType(),
                command.businessId(),
                command.idempotencyKey(),
                command.currency(),
                command.effectiveAt(),
                null,
                now
        ));

        Map<String, LedgerAccount> accounts = new HashMap<>();
        Map<String, long[]> perAccount = new TreeMap<>();
        Map<AccountCode, long[]> perCode = new EnumMap<>(AccountCode.class);
        List<LedgerEntry> entries = new ArrayList<>();

        for (PostingLine line : command.lines()) {
            LedgerAccount account = ensureAccount(line.accountCode(), command.currency(), command.loanId(), now);
            accounts.put(account.getId(), account);
            entries.add(LedgerEntry.create(
                    Ids.uuid(),
                    transaction.getId(),
                    account.getId(),
                    line.direction(),
                    line.amountMinor(),
                    command.currency(),
                    command.customerId(),
                    command.loanId(),
                    now
            ));
            long[] accountTotals = perAccount.computeIfAbsent(account.getId(), key -> new long[2]);
            long[] codeTotals = perCode.computeIfAbsent(line.accountCode(), key -> new long[2]);
            int index = line.direction() == EntryDirection.DEBIT ? 0 : 1;
            accountTotals[index] += line.amountMinor();
            codeTotals[index] += line.amountMinor();
        }

        entryRepository.saveAll(entries);
        applyBalances(perAccount, accounts, now);
        applyControlBalances(perCode, command.currency(), now);

        transaction.markPosted();
        transactionRepository.save(transaction);
        return transaction.getId();
    }

    @Transactional
    public String reverse(String transactionId, String idempotencyKey, String reason) {
        LedgerTransaction original = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new DomainException("LEDGER_TX_NOT_FOUND", "ledger transaction not found: " + transactionId));
        Optional<LedgerTransaction> existingReversal = transactionRepository.findByReversalOfTransactionId(transactionId);
        if (existingReversal.isPresent()) {
            return existingReversal.get().getId();
        }
        List<LedgerEntry> originalEntries = entryRepository.findByTransactionId(transactionId);
        if (originalEntries.isEmpty()) {
            throw new DomainException("LEDGER_TX_HAS_NO_ENTRY", "transaction has no entries: " + transactionId);
        }

        Instant now = clock.now();
        LedgerTransaction reversal = transactionRepository.save(LedgerTransaction.init(
                Ids.uuid(),
                Ids.businessNo("LT"),
                original.getBusinessType() + "_REVERSAL",
                original.getBusinessId(),
                idempotencyKey,
                original.getCurrency(),
                original.getEffectiveAt(),
                original.getId(),
                now
        ));

        Set<String> accountIds = new HashSet<>();
        Map<String, long[]> perAccount = new TreeMap<>();
        Map<AccountCode, long[]> perCode = new EnumMap<>(AccountCode.class);
        List<LedgerEntry> reversalEntries = new ArrayList<>();

        for (LedgerEntry entry : originalEntries) {
            accountIds.add(entry.getAccountId());
            EntryDirection direction = entry.getDirection() == EntryDirection.DEBIT
                    ? EntryDirection.CREDIT
                    : EntryDirection.DEBIT;
            reversalEntries.add(LedgerEntry.create(
                    Ids.uuid(),
                    reversal.getId(),
                    entry.getAccountId(),
                    direction,
                    entry.getAmountMinor(),
                    entry.getCurrency(),
                    entry.getCustomerId(),
                    entry.getLoanId(),
                    now
            ));
            long[] totals = perAccount.computeIfAbsent(entry.getAccountId(), key -> new long[2]);
            totals[direction == EntryDirection.DEBIT ? 0 : 1] += entry.getAmountMinor();
        }

        Map<String, LedgerAccount> accounts = new HashMap<>();
        for (LedgerAccount account : accountRepository.findAllById(accountIds)) {
            accounts.put(account.getId(), account);
            long[] totals = perAccount.getOrDefault(account.getId(), new long[2]);
            long[] codeTotals = perCode.computeIfAbsent(account.getAccountCode(), key -> new long[2]);
            codeTotals[0] += totals[0];
            codeTotals[1] += totals[1];
        }

        entryRepository.saveAll(reversalEntries);
        applyBalances(perAccount, accounts, now);
        applyControlBalances(perCode, original.getCurrency(), now);

        original.markReversed();
        transactionRepository.save(original);
        return reversal.getId();
    }

    /**
     * 从已入账分录重建全部余额投影与总账控制余额，用于对账自动修复。
     */
    @Transactional
    public RebuildResult rebuildBalances() {
        Instant now = clock.now();
        List<LedgerAccount> accounts = accountRepository.findAll();
        List<LedgerEntry> entries = entryRepository.findAll();

        Map<String, long[]> totalsByAccount = new HashMap<>();
        for (LedgerEntry entry : entries) {
            long[] totals = totalsByAccount.computeIfAbsent(entry.getAccountId(), key -> new long[2]);
            totals[entry.getDirection() == EntryDirection.DEBIT ? 0 : 1] += entry.getAmountMinor();
        }

        Map<AccountCode, long[]> totalsByCode = new EnumMap<>(AccountCode.class);
        for (LedgerAccount account : accounts) {
            long[] totals = totalsByAccount.getOrDefault(account.getId(), new long[2]);
            LedgerAccountBalance balance = balanceRepository.findByAccountId(account.getId())
                    .orElseGet(() -> balanceRepository.save(
                            LedgerAccountBalance.empty(Ids.uuid(), account.getId(), account.getCurrency(), now)));
            balance.reset(totals[0], totals[1], account.getNormalSide(), now);
            balanceRepository.save(balance);

            long[] codeTotals = totalsByCode.computeIfAbsent(account.getAccountCode(), key -> new long[2]);
            codeTotals[0] += totals[0];
            codeTotals[1] += totals[1];
        }

        for (AccountCode code : AccountCode.values()) {
            long[] totals = totalsByCode.getOrDefault(code, new long[2]);
            String currency = totalsByCode.containsKey(code) ? currencyOf(accounts, code) : "PHP";
            final String targetCurrency = currency;
            GlControlBalance control = controlRepository
                    .findByAccountCodeAndCurrency(code, targetCurrency)
                    .orElseGet(() -> controlRepository.save(
                            GlControlBalance.empty(Ids.uuid(), code, targetCurrency, now)));
            control.reset(totals[0], totals[1], now);
            controlRepository.save(control);
        }
        return new RebuildResult(accounts.size(), AccountCode.values().length);
    }

    public LedgerAccountBalance balanceOf(String accountId) {
        return balanceRepository.findByAccountId(accountId)
                .orElseThrow(() -> new DomainException("LEDGER_BALANCE_NOT_FOUND", "balance not found for account: " + accountId));
    }

    public List<LedgerEntry> entriesOf(String transactionId) {
        return entryRepository.findByTransactionId(transactionId);
    }

    public LedgerTransaction requireTransaction(String transactionId) {
        return transactionRepository.findById(transactionId)
                .orElseThrow(() -> new DomainException("LEDGER_TX_NOT_FOUND", "ledger transaction not found: " + transactionId));
    }

    private void validate(PostingCommand command) {
        if (command.lines().size() < 2) {
            throw new DomainException("LEDGER_ENTRY_TOO_FEW", "a ledger transaction requires at least two entries");
        }
        long debit = 0L;
        long credit = 0L;
        for (PostingLine line : command.lines()) {
            if (line.amountMinor() <= 0) {
                throw new DomainException("LEDGER_AMOUNT_INVALID", "ledger amount must be positive");
            }
            if (line.direction() == EntryDirection.DEBIT) {
                debit = Math.addExact(debit, line.amountMinor());
            } else {
                credit = Math.addExact(credit, line.amountMinor());
            }
        }
        if (debit != credit) {
            throw new DomainException("LEDGER_NOT_BALANCED",
                    "debit " + debit + " != credit " + credit + " for currency " + command.currency());
        }
    }

    private LedgerAccount ensureAccount(AccountCode code, String currency, String loanId, Instant now) {
        OwnerType ownerType = (code.isSubLedger() && loanId != null) ? OwnerType.LOAN : OwnerType.PLATFORM;
        String ownerId = ownerType == OwnerType.LOAN ? loanId : "PLATFORM";
        return accountRepository
                .findByAccountCodeAndOwnerTypeAndOwnerIdAndCurrency(code, ownerType, ownerId, currency)
                .orElseGet(() -> accountRepository.save(
                        LedgerAccount.create(Ids.uuid(), code, currency, ownerType, ownerId,
                                ownerType == OwnerType.LOAN ? loanId : null, now)
                ));
    }

    private void applyBalances(Map<String, long[]> perAccount,
                               Map<String, LedgerAccount> accounts,
                               Instant now) {
        for (Map.Entry<String, long[]> item : perAccount.entrySet()) {
            LedgerAccount account = accounts.get(item.getKey());
            long[] totals = item.getValue();
            LedgerAccountBalance balance = balanceRepository.findByAccountIdForUpdate(account.getId())
                    .orElseGet(() -> balanceRepository.save(
                            LedgerAccountBalance.empty(Ids.uuid(), account.getId(), account.getCurrency(), now)));
            balance.apply(totals[0], totals[1], account.getNormalSide(), now);
            balanceRepository.save(balance);
        }
    }

    private void applyControlBalances(Map<AccountCode, long[]> perCode, String currency, Instant now) {
        for (Map.Entry<AccountCode, long[]> item : perCode.entrySet()) {
            long[] totals = item.getValue();
            GlControlBalance control = controlRepository
                    .findByAccountCodeAndCurrencyForUpdate(item.getKey(), currency)
                    .orElseGet(() -> controlRepository.save(
                            GlControlBalance.empty(Ids.uuid(), item.getKey(), currency, now)));
            control.apply(totals[0], totals[1], now);
            controlRepository.save(control);
        }
    }

    private String currencyOf(List<LedgerAccount> accounts, AccountCode code) {
        return accounts.stream()
                .filter(account -> account.getAccountCode() == code)
                .map(LedgerAccount::getCurrency)
                .findFirst()
                .orElse("PHP");
    }

    public record RebuildResult(int accountCount, int controlCount) {
    }
}
