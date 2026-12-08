package com.loandemo.app.reconciliation;

import com.loandemo.app.service.PaymentCompletionService;
import com.loandemo.ledger.LedgerService;
import com.loandemo.payment.PaymentOrder;
import com.loandemo.payment.PaymentService;
import com.loandemo.payment.PaymentStatus;
import com.loandemo.reconciliation.DiffType;
import com.loandemo.reconciliation.ReconciliationRepairPort;
import com.loandemo.reconciliation.ReconciliationType;
import com.loandemo.reconciliation.RepairResult;
import org.springframework.stereotype.Component;

/**
 * 自动修复边界：
 * - 支付成功但账本缺失：补记账，绝不重新扣款/放款；
 * - 平台支付状态 UNKNOWN 而渠道已成功：先查渠道再修状态并补记账；
 * - 总账与明细账余额不一致：从分录重建余额投影。
 * 其余差异一律进入人工审核。
 */
@Component
public class ReconciliationRepairAdapter implements ReconciliationRepairPort {

    private final PaymentService paymentService;
    private final PaymentCompletionService paymentCompletionService;
    private final LedgerService ledgerService;

    public ReconciliationRepairAdapter(PaymentService paymentService,
                                       PaymentCompletionService paymentCompletionService,
                                       LedgerService ledgerService) {
        this.paymentService = paymentService;
        this.paymentCompletionService = paymentCompletionService;
        this.ledgerService = ledgerService;
    }

    @Override
    public boolean supports(ReconciliationType type, DiffType diffType) {
        if (type == ReconciliationType.PAYMENT_LEDGER && diffType == DiffType.MISSING_IN_TARGET) {
            return true;
        }
        if (type == ReconciliationType.PAYMENT_CHANNEL
                && (diffType == DiffType.STATUS_MISMATCH || diffType == DiffType.PENDING_RECONCILIATION)) {
            return true;
        }
        return type == ReconciliationType.GL_SUBLEDGER && diffType == DiffType.BALANCE_MISMATCH;
    }

    @Override
    public RepairResult repair(ReconciliationType type,
                               DiffType diffType,
                               String businessId,
                               String currency) {
        if (type == ReconciliationType.PAYMENT_LEDGER && diffType == DiffType.MISSING_IN_TARGET) {
            return postMissingLedger(businessId);
        }
        if (type == ReconciliationType.PAYMENT_CHANNEL
                && (diffType == DiffType.STATUS_MISMATCH || diffType == DiffType.PENDING_RECONCILIATION)) {
            return refreshPaymentStatus(businessId);
        }
        if (type == ReconciliationType.GL_SUBLEDGER && diffType == DiffType.BALANCE_MISMATCH) {
            LedgerService.RebuildResult result = ledgerService.rebuildBalances();
            return RepairResult.success("rebuilt " + result.accountCount() + " account balances");
        }
        return RepairResult.failed("auto repair not supported");
    }

    private RepairResult postMissingLedger(String paymentNo) {
        PaymentOrder payment = paymentService.findByPaymentNo(paymentNo).orElse(null);
        if (payment == null) {
            return RepairResult.failed("payment not found: " + paymentNo);
        }
        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            return RepairResult.failed("payment is not successful: " + payment.getStatus());
        }
        paymentCompletionService.complete(payment);
        return RepairResult.success("ledger posted for " + paymentNo);
    }

    private RepairResult refreshPaymentStatus(String paymentNo) {
        PaymentOrder payment = paymentService.refreshFromChannel(paymentNo);
        if (payment.getStatus() == PaymentStatus.UNKNOWN) {
            return RepairResult.failed("channel still returns UNKNOWN");
        }
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            paymentCompletionService.complete(payment);
        }
        return RepairResult.success("payment status updated to " + payment.getStatus());
    }
}
