package com.loandemo.reconciliation;

public enum DiffType {
    AMOUNT_MISMATCH,
    STATUS_MISMATCH,
    MISSING_IN_TARGET,
    MISSING_IN_SOURCE,
    DUPLICATE,
    BALANCE_MISMATCH,
    PENDING_RECONCILIATION
}
