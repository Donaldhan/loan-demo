package com.loandemo.app.service;

import com.loandemo.interest.InterestAccrual;
import com.loandemo.ledger.PostingCommand;
import com.loandemo.ledger.PostingLine;
import com.loandemo.ledger.LedgerService;
import com.loandemo.loan.Loan;
import com.loandemo.payment.PaymentOrder;
import com.loandemo.repayment.Repayment;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

import static com.loandemo.ledger.AccountCode.CASH_BANK;
import static com.loandemo.ledger.AccountCode.FEE_INCOME;
import static com.loandemo.ledger.AccountCode.INTEREST_INCOME;
import static com.loandemo.ledger.AccountCode.INTEREST_RECEIVABLE;
import static com.loandemo.ledger.AccountCode.LOAN_PRINCIPAL_RECEIVABLE;

/**
 * 会计政策：把业务事件翻译成借贷分录。
 */
@Service
public class AccountingService {

    private final LedgerService ledgerService;

    public AccountingService(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    public void postDisbursement(PaymentOrder payment, Loan loan) {
        ledgerService.post(PostingCommand.of(
                "LOAN_DISBURSEMENT",
                payment.getPaymentNo(),
                payment.getCurrency(),
                payment.getUpdatedAt(),
                loan.getCustomerId(),
                loan.getId(),
                List.of(
                        PostingLine.debit(LOAN_PRINCIPAL_RECEIVABLE, payment.getAmountMinor()),
                        PostingLine.credit(CASH_BANK, payment.getAmountMinor())
                )
        ));
    }

    /**
     * 还款分录：本金冲减应收本金；利息优先冲减已计提的应收利息，剩余部分确认利息收入。
     */
    public void postRepayment(PaymentOrder payment, Repayment repayment, long accruedInterestBefore) {
        List<PostingLine> lines = new ArrayList<>();
        lines.add(PostingLine.debit(CASH_BANK, repayment.getAmountMinor()));

        if (repayment.getPrincipalMinor() > 0) {
            lines.add(PostingLine.credit(LOAN_PRINCIPAL_RECEIVABLE, repayment.getPrincipalMinor()));
        }
        long interestFromReceivable = Math.min(repayment.getInterestMinor(), accruedInterestBefore);
        long interestIncome = repayment.getInterestMinor() - interestFromReceivable;
        if (interestFromReceivable > 0) {
            lines.add(PostingLine.credit(INTEREST_RECEIVABLE, interestFromReceivable));
        }
        if (interestIncome > 0) {
            lines.add(PostingLine.credit(INTEREST_INCOME, interestIncome));
        }
        if (repayment.getFeeMinor() > 0) {
            lines.add(PostingLine.credit(FEE_INCOME, repayment.getFeeMinor()));
        }

        ledgerService.post(PostingCommand.of(
                "LOAN_REPAYMENT",
                payment.getPaymentNo(),
                repayment.getCurrency(),
                payment.getUpdatedAt(),
                repayment.getCustomerId(),
                repayment.getLoanId(),
                lines
        ));
    }

    public void postInterestAccrual(InterestAccrual accrual) {
        if (accrual.getInterestMinor() <= 0) {
            return;
        }
        ledgerService.post(PostingCommand.of(
                "INTEREST_ACCRUAL",
                accrual.getId(),
                "PHP",
                accrual.getCreatedAt(),
                null,
                accrual.getLoanId(),
                List.of(
                        PostingLine.debit(INTEREST_RECEIVABLE, accrual.getInterestMinor()),
                        PostingLine.credit(INTEREST_INCOME, accrual.getInterestMinor())
                )
        ));
    }
}
