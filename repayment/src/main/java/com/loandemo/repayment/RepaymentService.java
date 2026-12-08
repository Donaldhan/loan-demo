package com.loandemo.repayment;

import com.loandemo.common.error.DomainException;
import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import com.loandemo.loan.Loan;
import com.loandemo.loan.LoanService;
import com.loandemo.loan.RepaymentSchedule;
import com.loandemo.loan.ScheduleAllocation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 还款分配：费用 -> 利息 -> 本金。只决定业务层面的资金归属，不负责会计记账。
 */
@Service
public class RepaymentService {

    private final RepaymentRepository repaymentRepository;
    private final RepaymentAllocationRepository allocationRepository;
    private final LoanService loanService;
    private final BusinessClock clock;

    public RepaymentService(RepaymentRepository repaymentRepository,
                            RepaymentAllocationRepository allocationRepository,
                            LoanService loanService,
                            BusinessClock clock) {
        this.repaymentRepository = repaymentRepository;
        this.allocationRepository = allocationRepository;
        this.loanService = loanService;
        this.clock = clock;
    }

    @Transactional
    public Repayment allocate(String repaymentNo,
                              String paymentOrderId,
                              String loanId,
                              String customerId,
                              long amountMinor) {
        Optional<Repayment> existing = repaymentRepository.findByPaymentOrderId(paymentOrderId);
        if (existing.isPresent()) {
            return existing.get();
        }
        if (amountMinor <= 0) {
            throw new DomainException("REPAYMENT_AMOUNT_INVALID", "repayment amount must be positive");
        }
        Loan loan = loanService.require(loanId);
        List<RepaymentSchedule> schedules = loanService.schedules(loanId);

        long remaining = amountMinor;
        long feeAllocated = 0L;
        long interestAllocated = 0L;
        long principalAllocated = 0L;
        List<ScheduleAllocation> scheduleAllocations = new ArrayList<>();

        for (RepaymentSchedule schedule : schedules) {
            if (remaining == 0L) {
                break;
            }
            long feeTake = Math.min(remaining, schedule.feeOutstanding());
            remaining -= feeTake;
            long interestTake = Math.min(remaining, schedule.interestOutstanding());
            remaining -= interestTake;
            long principalTake = Math.min(remaining, schedule.principalOutstanding());
            remaining -= principalTake;

            if (feeTake + interestTake + principalTake > 0) {
                scheduleAllocations.add(new ScheduleAllocation(
                        schedule.getId(), principalTake, interestTake, feeTake));
            }
            feeAllocated += feeTake;
            interestAllocated += interestTake;
            principalAllocated += principalTake;
        }

        if (remaining > 0) {
            long totalOutstanding = feeAllocated + interestAllocated + principalAllocated + remaining;
            throw new DomainException("REPAYMENT_EXCEEDS_OUTSTANDING",
                    "repayment amount " + amountMinor + " exceeds outstanding " + totalOutstanding);
        }

        Instant now = clock.now();
        Repayment repayment = repaymentRepository.save(Repayment.allocated(
                Ids.uuid(),
                repaymentNo,
                loanId,
                customerId,
                paymentOrderId,
                amountMinor,
                principalAllocated,
                interestAllocated,
                feeAllocated,
                loan.getCurrency(),
                now
        ));

        List<RepaymentAllocation> allocations = new ArrayList<>();
        if (feeAllocated > 0) {
            allocations.add(RepaymentAllocation.create(Ids.uuid(), repayment.getId(), AllocationComponent.FEE, feeAllocated, now));
        }
        if (interestAllocated > 0) {
            allocations.add(RepaymentAllocation.create(Ids.uuid(), repayment.getId(), AllocationComponent.INTEREST, interestAllocated, now));
        }
        if (principalAllocated > 0) {
            allocations.add(RepaymentAllocation.create(Ids.uuid(), repayment.getId(), AllocationComponent.PRINCIPAL, principalAllocated, now));
        }
        allocationRepository.saveAll(allocations);

        loanService.applyRepayment(loanId, scheduleAllocations);
        return repayment;
    }

    public Optional<Repayment> findByPaymentOrderId(String paymentOrderId) {
        return repaymentRepository.findByPaymentOrderId(paymentOrderId);
    }

    public List<Repayment> findAll() {
        return repaymentRepository.findAll();
    }
}
