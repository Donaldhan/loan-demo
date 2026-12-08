package com.loandemo.ledger;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class LedgerQueryService {

    private static final Set<String> PAYMENT_BUSINESS_TYPES = Set.of("LOAN_DISBURSEMENT", "LOAN_REPAYMENT");

    private final LedgerAccountRepository accountRepository;
    private final LedgerAccountBalanceRepository balanceRepository;
    private final GlControlBalanceRepository controlRepository;
    private final LedgerTransactionRepository transactionRepository;
    private final LedgerEntryRepository entryRepository;

    public LedgerQueryService(LedgerAccountRepository accountRepository,
                              LedgerAccountBalanceRepository balanceRepository,
                              GlControlBalanceRepository controlRepository,
                              LedgerTransactionRepository transactionRepository,
                              LedgerEntryRepository entryRepository) {
        this.accountRepository = accountRepository;
        this.balanceRepository = balanceRepository;
        this.controlRepository = controlRepository;
        this.transactionRepository = transactionRepository;
        this.entryRepository = entryRepository;
    }

    public List<ControlBalanceView> controlBalances() {
        return controlRepository.findAll().stream()
                .map(balance -> new ControlBalanceView(
                        balance.getAccountCode().name(),
                        balance.getCurrency(),
                        balance.getBalanceMinor(),
                        balance.getUpdatedAt()))
                .toList();
    }

    public List<SubledgerBalanceView> subledgerBalances() {
        Map<String, Long> totals = new HashMap<>();
        Map<String, Instant> updatedAt = new HashMap<>();
        for (LedgerAccount account : accountRepository.findAll()) {
            balanceRepository.findByAccountId(account.getId()).ifPresent(balance -> {
                String code = account.getAccountCode().name();
                totals.merge(code, balance.getBalanceMinor(), Long::sum);
                updatedAt.merge(code, balance.getUpdatedAt(), (left, right) -> left.isAfter(right) ? left : right);
            });
        }
        return totals.entrySet().stream()
                .map(entry -> new SubledgerBalanceView(
                        entry.getKey(),
                        "PHP",
                        entry.getValue(),
                        updatedAt.getOrDefault(entry.getKey(), Instant.EPOCH)))
                .toList();
    }

    public List<BusinessPostingView> paymentPostings() {
        Map<String, Long> debitByTransaction = new HashMap<>();
        for (LedgerEntry entry : entryRepository.findAll()) {
            if (entry.getDirection() == EntryDirection.DEBIT) {
                debitByTransaction.merge(entry.getTransactionId(), entry.getAmountMinor(), Long::sum);
            }
        }
        return transactionRepository.findAll().stream()
                .filter(tx -> PAYMENT_BUSINESS_TYPES.contains(tx.getBusinessType()))
                .map(tx -> new BusinessPostingView(
                        tx.getBusinessType(),
                        tx.getBusinessId(),
                        debitByTransaction.getOrDefault(tx.getId(), 0L),
                        tx.getStatus() == LedgerTransactionStatus.POSTED ? "SUCCESS" : "FAILED",
                        tx.getCreatedAt()))
                .toList();
    }

    public List<LedgerTransaction> paymentTransactions() {
        return transactionRepository.findAll().stream()
                .filter(tx -> PAYMENT_BUSINESS_TYPES.contains(tx.getBusinessType()))
                .toList();
    }

    public List<LedgerAccountBalance> balancesOf(String accountCode) {
        AccountCode code = AccountCode.valueOf(accountCode);
        return accountRepository.findByAccountCode(code).stream()
                .map(account -> balanceRepository.findByAccountId(account.getId()).orElse(null))
                .filter(balance -> balance != null)
                .toList();
    }

    public List<LedgerAccount> accounts() {
        return accountRepository.findAll();
    }

    public record ControlBalanceView(String accountCode, String currency, long balanceMinor, Instant updatedAt) {
    }

    public record SubledgerBalanceView(String accountCode, String currency, long balanceMinor, Instant updatedAt) {
    }

    public record BusinessPostingView(String businessType,
                                      String businessId,
                                      long amountMinor,
                                      String status,
                                      Instant transactionTime) {
    }
}
