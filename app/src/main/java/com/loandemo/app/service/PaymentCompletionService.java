package com.loandemo.app.service;

import com.loandemo.credit.CreditService;
import com.loandemo.loan.Loan;
import com.loandemo.loan.LoanService;
import com.loandemo.loan.LoanStatus;
import com.loandemo.payment.PaymentBizType;
import com.loandemo.payment.PaymentOrder;
import com.loandemo.payment.PaymentStatus;
import com.loandemo.platform.outbox.OutboxService;
import com.loandemo.repayment.Repayment;
import com.loandemo.repayment.RepaymentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 支付成功后的统一完成动作：记账、额度变更、贷款状态推进。
 * 所有动作都必须幂等，供正常链路和对账自动修复共同调用。
 */
@Service
public class PaymentCompletionService {

    private final LoanService loanService;
    private final CreditService creditService;
    private final RepaymentService repaymentService;
    private final AccountingService accountingService;
    private final OutboxService outboxService;

    public PaymentCompletionService(LoanService loanService,
                                    CreditService creditService,
                                    RepaymentService repaymentService,
                                    AccountingService accountingService,
                                    OutboxService outboxService) {
        this.loanService = loanService;
        this.creditService = creditService;
        this.repaymentService = repaymentService;
        this.accountingService = accountingService;
        this.outboxService = outboxService;
    }

    @Transactional
    public void complete(PaymentOrder payment) {
        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            return;
        }
        if (payment.getBizType() == PaymentBizType.DISBURSEMENT) {
            completeDisbursement(payment);
        } else {
            completeRepayment(payment);
        }
    }

    /**
     * 贷款发完完成
     * @param payment
     */
    private void completeDisbursement(PaymentOrder payment) {
        String loanId = payment.getLoanId() != null ? payment.getLoanId() : payment.getBizId();
        Loan loan = loanService.require(loanId);
        if (loan.getStatus() == LoanStatus.ACTIVE) {
            return;
        }
        accountingService.postDisbursement(payment, loan);
        creditService.consume(loan.getCreditAccountId(), payment.getAmountMinor(), "LOAN", loan.getId());
        loanService.activate(loan.getId());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("loanId", loan.getId());
        payload.put("paymentNo", payment.getPaymentNo());
        payload.put("amountMinor", payment.getAmountMinor());
        outboxService.append("LOAN", loan.getId(), "LOAN_DISBURSED", payload);
    }

    private void completeRepayment(PaymentOrder payment) {
        Loan loan = loanService.require(payment.getLoanId());
        Optional<Repayment> existing = repaymentService.findByPaymentOrderId(payment.getId());
        long accruedInterestBefore = loan.getAccruedInterestMinor();

        Repayment repayment = existing.orElseGet(() -> repaymentService.allocate(
                payment.getBizId(),
                payment.getId(),
                payment.getLoanId(),
                payment.getCustomerId(),
                payment.getAmountMinor()
        ));

        accountingService.postRepayment(payment, repayment, accruedInterestBefore);
        creditService.releaseRepaidPrincipal(loan.getCreditAccountId(), repayment.getPrincipalMinor(),
                "REPAYMENT", repayment.getId());

        if (existing.isEmpty()) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("loanId", loan.getId());
            payload.put("repaymentNo", repayment.getRepaymentNo());
            payload.put("amountMinor", repayment.getAmountMinor());
            payload.put("principalMinor", repayment.getPrincipalMinor());
            payload.put("interestMinor", repayment.getInterestMinor());
            outboxService.append("LOAN", loan.getId(), "LOAN_REPAYMENT_RECEIVED", payload);
        }
    }
}
