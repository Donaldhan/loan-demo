package com.loandemo.reconciliation;

public enum ReconciliationTaskStatus {
    CREATED,
    COLLECTING,
    MATCHING,
    DIFF_DETECTED,
    RESOLVING,
    CLOSED,
    FAILED
}
