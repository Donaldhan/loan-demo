package com.loandemo.ledger;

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
 * 总账控制账户余额（按会计科目汇总）。用于总分账对账。
 */
@Entity
@Table(name = "gl_control_balance",
        uniqueConstraints = @UniqueConstraint(name = "uk_gl_control", columnNames = {"account_code", "currency"}))
@Getter
@NoArgsConstructor
public class GlControlBalance {

    @Id
    @Column(length = 64)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_code", nullable = false, length = 48)
    private AccountCode accountCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 16)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "normal_side", nullable = false, length = 8)
    private NormalSide normalSide;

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

    public static GlControlBalance empty(String id, AccountCode code, String currency, Instant now) {
        GlControlBalance balance = new GlControlBalance();
        balance.id = id;
        balance.accountCode = code;
        balance.accountType = code.accountType();
        balance.normalSide = code.normalSide();
        balance.currency = currency;
        balance.updatedAt = now;
        return balance;
    }

    public void apply(long debitMinor, long creditMinor, Instant now) {
        this.debitTotalMinor += debitMinor;
        this.creditTotalMinor += creditMinor;
        this.balanceMinor = normalSide == NormalSide.DEBIT
                ? debitTotalMinor - creditTotalMinor
                : creditTotalMinor - debitTotalMinor;
        this.version += 1;
        this.updatedAt = now;
    }

    public void reset(long debitMinor, long creditMinor, Instant now) {
        this.debitTotalMinor = debitMinor;
        this.creditTotalMinor = creditMinor;
        this.balanceMinor = normalSide == NormalSide.DEBIT
                ? debitMinor - creditMinor
                : creditMinor - debitMinor;
        this.version += 1;
        this.updatedAt = now;
    }
}
