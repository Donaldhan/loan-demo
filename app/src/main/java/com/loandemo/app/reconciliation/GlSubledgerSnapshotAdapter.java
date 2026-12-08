package com.loandemo.app.reconciliation;

import com.loandemo.ledger.LedgerQueryService;
import com.loandemo.reconciliation.ReconciliationSnapshotPort;
import com.loandemo.reconciliation.ReconciliationType;
import com.loandemo.reconciliation.SnapshotRow;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 总分账对账：总账控制账户余额 vs 明细账户余额汇总。
 */
@Component
public class GlSubledgerSnapshotAdapter implements ReconciliationSnapshotPort {

    private final LedgerQueryService ledgerQueryService;

    public GlSubledgerSnapshotAdapter(LedgerQueryService ledgerQueryService) {
        this.ledgerQueryService = ledgerQueryService;
    }

    @Override
    public ReconciliationType type() {
        return ReconciliationType.GL_SUBLEDGER;
    }

    @Override
    public List<SnapshotRow> collectSource(LocalDate businessDate, String currency) {
        return ledgerQueryService.controlBalances().stream()
                .filter(balance -> balance.currency().equals(currency))
                .map(balance -> new SnapshotRow(
                        balance.accountCode(),
                        balance.balanceMinor(),
                        balance.currency(),
                        "SUCCESS",
                        balance.updatedAt(),
                        "glBalance=" + balance.balanceMinor()))
                .toList();
    }

    @Override
    public List<SnapshotRow> collectTarget(LocalDate businessDate, String currency) {
        return ledgerQueryService.subledgerBalances().stream()
                .filter(balance -> balance.currency().equals(currency))
                .map(balance -> new SnapshotRow(
                        balance.accountCode(),
                        balance.balanceMinor(),
                        balance.currency(),
                        "SUCCESS",
                        balance.updatedAt(),
                        "subledgerBalance=" + balance.balanceMinor()))
                .toList();
    }
}
