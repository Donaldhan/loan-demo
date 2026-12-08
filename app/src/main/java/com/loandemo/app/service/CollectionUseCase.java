package com.loandemo.app.service;

import com.loandemo.collection.CollectionService;
import com.loandemo.loan.Loan;
import com.loandemo.loan.LoanService;
import com.loandemo.loan.OverdueInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CollectionUseCase {

    private final LoanService loanService;
    private final CollectionService collectionService;

    public CollectionUseCase(LoanService loanService, CollectionService collectionService) {
        this.loanService = loanService;
        this.collectionService = collectionService;
    }

    @Transactional
    public OverdueInfo refresh(String loanId) {
        OverdueInfo info = loanService.refreshOverdue(loanId);
        Loan loan = loanService.require(loanId);
        collectionService.refresh(loanId, loan.getCustomerId(), info.overdueDays(), info.overdueAmountMinor());
        return info;
    }
}
