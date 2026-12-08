package com.loandemo.loan;

import com.loandemo.common.error.DomainException;
import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class LoanService {

    private final LoanRepository loanRepository;
    private final LoanApplicationRepository applicationRepository;
    private final RepaymentScheduleRepository scheduleRepository;
    private final BusinessClock clock;

    public LoanService(LoanRepository loanRepository,
                       LoanApplicationRepository applicationRepository,
                       RepaymentScheduleRepository scheduleRepository,
                       BusinessClock clock) {
        this.loanRepository = loanRepository;
        this.applicationRepository = applicationRepository;
        this.scheduleRepository = scheduleRepository;
        this.clock = clock;
    }

    @Transactional
    public Loan apply(String customerId,
                      String creditAccountId,
                      long principalMinor,
                      BigDecimal annualRate,
                      int termMonths,
                      String currency,
                      String purpose) {
        if (principalMinor <= 0) {
            throw new DomainException("LOAN_AMOUNT_INVALID", "loan amount must be positive");
        }
        if (termMonths <= 0) {
            throw new DomainException("LOAN_TERM_INVALID", "loan term must be positive");
        }
        if (annualRate == null || annualRate.signum() <= 0) {
            throw new DomainException("LOAN_RATE_INVALID", "annual rate must be positive");
        }
        Instant now = clock.now();
        String loanId = Ids.uuid();
        Loan loan = loanRepository.save(Loan.create(
                loanId,
                Ids.businessNo("LN"),
                customerId,
                creditAccountId,
                principalMinor,
                annualRate,
                termMonths,
                currency,
                RepaymentMethod.EQUAL_PRINCIPAL,
                now
        ));
        applicationRepository.save(LoanApplication.submitted(
                Ids.uuid(), loanId, customerId, principalMinor, termMonths, purpose, now
        ));
        return loan;
    }

    @Transactional
    public Loan approve(String loanId) {
        Loan loan = require(loanId);
        loan.transitionTo(clock.now(), LoanStatus.APPROVED, LoanStatus.CREATED, LoanStatus.PENDING_APPROVAL);
        return loanRepository.save(loan);
    }

    @Transactional
    public Loan markContractSigned(String loanId) {
        Loan loan = require(loanId);
        loan.transitionTo(clock.now(), LoanStatus.CONTRACT_SIGNED, LoanStatus.APPROVED);
        return loanRepository.save(loan);
    }

    @Transactional
    public Loan markDisbursementPending(String loanId) {
        Loan loan = require(loanId);
        loan.transitionTo(clock.now(), LoanStatus.DISBURSEMENT_PENDING, LoanStatus.CONTRACT_SIGNED);
        return loanRepository.save(loan);
    }

    /**
     * 放款完成：激活贷款并生成还款计划。重复调用是幂等的。
     */
    @Transactional
    public Loan activate(String loanId) {
        Loan loan = require(loanId);
        if (loan.getStatus() == LoanStatus.ACTIVE) {
            return loan;
        }
        loan.transitionTo(clock.now(), LoanStatus.ACTIVE,
                LoanStatus.DISBURSEMENT_PENDING, LoanStatus.CONTRACT_SIGNED);
        List<RepaymentSchedule> schedules = scheduleRepository.findByLoanIdOrderByInstallmentNoAsc(loanId);
        if (schedules.isEmpty()) {
            LocalDate firstDueDate = clock.businessDate().plusMonths(1);
            scheduleRepository.saveAll(RepaymentScheduleGenerator.generate(
                    loanId,
                    loan.getPrincipalMinor(),
                    loan.getAnnualRate(),
                    loan.getTermMonths(),
                    firstDueDate
            ));
        }
        return loanRepository.save(loan);
    }

    @Transactional
    public Loan markDisbursementFailed(String loanId) {
        Loan loan = require(loanId);
        if (loan.getStatus() == LoanStatus.DISBURSEMENT_FAILED) {
            return loan;
        }
        loan.transitionTo(clock.now(), LoanStatus.DISBURSEMENT_FAILED,
                LoanStatus.DISBURSEMENT_PENDING, LoanStatus.CONTRACT_SIGNED);
        return loanRepository.save(loan);
    }

    @Transactional
    public Loan cancel(String loanId) {
        Loan loan = require(loanId);
        if (loan.getStatus() == LoanStatus.CANCELLED || loan.getStatus() == LoanStatus.REPAID) {
            return loan;
        }
        loan.transitionTo(clock.now(), LoanStatus.CANCELLED,
                LoanStatus.CREATED, LoanStatus.PENDING_APPROVAL, LoanStatus.APPROVED,
                LoanStatus.CONTRACT_SIGNED, LoanStatus.DISBURSEMENT_PENDING,
                LoanStatus.DISBURSEMENT_FAILED, LoanStatus.ACTIVE, LoanStatus.OVERDUE);
        return loanRepository.save(loan);
    }

    @Transactional
    public Loan reject(String loanId) {
        Loan loan = require(loanId);
        loan.transitionTo(clock.now(), LoanStatus.REJECTED, LoanStatus.CREATED, LoanStatus.PENDING_APPROVAL);
        return loanRepository.save(loan);
    }

    public Loan require(String loanId) {
        return loanRepository.findById(loanId)
                .orElseThrow(() -> new DomainException("LOAN_NOT_FOUND", "loan not found: " + loanId));
    }

    public List<RepaymentSchedule> schedules(String loanId) {
        return scheduleRepository.findByLoanIdOrderByInstallmentNoAsc(loanId);
    }

    /**
     * 按还款模块计算好的期次分配结果更新还款计划与贷款剩余本金。
     */
    @Transactional
    public Loan applyRepayment(String loanId, List<ScheduleAllocation> allocations) {
        Loan loan = require(loanId);
        List<RepaymentSchedule> schedules = schedules(loanId);
        long principalTotal = 0L;
        long interestTotal = 0L;

        for (ScheduleAllocation allocation : allocations) {
            RepaymentSchedule schedule = schedules.stream()
                    .filter(item -> item.getId().equals(allocation.scheduleId()))
                    .findFirst()
                    .orElseThrow(() -> new DomainException("SCHEDULE_NOT_FOUND",
                            "repayment schedule not found: " + allocation.scheduleId()));
            schedule.payFee(allocation.feeMinor());
            schedule.payInterest(allocation.interestMinor());
            schedule.payPrincipal(allocation.principalMinor());
            principalTotal += allocation.principalMinor();
            interestTotal += allocation.interestMinor();
        }

        scheduleRepository.saveAll(schedules);
        loan.applyRepayment(principalTotal, interestTotal, clock.now());
        return loanRepository.save(loan);
    }

    @Transactional
    public void addAccruedInterest(String loanId, long interestMinor) {
        Loan loan = require(loanId);
        loan.addAccruedInterest(interestMinor, clock.now());
        loanRepository.save(loan);
    }

    @Transactional
    public OverdueInfo refreshOverdue(String loanId) {
        Loan loan = require(loanId);
        LocalDate today = clock.businessDate();
        int maxDays = 0;
        long overdueAmount = 0L;
        for (RepaymentSchedule schedule : schedules(loanId)) {
            if (schedule.isOverdue(today)) {
                overdueAmount += schedule.totalOutstanding();
                int days = (int) ChronoUnit.DAYS.between(schedule.getDueDate(), today);
                maxDays = Math.max(maxDays, days);
            }
        }
        loan.updateOverdue(maxDays, clock.now());
        loanRepository.save(loan);
        return new OverdueInfo(maxDays, overdueAmount);
    }

    public long totalPrincipalPaid(String loanId) {
        long paid = 0L;
        for (RepaymentSchedule schedule : schedules(loanId)) {
            paid += schedule.getPrincipalPaidMinor();
        }
        return paid;
    }

    public long principalRepaid(String loanId) {
        Loan loan = require(loanId);
        return loan.getPrincipalMinor() - loan.getOutstandingPrincipalMinor();
    }

    public List<Loan> findAll() {
        return loanRepository.findAll();
    }

    public List<Loan> findByCustomer(String customerId) {
        return loanRepository.findByCustomerId(customerId);
    }
}
