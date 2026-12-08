package com.loandemo.app.reconciliation;

import com.loandemo.loan.Loan;
import com.loandemo.loan.LoanService;
import com.loandemo.reconciliation.ReconciliationSnapshotPort;
import com.loandemo.reconciliation.ReconciliationType;
import com.loandemo.reconciliation.SnapshotRow;
import com.loandemo.repayment.Repayment;
import com.loandemo.repayment.RepaymentService;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 业务账对账：Loan 的已还本金 vs Repayment 的累计已还本金。
 */
@Component
public class LoanRepaymentSnapshotAdapter implements ReconciliationSnapshotPort {

    private final LoanService loanService;
    private final RepaymentService repaymentService;

    public LoanRepaymentSnapshotAdapter(LoanService loanService, RepaymentService repaymentService) {
        this.loanService = loanService;
        this.repaymentService = repaymentService;
    }

    @Override
    public ReconciliationType type() {
        return ReconciliationType.LOAN_REPAYMENT;
    }

    @Override
    public List<SnapshotRow> collectSource(LocalDate businessDate, String currency) {
        return loanService.findAll().stream()
                .filter(loan -> loan.getCurrency().equals(currency))
                .map(loan -> new SnapshotRow(
                        loan.getId(),
                        loan.getPrincipalMinor() - loan.getOutstandingPrincipalMinor(),
                        loan.getCurrency(),
                        loan.getStatus().name(),
                        loan.getUpdatedAt(),
                        "loanNo=" + loan.getLoanNo()
                                + ",principal=" + loan.getPrincipalMinor()
                                + ",outstanding=" + loan.getOutstandingPrincipalMinor()))
                .toList();
    }

    @Override
    public List<SnapshotRow> collectTarget(LocalDate businessDate, String currency) {
        Map<String, Long> totals = new HashMap<>();
        Map<String, Instant> times = new HashMap<>();
        for (Repayment repayment : repaymentService.findAll()) {
            if (!repayment.getCurrency().equals(currency)) {
                continue;
            }
            totals.merge(repayment.getLoanId(), repayment.getPrincipalMinor(), Long::sum);
            times.merge(repayment.getLoanId(), repayment.getCreatedAt(),
                    (left, right) -> left.isAfter(right) ? left : right);
        }
        return totals.entrySet().stream()
                .map(entry -> new SnapshotRow(
                        entry.getKey(),
                        entry.getValue(),
                        currency,
                        "ALLOCATED",
                        times.getOrDefault(entry.getKey(), Instant.EPOCH),
                        "principalPaid=" + entry.getValue()))
                .toList();
    }
}
