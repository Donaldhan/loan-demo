package com.loandemo.app.reconciliation;

import com.loandemo.payment.ChannelStatement;
import com.loandemo.payment.ChannelStatementRepository;
import com.loandemo.payment.PaymentOrder;
import com.loandemo.payment.PaymentService;
import com.loandemo.reconciliation.ReconciliationSnapshotPort;
import com.loandemo.reconciliation.ReconciliationType;
import com.loandemo.reconciliation.SnapshotRow;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 资金账对账：平台支付单 vs 渠道结算流水。
 */
@Component
public class PaymentChannelSnapshotAdapter implements ReconciliationSnapshotPort {

    private final PaymentService paymentService;
    private final ChannelStatementRepository statementRepository;

    public PaymentChannelSnapshotAdapter(PaymentService paymentService,
                                         ChannelStatementRepository statementRepository) {
        this.paymentService = paymentService;
        this.statementRepository = statementRepository;
    }

    @Override
    public ReconciliationType type() {
        return ReconciliationType.PAYMENT_CHANNEL;
    }

    @Override
    public List<SnapshotRow> collectSource(LocalDate businessDate, String currency) {
        return paymentService.findAll().stream()
                .filter(payment -> payment.getCurrency().equals(currency))
                .map(payment -> new SnapshotRow(
                        payment.getPaymentNo(),
                        payment.getAmountMinor(),
                        payment.getCurrency(),
                        payment.getStatus().name(),
                        payment.getUpdatedAt(),
                        "bizType=" + payment.getBizType()
                                + ",bizId=" + payment.getBizId()
                                + ",channelTradeNo=" + payment.getChannelTradeNo()))
                .toList();
    }

    @Override
    public List<SnapshotRow> collectTarget(LocalDate businessDate, String currency) {
        return statementRepository.findAll().stream()
                .filter(statement -> statement.getCurrency().equals(currency))
                .map(statement -> new SnapshotRow(
                        statement.getPaymentNo(),
                        statement.getAmountMinor(),
                        statement.getCurrency(),
                        statement.getStatus().name(),
                        statement.getSettledAt(),
                        "channelTradeNo=" + statement.getChannelTradeNo()
                                + ",businessDate=" + statement.getBusinessDate()))
                .toList();
    }
}
