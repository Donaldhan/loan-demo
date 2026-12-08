package com.loandemo.loan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * 还款计划：本金、利息、费用分列，已还金额分列记录，不能只存一个应还总额。
 */
@Entity
@Table(name = "repayment_schedule", indexes = @Index(name = "idx_schedule_loan", columnList = "loan_id"))
@Getter
@NoArgsConstructor
public class RepaymentSchedule {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "loan_id", nullable = false, length = 64)
    private String loanId;

    @Column(name = "installment_no", nullable = false)
    private int installmentNo;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "principal_due_minor", nullable = false)
    private long principalDueMinor;

    @Column(name = "interest_due_minor", nullable = false)
    private long interestDueMinor;

    @Column(name = "fee_due_minor", nullable = false)
    private long feeDueMinor;

    @Column(name = "principal_paid_minor", nullable = false)
    private long principalPaidMinor;

    @Column(name = "interest_paid_minor", nullable = false)
    private long interestPaidMinor;

    @Column(name = "fee_paid_minor", nullable = false)
    private long feePaidMinor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ScheduleStatus status;

    public static RepaymentSchedule create(String id,
                                          String loanId,
                                          int installmentNo,
                                          LocalDate dueDate,
                                          long principalDueMinor,
                                          long interestDueMinor,
                                          long feeDueMinor) {
        RepaymentSchedule schedule = new RepaymentSchedule();
        schedule.id = id;
        schedule.loanId = loanId;
        schedule.installmentNo = installmentNo;
        schedule.dueDate = dueDate;
        schedule.principalDueMinor = principalDueMinor;
        schedule.interestDueMinor = interestDueMinor;
        schedule.feeDueMinor = feeDueMinor;
        schedule.status = ScheduleStatus.PENDING;
        return schedule;
    }

    public void payFee(long amount) {
        feePaidMinor += Math.min(amount, feeDueMinor - feePaidMinor);
        refreshStatus();
    }

    public void payInterest(long amount) {
        interestPaidMinor += Math.min(amount, interestDueMinor - interestPaidMinor);
        refreshStatus();
    }

    public void payPrincipal(long amount) {
        principalPaidMinor += Math.min(amount, principalDueMinor - principalPaidMinor);
        refreshStatus();
    }

    public long feeOutstanding() {
        return feeDueMinor - feePaidMinor;
    }

    public long interestOutstanding() {
        return interestDueMinor - interestPaidMinor;
    }

    public long principalOutstanding() {
        return principalDueMinor - principalPaidMinor;
    }

    public long totalOutstanding() {
        return feeOutstanding() + interestOutstanding() + principalOutstanding();
    }

    public boolean isOverdue(LocalDate today) {
        return status != ScheduleStatus.PAID && dueDate.isBefore(today);
    }

    private void refreshStatus() {
        if (totalOutstanding() == 0L) {
            status = ScheduleStatus.PAID;
        } else if (feePaidMinor > 0 || interestPaidMinor > 0 || principalPaidMinor > 0) {
            status = ScheduleStatus.PARTIAL;
        } else {
            status = ScheduleStatus.PENDING;
        }
    }
}
