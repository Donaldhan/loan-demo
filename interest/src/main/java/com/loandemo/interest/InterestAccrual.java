package com.loandemo.interest;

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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "interest_accrual",
        uniqueConstraints = @UniqueConstraint(name = "uk_accrual_loan_date", columnNames = {"loan_id", "accrual_date"}),
        indexes = @Index(name = "idx_accrual_loan", columnList = "loan_id"))
@Getter
@NoArgsConstructor
public class InterestAccrual {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "loan_id", nullable = false, length = 64)
    private String loanId;

    @Column(name = "accrual_date", nullable = false)
    private LocalDate accrualDate;

    @Column(name = "principal_base_minor", nullable = false)
    private long principalBaseMinor;

    @Column(name = "annual_rate", nullable = false, precision = 9, scale = 6)
    private BigDecimal annualRate;

    @Column(name = "interest_minor", nullable = false)
    private long interestMinor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AccrualStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static InterestAccrual create(String id,
                                         String loanId,
                                         LocalDate accrualDate,
                                         long principalBaseMinor,
                                         BigDecimal annualRate,
                                         long interestMinor,
                                         Instant now) {
        InterestAccrual accrual = new InterestAccrual();
        accrual.id = id;
        accrual.loanId = loanId;
        accrual.accrualDate = accrualDate;
        accrual.principalBaseMinor = principalBaseMinor;
        accrual.annualRate = annualRate;
        accrual.interestMinor = interestMinor;
        accrual.status = AccrualStatus.ACCRUED;
        accrual.createdAt = now;
        return accrual;
    }

    public void markPosted() {
        this.status = AccrualStatus.POSTED;
    }
}
