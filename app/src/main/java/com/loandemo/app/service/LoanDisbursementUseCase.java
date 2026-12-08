package com.loandemo.app.service;

import com.loandemo.common.error.DomainException;
import com.loandemo.contract.ContractService;
import com.loandemo.credit.CreditAccount;
import com.loandemo.credit.CreditService;
import com.loandemo.identity.Customer;
import com.loandemo.identity.CustomerStatus;
import com.loandemo.identity.IdentityService;
import com.loandemo.loan.Loan;
import com.loandemo.loan.LoanService;
import com.loandemo.payment.PaymentOrder;
import com.loandemo.payment.PaymentService;
import com.loandemo.payment.PaymentStatus;
import com.loandemo.risk.RiskAssessment;
import com.loandemo.risk.RiskDecision;
import com.loandemo.risk.RiskService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static com.loandemo.payment.PaymentBizType.DISBURSEMENT;

/**
 * 放款 Saga：
 * 冻结额度 -> 合同签署 -> 支付 -> 账务入账 -> 冻结转已用 -> 激活贷款。
 * 支付成功前失败会释放额度并取消贷款；支付超时保持 UNKNOWN，交由查询和对账处理。
 */
@Service
public class LoanDisbursementUseCase {

    private final IdentityService identityService;
    private final RiskService riskService;
    private final CreditService creditService;
    private final LoanService loanService;
    private final ContractService contractService;
    private final PaymentService paymentService;
    private final PaymentCompletionService paymentCompletionService;

    public LoanDisbursementUseCase(IdentityService identityService,
                                   RiskService riskService,
                                   CreditService creditService,
                                   LoanService loanService,
                                   ContractService contractService,
                                   PaymentService paymentService,
                                   PaymentCompletionService paymentCompletionService) {
        this.identityService = identityService;
        this.riskService = riskService;
        this.creditService = creditService;
        this.loanService = loanService;
        this.contractService = contractService;
        this.paymentService = paymentService;
        this.paymentCompletionService = paymentCompletionService;
    }

    @Transactional
    public LoanDisbursementResult apply(String customerId,
                                        long amountMinor,
                                        int termMonths,
                                        BigDecimal annualRate,
                                        String purpose) {
        Customer customer = identityService.requireCustomer(customerId);
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new DomainException("CUSTOMER_NOT_ACTIVE", "customer is not active");
        }
        if (!identityService.isKycVerified(customerId)) {
            throw new DomainException("KYC_REQUIRED", "customer has not passed KYC");
        }

        RiskAssessment assessment = riskService.assess(customerId, amountMinor, termMonths);
        if (assessment.getDecision() == RiskDecision.REJECT) {
            throw new DomainException("RISK_REJECTED", assessment.getReason());
        }

        CreditAccount account = creditService.requireByCustomer(customerId);
        String currency = account.getCurrency();

        Loan loan = loanService.apply(customerId, account.getId(), amountMinor, annualRate, termMonths, currency, purpose);
        loanService.approve(loan.getId());
        creditService.freeze(account.getId(), amountMinor, "LOAN", loan.getId());

        try {
            contractService.generateAndSign(loan.getId(), customerId, amountMinor, annualRate, termMonths, currency);
            loanService.markContractSigned(loan.getId());
            loanService.markDisbursementPending(loan.getId());
        } catch (RuntimeException e) {
            creditService.release(account.getId(), amountMinor, "LOAN", loan.getId());
            loanService.cancel(loan.getId());
            throw e;
        }

        PaymentOrder payment;
        try {
            payment = paymentService.request(
                    DISBURSEMENT, loan.getId(), loan.getId(), customerId, amountMinor, currency);
        } catch (RuntimeException e) {
            creditService.release(account.getId(), amountMinor, "LOAN", loan.getId());
            loanService.cancel(loan.getId());
            throw e;
        }

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            paymentCompletionService.complete(payment);
        } else if (payment.getStatus() == PaymentStatus.FAILED) {
            creditService.release(account.getId(), amountMinor, "LOAN", loan.getId());
            loanService.markDisbursementFailed(loan.getId());
        }
        // UNKNOWN: 不盲目重试，等待渠道查询或对账处理。

        return new LoanDisbursementResult(loanService.require(loan.getId()), payment);
    }

    public record LoanDisbursementResult(Loan loan, PaymentOrder payment) {
    }
}
