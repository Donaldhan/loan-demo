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

@Entity
@Table(name = "ledger_account",
        uniqueConstraints = @UniqueConstraint(name = "uk_ledger_account",
                columnNames = {"account_code", "owner_type", "owner_id", "currency"}),
        indexes = @Index(name = "idx_ledger_account_loan", columnList = "loan_id"))
@Getter
@NoArgsConstructor
public class LedgerAccount {

    @Id
    @Column(length = 64)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_code", nullable = false, length = 48)
    private AccountCode accountCode;

    @Column(name = "account_name", nullable = false, length = 64)
    private String accountName;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 16)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "normal_side", nullable = false, length = 8)
    private NormalSide normalSide;

    @Column(nullable = false, length = 8)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 16)
    private OwnerType ownerType;

    @Column(name = "owner_id", nullable = false, length = 64)
    private String ownerId;

    @Column(name = "loan_id", length = 64)
    private String loanId;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static LedgerAccount create(String id,
                                       AccountCode code,
                                       String currency,
                                       OwnerType ownerType,
                                       String ownerId,
                                       String loanId,
                                       Instant now) {
        LedgerAccount account = new LedgerAccount();
        account.id = id;
        account.accountCode = code;
        account.accountName = code.displayName();
        account.accountType = code.accountType();
        account.normalSide = code.normalSide();
        account.currency = currency;
        account.ownerType = ownerType;
        account.ownerId = ownerId;
        account.loanId = loanId;
        account.status = "ACTIVE";
        account.createdAt = now;
        return account;
    }
}
