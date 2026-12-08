package com.loandemo.reconciliation;

public record DiffCandidate(
        String businessId,
        DiffType diffType,
        Long sourceAmountMinor,
        Long targetAmountMinor,
        String sourceStatus,
        String targetStatus
) {
}
