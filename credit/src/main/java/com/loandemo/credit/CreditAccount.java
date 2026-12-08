package com.loandemo.credit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 授信账户。available = limit - frozen - used，所有变更都必须走原子条件更新并留额度流水。
 */
@Entity
@Table(name = "credit_account",
        uniqueConstraints = @UniqueConstraint(name = "uk_credit_customer", columnNames = "customer_id"))
@Getter
@NoArgsConstructor
public class CreditAccount {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "credit_limit_minor", nullable = false)
    private long creditLimitMinor;

    @Column(name = "available_minor", nullable = false)
    private long availableMinor;

    @Column(name = "frozen_minor", nullable = false)
    private long frozenMinor;

    @Column(name = "used_minor", nullable = false)
    private long usedMinor;

    @Column(nullable = false, length = 8)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CreditAccountStatus status;

    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static CreditAccount open(String id, String customerId, long limitMinor, String currency, Instant now) {
        CreditAccount account = new CreditAccount();
        account.id = id;
        account.customerId = customerId;
        account.creditLimitMinor = limitMinor;
        account.availableMinor = limitMinor;
        account.frozenMinor = 0L;
        account.usedMinor = 0L;
        account.currency = currency;
        account.status = CreditAccountStatus.ACTIVE;
        account.createdAt = now;
        account.updatedAt = now;
        return account;
    }

    public boolean isConsistent() {
        return availableMinor == creditLimitMinor - frozenMinor - usedMinor;
    }
}
