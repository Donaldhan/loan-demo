package com.loandemo.app.service;

import com.loandemo.common.error.DomainException;
import com.loandemo.common.id.Ids;
import com.loandemo.loan.Loan;
import com.loandemo.loan.LoanService;
import com.loandemo.loan.LoanStatus;
import com.loandemo.payment.PaymentOrder;
import com.loandemo.payment.PaymentService;
import com.loandemo.payment.PaymentStatus;
import com.loandemo.repayment.Repayment;
import com.loandemo.repayment.RepaymentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.loandemo.payment.PaymentBizType.REPAYMENT;

@Service
public class RepaymentUseCase {

    private final LoanService loanService;
    private final PaymentService paymentService;
    private final PaymentCompletionService paymentCompletionService;
    private final RepaymentService repaymentService;

    public RepaymentUseCase(LoanService loanService,
                            PaymentService paymentService,
                            PaymentCompletionService paymentCompletionService,
                            RepaymentService repaymentService) {
        this.loanService = loanService;
        this.paymentService = paymentService;
        this.paymentCompletionService = paymentCompletionService;
        this.repaymentService = repaymentService;
    }

    @Transactional
    public RepaymentResult repay(String loanId, long amountMinor) {
        Loan loan = loanService.require(loanId);
        if (loan.getStatus() != LoanStatus.ACTIVE && loan.getStatus() != LoanStatus.OVERDUE) {
            throw new DomainException("LOAN_NOT_REPAYABLE", "loan status is " + loan.getStatus());
        }
        String repaymentNo = Ids.businessNo("RP");
        PaymentOrder payment = paymentService.request(
                REPAYMENT, repaymentNo, loanId, loan.getCustomerId(), amountMinor, loan.getCurrency());

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            paymentCompletionService.complete(payment);
        } else if (payment.getStatus() == PaymentStatus.FAILED) {
            throw new DomainException("REPAYMENT_PAYMENT_FAILED", payment.getFailureReason());
        }

        Repayment repayment = repaymentService.findByPaymentOrderId(payment.getId()).orElse(null);
        return new RepaymentResult(loanService.require(loanId), payment, repayment);
    }

    public record RepaymentResult(Loan loan, PaymentOrder payment, Repayment repayment) {
    }
}
