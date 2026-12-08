package com.loandemo.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 账户余额投影。可由已入账分录重建，不是账务事实的唯一来源。
 */
@Entity
@Table(name = "ledger_account_balance",
        uniqueConstraints = @UniqueConstraint(name = "uk_balance_account", columnNames = "account_id"))
@Getter
@NoArgsConstructor
public class LedgerAccountBalance {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "account_id", nullable = false, length = 64)
    private String accountId;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "debit_total_minor", nullable = false)
    private long debitTotalMinor;

    @Column(name = "credit_total_minor", nullable = false)
    private long creditTotalMinor;

    @Column(name = "balance_minor", nullable = false)
    private long balanceMinor;

    @Column(nullable = false)
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static LedgerAccountBalance empty(String id, String accountId, String currency, Instant now) {
        LedgerAccountBalance balance = new LedgerAccountBalance();
        balance.id = id;
        balance.accountId = accountId;
        balance.currency = currency;
        balance.updatedAt = now;
        return balance;
    }

    public void apply(long debitMinor, long creditMinor, NormalSide normalSide, Instant now) {
        this.debitTotalMinor += debitMinor;
        this.creditTotalMinor += creditMinor;
        this.balanceMinor = normalSide == NormalSide.DEBIT
                ? debitTotalMinor - creditTotalMinor
                : creditTotalMinor - debitTotalMinor;
        this.version += 1;
        this.updatedAt = now;
    }

    public void reset(long debitMinor, long creditMinor, NormalSide normalSide, Instant now) {
        this.debitTotalMinor = debitMinor;
        this.creditTotalMinor = creditMinor;
        this.balanceMinor = normalSide == NormalSide.DEBIT
                ? debitMinor - creditMinor
                : creditMinor - debitMinor;
        this.version += 1;
        this.updatedAt = now;
    }
}
