package com.loandemo.loan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "loan", uniqueConstraints = @UniqueConstraint(name = "uk_loan_no", columnNames = "loan_no"))
@Getter
@NoArgsConstructor
public class Loan {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "loan_no", nullable = false, length = 32)
    private String loanNo;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "credit_account_id", nullable = false, length = 64)
    private String creditAccountId;

    @Column(name = "principal_minor", nullable = false)
    private long principalMinor;

    @Column(name = "annual_rate", nullable = false, precision = 9, scale = 6)
    private BigDecimal annualRate;

    @Column(name = "term_months", nullable = false)
    private int termMonths;

    @Column(nullable = false, length = 8)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "repayment_method", nullable = false, length = 24)
    private RepaymentMethod repaymentMethod;

    @Column(name = "outstanding_principal_minor", nullable = false)
    private long outstandingPrincipalMinor;

    @Column(name = "accrued_interest_minor", nullable = false)
    private long accruedInterestMinor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private LoanStatus status;

    @Column(name = "overdue_days", nullable = false)
    private int overdueDays;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static Loan create(String id,
                              String loanNo,
                              String customerId,
                              String creditAccountId,
                              long principalMinor,
                              BigDecimal annualRate,
                              int termMonths,
                              String currency,
                              RepaymentMethod method,
                              Instant now) {
        Loan loan = new Loan();
        loan.id = id;
        loan.loanNo = loanNo;
        loan.customerId = customerId;
        loan.creditAccountId = creditAccountId;
        loan.principalMinor = principalMinor;
        loan.outstandingPrincipalMinor = principalMinor;
        loan.accruedInterestMinor = 0L;
        loan.annualRate = annualRate;
        loan.termMonths = termMonths;
        loan.currency = currency;
        loan.repaymentMethod = method;
        loan.status = LoanStatus.CREATED;
        loan.createdAt = now;
        loan.updatedAt = now;
        return loan;
    }

    public void transitionTo(Instant now, LoanStatus target, LoanStatus... allowed) {
        boolean permitted = false;
        for (LoanStatus status : allowed) {
            if (this.status == status) {
                permitted = true;
                break;
            }
        }
        if (!permitted) {
            throw new IllegalStateException("illegal loan status transition: " + this.status + " -> " + target);
        }
        this.status = target;
        this.updatedAt = now;
    }

    public void markDisbursed(Instant now) {
        this.status = LoanStatus.ACTIVE;
        this.updatedAt = now;
    }

    public void applyRepayment(long principalMinor, long interestMinor, Instant now) {
        if (principalMinor < 0 || interestMinor < 0) {
            throw new IllegalArgumentException("repayment amount cannot be negative");
        }
        if (principalMinor > outstandingPrincipalMinor) {
            throw new IllegalStateException("principal repayment exceeds outstanding principal");
        }
        this.outstandingPrincipalMinor -= principalMinor;
        this.accruedInterestMinor = Math.max(0L, this.accruedInterestMinor - interestMinor);
        this.updatedAt = now;
        if (this.outstandingPrincipalMinor == 0L) {
            this.status = LoanStatus.REPAID;
        }
    }

    public void addAccruedInterest(long interestMinor, Instant now) {
        if (interestMinor < 0) {
            throw new IllegalArgumentException("interest cannot be negative");
        }
        this.accruedInterestMinor += interestMinor;
        this.updatedAt = now;
    }

    public void updateOverdue(int days, Instant now) {
        this.overdueDays = Math.max(days, 0);
        if (this.status == LoanStatus.ACTIVE && this.overdueDays > 0) {
            this.status = LoanStatus.OVERDUE;
        } else if (this.status == LoanStatus.OVERDUE && this.overdueDays == 0) {
            this.status = LoanStatus.ACTIVE;
        }
        this.updatedAt = now;
    }
}
