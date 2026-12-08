package com.loandemo.reconciliation;

import java.time.Instant;

public record SnapshotRow(
        String key,
        long amountMinor,
        String currency,
        String status,
        Instant transactionTime,
        String data
) {
}
