package com.loandemo.reconciliation;

public record RepairResult(boolean repaired, String detail) {

    public static RepairResult success(String detail) {
        return new RepairResult(true, detail);
    }

    public static RepairResult failed(String detail) {
        return new RepairResult(false, detail);
    }
}
