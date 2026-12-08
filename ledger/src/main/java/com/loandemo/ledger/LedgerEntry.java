package com.loandemo.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 账务分录。direction 为 DEBIT/CREDIT，金额为最小货币单位。
 */
@Entity
@Table(name = "ledger_entry",
        indexes = {
                @Index(name = "idx_entry_tx", columnList = "transaction_id"),
                @Index(name = "idx_entry_account", columnList = "account_id")
        })
@Getter
@NoArgsConstructor
public class LedgerEntry {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "transaction_id", nullable = false, length = 64)
    private String transactionId;

    @Column(name = "account_id", nullable = false, length = 64)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private EntryDirection direction;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "customer_id", length = 64)
    private String customerId;

    @Column(name = "loan_id", length = 64)
    private String loanId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static LedgerEntry create(String id,
                                     String transactionId,
                                     String accountId,
                                     EntryDirection direction,
                                     long amountMinor,
                                     String currency,
                                     String customerId,
                                     String loanId,
                                     Instant now) {
        LedgerEntry entry = new LedgerEntry();
        entry.id = id;
        entry.transactionId = transactionId;
        entry.accountId = accountId;
        entry.direction = direction;
        entry.amountMinor = amountMinor;
        entry.currency = currency;
        entry.customerId = customerId;
        entry.loanId = loanId;
        entry.createdAt = now;
        return entry;
    }
}
