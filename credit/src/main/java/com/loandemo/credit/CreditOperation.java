package com.loandemo.credit;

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
 * 额度变更流水。biz_type + biz_id + operation_type 唯一，用于幂等。
 */
@Entity
@Table(name = "credit_operation",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_credit_operation_no", columnNames = "operation_no"),
                @UniqueConstraint(name = "uk_credit_operation_biz",
                        columnNames = {"biz_type", "biz_id", "operation_type"})
        },
        indexes = @Index(name = "idx_credit_operation_account", columnList = "account_id"))
@Getter
@NoArgsConstructor
public class CreditOperation {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "operation_no", nullable = false, length = 64)
    private String operationNo;

    @Column(name = "account_id", nullable = false, length = 64)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 24)
    private CreditOperationType operationType;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(name = "biz_type", nullable = false, length = 24)
    private String bizType;

    @Column(name = "biz_id", nullable = false, length = 64)
    private String bizId;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static CreditOperation create(String id,
                                         String operationNo,
                                         String accountId,
                                         CreditOperationType type,
                                         long amountMinor,
                                         String bizType,
                                         String bizId,
                                         Instant now) {
        CreditOperation operation = new CreditOperation();
        operation.id = id;
        operation.operationNo = operationNo;
        operation.accountId = accountId;
        operation.operationType = type;
        operation.amountMinor = amountMinor;
        operation.bizType = bizType;
        operation.bizId = bizId;
        operation.status = "SUCCESS";
        operation.createdAt = now;
        return operation;
    }
}
