package com.loandemo.reconciliation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "reconciliation_task",
        uniqueConstraints = @UniqueConstraint(name = "uk_reconciliation_task_no", columnNames = "task_no"))
@Getter
@NoArgsConstructor
public class ReconciliationTask {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "task_no", nullable = false, length = 32)
    private String taskNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "reconciliation_type", nullable = false, length = 32)
    private ReconciliationType reconciliationType;

    @Column(name = "business_date", nullable = false)
    private LocalDate businessDate;

    @Column(nullable = false, length = 8)
    private String currency;

    @Column(name = "source_system", nullable = false, length = 32)
    private String sourceSystem;

    @Column(name = "target_system", nullable = false, length = 32)
    private String targetSystem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ReconciliationTaskStatus status;

    @Column(name = "total_count", nullable = false)
    private int totalCount;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "unmatched_count", nullable = false)
    private int unmatchedCount;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    public static ReconciliationTask create(String id,
                                            String taskNo,
                                            ReconciliationType type,
                                            LocalDate businessDate,
                                            String currency,
                                            String sourceSystem,
                                            String targetSystem,
                                            Instant now) {
        ReconciliationTask task = new ReconciliationTask();
        task.id = id;
        task.taskNo = taskNo;
        task.reconciliationType = type;
        task.businessDate = businessDate;
        task.currency = currency;
        task.sourceSystem = sourceSystem;
        task.targetSystem = targetSystem;
        task.status = ReconciliationTaskStatus.CREATED;
        task.startedAt = now;
        return task;
    }

    public void begin(Instant now) {
        this.status = ReconciliationTaskStatus.COLLECTING;
        this.startedAt = now;
    }

    public void startMatching() {
        this.status = ReconciliationTaskStatus.MATCHING;
    }

    public void startResolving() {
        this.status = ReconciliationTaskStatus.RESOLVING;
    }

    public void complete(ReconciliationTaskStatus finalStatus,
                         int totalCount,
                         int matchedCount,
                         int unmatchedCount,
                         Instant now) {
        this.status = finalStatus;
        this.totalCount = totalCount;
        this.matchedCount = matchedCount;
        this.unmatchedCount = unmatchedCount;
        this.finishedAt = now;
    }

    public void markFailed(Instant now) {
        this.status = ReconciliationTaskStatus.FAILED;
        this.finishedAt = now;
    }
}
