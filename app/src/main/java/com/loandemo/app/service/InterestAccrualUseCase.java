package com.loandemo.app.service;

import com.loandemo.common.error.DomainException;
import com.loandemo.interest.AccrualStatus;
import com.loandemo.interest.InterestAccrual;
import com.loandemo.interest.InterestService;
import com.loandemo.loan.Loan;
import com.loandemo.loan.LoanService;
import com.loandemo.loan.LoanStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterestAccrualUseCase {

    private final LoanService loanService;
    private final InterestService interestService;
    private final AccountingService accountingService;

    public InterestAccrualUseCase(LoanService loanService,
                                  InterestService interestService,
                                  AccountingService accountingService) {
        this.loanService = loanService;
        this.interestService = interestService;
        this.accountingService = accountingService;
    }

    @Transactional
    public InterestAccrual accrue(String loanId) {
        Loan loan = loanService.require(loanId);
        if (loan.getStatus() != LoanStatus.ACTIVE && loan.getStatus() != LoanStatus.OVERDUE) {
            throw new DomainException("LOAN_NOT_ACCRUABLE", "loan status is " + loan.getStatus());
        }
        InterestAccrual accrual = interestService.accrueDaily(
                loanId, loan.getOutstandingPrincipalMinor(), loan.getAnnualRate());
        if (accrual.getStatus() == AccrualStatus.ACCRUED) {
            accountingService.postInterestAccrual(accrual);
            loanService.addAccruedInterest(loanId, accrual.getInterestMinor());
            accrual = interestService.markPosted(accrual.getId());
        }
        return accrual;
    }
}
