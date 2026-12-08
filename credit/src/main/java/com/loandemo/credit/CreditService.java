package com.loandemo.credit;

import com.loandemo.common.error.DomainException;
import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class CreditService {

    private final CreditAccountRepository accountRepository;
    private final CreditOperationRepository operationRepository;
    private final BusinessClock clock;

    public CreditService(CreditAccountRepository accountRepository,
                         CreditOperationRepository operationRepository,
                         BusinessClock clock) {
        this.accountRepository = accountRepository;
        this.operationRepository = operationRepository;
        this.clock = clock;
    }

    @Transactional
    public CreditAccount openAccount(String customerId, long limitMinor, String currency) {
        if (limitMinor <= 0) {
            throw new DomainException("CREDIT_LIMIT_INVALID", "credit limit must be positive");
        }
        return accountRepository.findByCustomerId(customerId)
                .orElseGet(() -> accountRepository.save(
                        CreditAccount.open(Ids.uuid(), customerId, limitMinor, currency, clock.now())
                ));
    }

    public CreditAccount requireAccount(String accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new DomainException("CREDIT_ACCOUNT_NOT_FOUND", "credit account not found: " + accountId));
    }

    public CreditAccount requireByCustomer(String customerId) {
        return accountRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new DomainException("CREDIT_ACCOUNT_NOT_FOUND", "credit account not found for customer: " + customerId));
    }

    /**
     * 冻结额度：条件更新 + 流水幂等，保证并发下不会超授信。
     */
    @Transactional
    public void freeze(String accountId, long amountMinor, String bizType, String bizId) {
        requirePositive(amountMinor);
        if (operationRepository.existsByBizTypeAndBizIdAndOperationType(bizType, bizId, CreditOperationType.FREEZE)) {
            return;
        }
        Instant now = clock.now();
        int updated = accountRepository.freeze(accountId, amountMinor, CreditAccountStatus.ACTIVE, now);
        if (updated == 0) {
            throw new DomainException("CREDIT_INSUFFICIENT", "available credit is not enough");
        }
        saveOperation(accountId, CreditOperationType.FREEZE, amountMinor, bizType, bizId, now);
    }

    @Transactional
    public void release(String accountId, long amountMinor, String bizType, String bizId) {
        requirePositive(amountMinor);
        if (operationRepository.existsByBizTypeAndBizIdAndOperationType(bizType, bizId, CreditOperationType.RELEASE)) {
            return;
        }
        Instant now = clock.now();
        int updated = accountRepository.release(accountId, amountMinor, now);
        if (updated == 0) {
            throw new DomainException("CREDIT_RELEASE_FAILED", "frozen credit is not enough to release");
        }
        saveOperation(accountId, CreditOperationType.RELEASE, amountMinor, bizType, bizId, now);
    }

    /**
     * 放款成功：冻结额度转为已使用额度。
     */
    @Transactional
    public void consume(String accountId, long amountMinor, String bizType, String bizId) {
        requirePositive(amountMinor);
        if (operationRepository.existsByBizTypeAndBizIdAndOperationType(bizType, bizId, CreditOperationType.CONSUME)) {
            return;
        }
        Instant now = clock.now();
        int updated = accountRepository.consume(accountId, amountMinor, now);
        if (updated == 0) {
            throw new DomainException("CREDIT_CONSUME_FAILED", "frozen credit is not enough to consume");
        }
        saveOperation(accountId, CreditOperationType.CONSUME, amountMinor, bizType, bizId, now);
    }

    /**
     * 还款后按已还本金释放已使用额度。
     */
    @Transactional
    public void releaseRepaidPrincipal(String accountId, long principalMinor, String bizType, String bizId) {
        if (principalMinor <= 0) {
            return;
        }
        if (operationRepository.existsByBizTypeAndBizIdAndOperationType(bizType, bizId, CreditOperationType.REPAY_RELEASE)) {
            return;
        }
        Instant now = clock.now();
        int updated = accountRepository.releaseUsed(accountId, principalMinor, now);
        if (updated == 0) {
            throw new DomainException("CREDIT_REPAY_RELEASE_FAILED", "used credit is not enough to release");
        }
        saveOperation(accountId, CreditOperationType.REPAY_RELEASE, principalMinor, bizType, bizId, now);
    }

    public long availableTotal(String customerId) {
        CreditAccount account = requireByCustomer(customerId);
        return account.getAvailableMinor() + account.getFrozenMinor();
    }

    private void saveOperation(String accountId,
                               CreditOperationType type,
                               long amountMinor,
                               String bizType,
                               String bizId,
                               Instant now) {
        operationRepository.save(CreditOperation.create(
                Ids.uuid(), Ids.businessNo("COP"), accountId, type, amountMinor, bizType, bizId, now
        ));
    }

    private void requirePositive(long amountMinor) {
        if (amountMinor <= 0) {
            throw new DomainException("CREDIT_AMOUNT_INVALID", "amount must be positive");
        }
    }
}
