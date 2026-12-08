package com.loandemo.app;

import com.loandemo.app.service.AccountingService;
import com.loandemo.app.service.InterestAccrualUseCase;
import com.loandemo.app.service.LoanDisbursementUseCase;
import com.loandemo.app.service.PaymentCompletionService;
import com.loandemo.app.service.RepaymentUseCase;
import com.loandemo.credit.CreditAccount;
import com.loandemo.credit.CreditService;
import com.loandemo.identity.Customer;
import com.loandemo.identity.IdentityService;
import com.loandemo.ledger.EntryDirection;
import com.loandemo.ledger.GlControlBalance;
import com.loandemo.ledger.GlControlBalanceRepository;
import com.loandemo.ledger.LedgerEntry;
import com.loandemo.ledger.LedgerService;
import com.loandemo.ledger.LedgerTransaction;
import com.loandemo.ledger.LedgerTransactionRepository;
import com.loandemo.ledger.LedgerTransactionStatus;
import com.loandemo.loan.Loan;
import com.loandemo.loan.LoanService;
import com.loandemo.loan.LoanStatus;
import com.loandemo.loan.RepaymentSchedule;
import com.loandemo.payment.PaymentOrder;
import com.loandemo.payment.PaymentService;
import com.loandemo.payment.PaymentStatus;
import com.loandemo.reconciliation.ReconciliationDiff;
import com.loandemo.reconciliation.ReconciliationDiffRepository;
import com.loandemo.reconciliation.ReconciliationService;
import com.loandemo.reconciliation.ReconciliationTask;
import com.loandemo.reconciliation.ReconciliationTaskStatus;
import com.loandemo.reconciliation.ReconciliationType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static com.loandemo.ledger.AccountCode.LOAN_PRINCIPAL_RECEIVABLE;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CreditPlatformIntegrationTest {

    private static final BigDecimal RATE = new BigDecimal("0.24");
    private static final String PHP = "PHP";
    private static int sequence = 0;

    @Autowired
    private IdentityService identityService;
    @Autowired
    private CreditService creditService;
    @Autowired
    private LoanDisbursementUseCase loanDisbursementUseCase;
    @Autowired
    private LoanService loanService;
    @Autowired
    private InterestAccrualUseCase interestAccrualUseCase;
    @Autowired
    private RepaymentUseCase repaymentUseCase;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private PaymentCompletionService paymentCompletionService;
    @Autowired
    private AccountingService accountingService;
    @Autowired
    private LedgerService ledgerService;
    @Autowired
    private LedgerTransactionRepository ledgerTransactionRepository;
    @Autowired
    private GlControlBalanceRepository glControlBalanceRepository;
    @Autowired
    private ReconciliationService reconciliationService;
    @Autowired
    private ReconciliationDiffRepository reconciliationDiffRepository;

    @Test
    void disbursementCreatesScheduleCompletesCreditAndBalancedLedger() {
        Customer customer = onboard(2_000_000L);

        LoanDisbursementUseCase.LoanDisbursementResult result =
                loanDisbursementUseCase.apply(customer.getId(), 1_000_000L, 12, RATE, "working capital");

        assertThat(result.payment().getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(result.loan().getStatus()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(loanService.schedules(result.loan().getId())).hasSize(12);

        CreditAccount account = creditService.requireByCustomer(customer.getId());
        assertThat(account.getUsedMinor()).isEqualTo(1_000_000L);
        assertThat(account.getFrozenMinor()).isZero();
        assertThat(account.isConsistent()).isTrue();

        LedgerTransaction transaction = onlyTransaction("LOAN_DISBURSEMENT", result.payment().getPaymentNo());
        assertThat(transaction.getStatus()).isEqualTo(LedgerTransactionStatus.POSTED);
        assertBalanced(transaction, 1_000_000L);
    }

    @Test
    void duplicatePostingIsIdempotent() {
        Customer customer = onboard(2_000_000L);
        LoanDisbursementUseCase.LoanDisbursementResult result =
                loanDisbursementUseCase.apply(customer.getId(), 1_000_000L, 12, RATE, "idempotency");

        accountingService.postDisbursement(result.payment(), result.loan());
        accountingService.postDisbursement(result.payment(), result.loan());

        assertThat(ledgerTransactionRepository
                .findByBusinessTypeAndBusinessId("LOAN_DISBURSEMENT", result.payment().getPaymentNo()))
                .hasSize(1);
    }

    @Test
    void repaymentAllocatesInterestAndPrincipalAndReleasesCredit() {
        Customer customer = onboard(2_000_000L);
        LoanDisbursementUseCase.LoanDisbursementResult result =
                loanDisbursementUseCase.apply(customer.getId(), 1_000_000L, 12, RATE, "repayment");
        String loanId = result.loan().getId();

        interestAccrualUseCase.accrue(loanId);

        List<RepaymentSchedule> schedules = loanService.schedules(loanId);
        RepaymentSchedule first = schedules.get(0);
        long repayAmount = first.getPrincipalDueMinor() + first.getInterestDueMinor();

        RepaymentUseCase.RepaymentResult repayment = repaymentUseCase.repay(loanId, repayAmount);

        assertThat(repayment.repayment()).isNotNull();
        assertThat(repayment.repayment().getPrincipalMinor()).isEqualTo(first.getPrincipalDueMinor());
        assertThat(repayment.repayment().getInterestMinor()).isEqualTo(first.getInterestDueMinor());
        assertThat(repayment.loan().getOutstandingPrincipalMinor())
                .isEqualTo(1_000_000L - first.getPrincipalDueMinor());

        CreditAccount account = creditService.requireByCustomer(customer.getId());
        assertThat(account.getUsedMinor()).isEqualTo(1_000_000L - first.getPrincipalDueMinor());
        assertThat(account.isConsistent()).isTrue();

        LedgerTransaction transaction = onlyTransaction("LOAN_REPAYMENT", repayment.payment().getPaymentNo());
        assertBalanced(transaction, repayAmount);
    }

    @Test
    void paymentTimeoutIsResolvedByReconciliation() {
        Customer customer = onboard(2_000_000L);
        long amount = 1_000_077L;

        LoanDisbursementUseCase.LoanDisbursementResult result =
                loanDisbursementUseCase.apply(customer.getId(), amount, 12, RATE, "timeout");
        assertThat(result.payment().getStatus()).isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(result.loan().getStatus()).isEqualTo(LoanStatus.DISBURSEMENT_PENDING);

        ReconciliationTask task = reconciliationService.run(
                ReconciliationType.PAYMENT_CHANNEL, LocalDate.now(), PHP);

        assertThat(task.getStatus()).isEqualTo(ReconciliationTaskStatus.CLOSED);
        PaymentOrder payment = paymentService.require(result.payment().getPaymentNo());
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(loanService.require(result.loan().getId()).getStatus()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(ledgerTransactionRepository
                .findByBusinessTypeAndBusinessId("LOAN_DISBURSEMENT", payment.getPaymentNo()))
                .hasSize(1);
    }

    @Test
    void missingLedgerEntryIsRepairedWithoutChargingAgain() {
        Customer customer = onboard(2_000_000L);
        CreditAccount account = creditService.requireByCustomer(customer.getId());

        Loan loan = loanService.apply(customer.getId(), account.getId(), 1_000_000L, RATE, 12, PHP, "ledger repair");
        loanService.approve(loan.getId());
        creditService.freeze(account.getId(), 1_000_000L, "LOAN", loan.getId());
        loanService.markContractSigned(loan.getId());
        loanService.markDisbursementPending(loan.getId());

        PaymentOrder payment = paymentService.request(
                com.loandemo.payment.PaymentBizType.DISBURSEMENT,
                loan.getId(), loan.getId(), customer.getId(), 1_000_000L, PHP);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);

        ReconciliationTask task = reconciliationService.run(
                ReconciliationType.PAYMENT_LEDGER, LocalDate.now(), PHP);

        assertThat(task.getStatus()).isEqualTo(ReconciliationTaskStatus.CLOSED);
        List<ReconciliationDiff> diffs = reconciliationDiffRepository.findByTaskId(task.getId());
        assertThat(diffs).hasSize(1);
        assertThat(diffs.get(0).getResolutionReference()).contains("ledger posted");
        assertThat(ledgerTransactionRepository
                .findByBusinessTypeAndBusinessId("LOAN_DISBURSEMENT", payment.getPaymentNo()))
                .hasSize(1);
        assertThat(loanService.require(loan.getId()).getStatus()).isEqualTo(LoanStatus.ACTIVE);
    }

    @Test
    void glSubledgerMismatchIsRebuiltFromEntries() {
        Customer customer = onboard(2_000_000L);
        loanDisbursementUseCase.apply(customer.getId(), 1_000_000L, 12, RATE, "gl repair");

        GlControlBalance control = glControlBalanceRepository
                .findByAccountCodeAndCurrency(LOAN_PRINCIPAL_RECEIVABLE, PHP)
                .orElseThrow();
        control.reset(control.getDebitTotalMinor() + 100L, control.getCreditTotalMinor(), Instant.now());
        glControlBalanceRepository.save(control);

        ReconciliationTask task = reconciliationService.run(
                ReconciliationType.GL_SUBLEDGER, LocalDate.now(), PHP);

        assertThat(task.getStatus()).isEqualTo(ReconciliationTaskStatus.CLOSED);
        GlControlBalance repaired = glControlBalanceRepository
                .findByAccountCodeAndCurrency(LOAN_PRINCIPAL_RECEIVABLE, PHP)
                .orElseThrow();
        assertThat(repaired.getBalanceMinor()).isEqualTo(1_000_000L);
    }

    private Customer onboard(long limitMinor) {
        String suffix = String.format("%06d", ++sequence);
        Customer customer = identityService.register("Test User " + suffix, "0917" + suffix);
        identityService.verifyKyc(customer.getId(), "PASSPORT", "P" + suffix);
        creditService.openAccount(customer.getId(), limitMinor, PHP);
        return customer;
    }

    private LedgerTransaction onlyTransaction(String businessType, String businessId) {
        List<LedgerTransaction> transactions = ledgerTransactionRepository
                .findByBusinessTypeAndBusinessId(businessType, businessId);
        assertThat(transactions).hasSize(1);
        return transactions.get(0);
    }

    private void assertBalanced(LedgerTransaction transaction, long expectedAmount) {
        List<LedgerEntry> entries = ledgerService.entriesOf(transaction.getId());
        long debit = entries.stream()
                .filter(entry -> entry.getDirection() == EntryDirection.DEBIT)
                .mapToLong(LedgerEntry::getAmountMinor)
                .sum();
        long credit = entries.stream()
                .filter(entry -> entry.getDirection() == EntryDirection.CREDIT)
                .mapToLong(LedgerEntry::getAmountMinor)
                .sum();
        assertThat(debit).isEqualTo(expectedAmount);
        assertThat(credit).isEqualTo(expectedAmount);
    }
}
