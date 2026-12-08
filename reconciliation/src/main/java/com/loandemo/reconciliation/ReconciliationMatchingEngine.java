package com.loandemo.reconciliation;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * 匹配引擎：
 * - 业务唯一号匹配；
 * - 金额、状态比较；
 * - 源/目标缺失、重复、跨期未达；
 * - 总账/明细账使用余额科目作为匹配键。
 */
@Component
public class ReconciliationMatchingEngine {

    public MatchResult match(List<SnapshotRow> sources,
                             List<SnapshotRow> targets,
                             ReconciliationType type) {
        Map<String, List<SnapshotRow>> sourceByKey = groupByKey(sources);
        Map<String, List<SnapshotRow>> targetByKey = groupByKey(targets);

        Set<String> keys = new TreeSet<>();
        keys.addAll(sourceByKey.keySet());
        keys.addAll(targetByKey.keySet());

        List<DiffCandidate> diffs = new ArrayList<>();
        int matched = 0;

        for (String key : keys) {
            List<SnapshotRow> sourceRows = sourceByKey.getOrDefault(key, List.of());
            List<SnapshotRow> targetRows = targetByKey.getOrDefault(key, List.of());

            if (sourceRows.size() > 1 || targetRows.size() > 1) {
                diffs.add(new DiffCandidate(
                        key,
                        DiffType.DUPLICATE,
                        firstAmount(sourceRows),
                        firstAmount(targetRows),
                        firstStatus(sourceRows),
                        firstStatus(targetRows)
                ));
                continue;
            }

            SnapshotRow source = sourceRows.isEmpty() ? null : sourceRows.get(0);
            SnapshotRow target = targetRows.isEmpty() ? null : targetRows.get(0);

            if (source == null) {
                if (target != null && target.amountMinor() == 0L) {
                    matched++;
                    continue;
                }
                diffs.add(new DiffCandidate(key, DiffType.MISSING_IN_SOURCE, null,
                        target == null ? null : target.amountMinor(), null,
                        target == null ? null : target.status()));
                continue;
            }
            if (target == null) {
                if (source.amountMinor() == 0L) {
                    matched++;
                    continue;
                }
                DiffType diffType = "UNKNOWN".equals(source.status())
                        ? DiffType.PENDING_RECONCILIATION
                        : DiffType.MISSING_IN_TARGET;
                diffs.add(new DiffCandidate(key, diffType, source.amountMinor(), null,
                        source.status(), null));
                continue;
            }

            boolean keyDiff = false;
            if (source.amountMinor() != target.amountMinor()) {
                DiffType amountDiffType = type == ReconciliationType.GL_SUBLEDGER
                        ? DiffType.BALANCE_MISMATCH
                        : DiffType.AMOUNT_MISMATCH;
                diffs.add(new DiffCandidate(key, amountDiffType,
                        source.amountMinor(), target.amountMinor(), source.status(), target.status()));
                keyDiff = true;
            }
            if (comparesStatus(type) && !Objects.equals(source.status(), target.status())) {
                diffs.add(new DiffCandidate(key, DiffType.STATUS_MISMATCH,
                        source.amountMinor(), target.amountMinor(), source.status(), target.status()));
                keyDiff = true;
            }
            if (!keyDiff) {
                matched++;
            }
        }

        int unmatched = keys.size() - matched;
        return new MatchResult(keys.size(), matched, unmatched, diffs);
    }

    private boolean comparesStatus(ReconciliationType type) {
        return type == ReconciliationType.PAYMENT_CHANNEL || type == ReconciliationType.PAYMENT_LEDGER;
    }

    private Map<String, List<SnapshotRow>> groupByKey(List<SnapshotRow> rows) {
        Map<String, List<SnapshotRow>> grouped = new HashMap<>();
        for (SnapshotRow row : rows) {
            grouped.computeIfAbsent(row.key(), key -> new ArrayList<>()).add(row);
        }
        return grouped;
    }

    private Long firstAmount(List<SnapshotRow> rows) {
        return rows.isEmpty() ? null : rows.get(0).amountMinor();
    }

    private String firstStatus(List<SnapshotRow> rows) {
        return rows.isEmpty() ? null : rows.get(0).status();
    }
}
