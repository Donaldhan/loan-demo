package com.loandemo.reconciliation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 对账原始记录（标准化后的源/目标快照），保留 source_data 便于审计追溯。
 */
@Entity
@Table(name = "reconciliation_record",
        indexes = @Index(name = "idx_reconciliation_record_task", columnList = "task_id"))
@Getter
@NoArgsConstructor
public class ReconciliationRecord {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "task_id", nullable = false, length = 64)
    private String taskId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private RecordSide side;

    @Column(name = "business_key", nullable = false, length = 96)
    private String businessKey;

    @Column(name = "business_id", nullable = false, length = 64)
    private String businessId;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "transaction_status", nullable = false, length = 24)
    private String transactionStatus;

    @Column(name = "transaction_time", nullable = false)
    private Instant transactionTime;

    @Column(name = "source_data", length = 4000)
    private String sourceData;

    public static ReconciliationRecord create(String id,
                                              String taskId,
                                              RecordSide side,
                                              SnapshotRow row) {
        ReconciliationRecord record = new ReconciliationRecord();
        record.id = id;
        record.taskId = taskId;
        record.side = side;
        record.businessKey = row.key();
        record.businessId = row.key();
        record.amountMinor = row.amountMinor();
        record.currency = row.currency();
        record.transactionStatus = row.status();
        record.transactionTime = row.transactionTime();
        record.sourceData = row.data();
        return record;
    }
}
