package com.loandemo.reconciliation;

/**
 * 差异自动修复端口。对账模块只声明能力，具体修复动作由 app 编排层实现，
 * 避免对账模块反向依赖业务写模型。
 */
public interface ReconciliationRepairPort {

    boolean supports(ReconciliationType type, DiffType diffType);

    RepairResult repair(ReconciliationType type, DiffType diffType, String businessId, String currency);
}
