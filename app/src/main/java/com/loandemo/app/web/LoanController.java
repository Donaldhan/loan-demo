package com.loandemo.app.web;

import com.loandemo.app.service.CollectionUseCase;
import com.loandemo.app.service.InterestAccrualUseCase;
import com.loandemo.app.service.LoanDisbursementUseCase;
import com.loandemo.app.service.RepaymentUseCase;
import com.loandemo.common.money.Currencies;
import com.loandemo.common.money.Money;
import com.loandemo.interest.InterestAccrual;
import com.loandemo.loan.Loan;
import com.loandemo.loan.LoanService;
import com.loandemo.loan.OverdueInfo;
import com.loandemo.loan.RepaymentSchedule;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/loans")
public class LoanController {

    private static final BigDecimal DEFAULT_ANNUAL_RATE = new BigDecimal("0.24");

    private final LoanDisbursementUseCase loanDisbursementUseCase;
    private final RepaymentUseCase repaymentUseCase;
    private final InterestAccrualUseCase interestAccrualUseCase;
    private final CollectionUseCase collectionUseCase;
    private final LoanService loanService;

    public LoanController(LoanDisbursementUseCase loanDisbursementUseCase,
                          RepaymentUseCase repaymentUseCase,
                          InterestAccrualUseCase interestAccrualUseCase,
                          CollectionUseCase collectionUseCase,
                          LoanService loanService) {
        this.loanDisbursementUseCase = loanDisbursementUseCase;
        this.repaymentUseCase = repaymentUseCase;
        this.interestAccrualUseCase = interestAccrualUseCase;
        this.collectionUseCase = collectionUseCase;
        this.loanService = loanService;
    }

    @PostMapping
    public LoanDisbursementUseCase.LoanDisbursementResult apply(@RequestBody ApplyLoanRequest request) {
        String currency = Currencies.PHP;
        long amountMinor = Money.ofMajor(request.amount(), currency).minor();
        BigDecimal rate = request.annualRate() == null ? DEFAULT_ANNUAL_RATE : request.annualRate();
        return loanDisbursementUseCase.apply(
                request.customerId(), amountMinor, request.termMonths(), rate, request.purpose());
    }

    @GetMapping("/{loanId}")
    public Loan get(@PathVariable String loanId) {
        return loanService.require(loanId);
    }

    @GetMapping("/{loanId}/schedules")
    public List<RepaymentSchedule> schedules(@PathVariable String loanId) {
        return loanService.schedules(loanId);
    }

    @PostMapping("/{loanId}/repayments")
    public RepaymentUseCase.RepaymentResult repay(@PathVariable String loanId,
                                                  @RequestBody RepayRequest request) {
        Loan loan = loanService.require(loanId);
        long amountMinor = Money.ofMajor(request.amount(), loan.getCurrency()).minor();
        return repaymentUseCase.repay(loanId, amountMinor);
    }

    /**
     * 按日计提利息
     * @param loanId
     * @return
     */
    @PostMapping("/{loanId}/interest-accruals")
    public InterestAccrual accrue(@PathVariable String loanId) {
        return interestAccrualUseCase.accrue(loanId);
    }

    /**
     * 刷新逾期与催收案件
     * @param loanId
     * @return
     */
    @PostMapping("/{loanId}/refresh-overdue")
    public OverdueInfo refreshOverdue(@PathVariable String loanId) {
        return collectionUseCase.refresh(loanId);
    }

    public record ApplyLoanRequest(String customerId,
                                   BigDecimal amount,
                                   int termMonths,
                                   BigDecimal annualRate,
                                   String purpose) {
    }

    public record RepayRequest(BigDecimal amount) {
    }
}
