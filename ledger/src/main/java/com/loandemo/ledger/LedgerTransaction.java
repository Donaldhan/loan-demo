package com.loandemo.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 账务交易头。idempotency_key 唯一，保证同一业务事件只入账一次。
 */
@Entity
@Table(name = "ledger_transaction",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ledger_tx_no", columnNames = "transaction_no"),
                @UniqueConstraint(name = "uk_ledger_tx_idempotency", columnNames = "idempotency_key")
        },
        indexes = @Index(name = "idx_ledger_tx_business", columnList = "business_type,business_id"))
@Getter
@NoArgsConstructor
public class LedgerTransaction {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "transaction_no", nullable = false, length = 32)
    private String transactionNo;

    @Column(name = "business_type", nullable = false, length = 32)
    private String businessType;

    @Column(name = "business_id", nullable = false, length = 64)
    private String businessId;

    @Column(name = "idempotency_key", nullable = false, length = 160)
    private String idempotencyKey;

    @Column(nullable = false, length = 8)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LedgerTransactionStatus status;

    @Column(name = "effective_at", nullable = false)
    private Instant effectiveAt;

    @Column(name = "reversal_of_transaction_id", length = 64)
    private String reversalOfTransactionId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static LedgerTransaction init(String id,
                                         String transactionNo,
                                         String businessType,
                                         String businessId,
                                         String idempotencyKey,
                                         String currency,
                                         Instant effectiveAt,
                                         String reversalOfTransactionId,
                                         Instant now) {
        LedgerTransaction tx = new LedgerTransaction();
        tx.id = id;
        tx.transactionNo = transactionNo;
        tx.businessType = businessType;
        tx.businessId = businessId;
        tx.idempotencyKey = idempotencyKey;
        tx.currency = currency;
        tx.status = LedgerTransactionStatus.INIT;
        tx.effectiveAt = effectiveAt;
        tx.reversalOfTransactionId = reversalOfTransactionId;
        tx.createdAt = now;
        return tx;
    }

    public void markPosted() {
        this.status = LedgerTransactionStatus.POSTED;
    }

    public void markReversed() {
        this.status = LedgerTransactionStatus.REVERSED;
    }
}
