package com.loandemo.reconciliation;

import java.time.LocalDate;
import java.util.List;

/**
 * 对账数据源端口。由基础设施层（app 模块）提供各业务系统的快照适配器。
 */
public interface ReconciliationSnapshotPort {

    ReconciliationType type();

    List<SnapshotRow> collectSource(LocalDate businessDate, String currency);

    List<SnapshotRow> collectTarget(LocalDate businessDate, String currency);
}
