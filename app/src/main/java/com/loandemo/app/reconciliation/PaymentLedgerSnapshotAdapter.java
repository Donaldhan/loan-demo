package com.loandemo.app.reconciliation;

import com.loandemo.ledger.LedgerQueryService;
import com.loandemo.payment.PaymentOrder;
import com.loandemo.payment.PaymentService;
import com.loandemo.payment.PaymentStatus;
import com.loandemo.reconciliation.ReconciliationSnapshotPort;
import com.loandemo.reconciliation.ReconciliationType;
import com.loandemo.reconciliation.SnapshotRow;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 会计账对账：支付成功单 vs 账本分录。
 */
@Component
public class PaymentLedgerSnapshotAdapter implements ReconciliationSnapshotPort {

    private final PaymentService paymentService;
    private final LedgerQueryService ledgerQueryService;

    public PaymentLedgerSnapshotAdapter(PaymentService paymentService,
                                        LedgerQueryService ledgerQueryService) {
        this.paymentService = paymentService;
        this.ledgerQueryService = ledgerQueryService;
    }

    @Override
    public ReconciliationType type() {
        return ReconciliationType.PAYMENT_LEDGER;
    }

    @Override
    public List<SnapshotRow> collectSource(LocalDate businessDate, String currency) {
        return paymentService.findByStatus(PaymentStatus.SUCCESS).stream()
                .filter(payment -> payment.getCurrency().equals(currency))
                .map(payment -> new SnapshotRow(
                        payment.getPaymentNo(),
                        payment.getAmountMinor(),
                        payment.getCurrency(),
                        "SUCCESS",
                        payment.getUpdatedAt(),
                        "bizType=" + payment.getBizType() + ",bizId=" + payment.getBizId()))
                .toList();
    }

    @Override
    public List<SnapshotRow> collectTarget(LocalDate businessDate, String currency) {
        return ledgerQueryService.paymentPostings().stream()
                .map(posting -> new SnapshotRow(
                        posting.businessId(),
                        posting.amountMinor(),
                        currency,
                        posting.status(),
                        posting.transactionTime(),
                        "businessType=" + posting.businessType()))
                .toList();
    }
}
