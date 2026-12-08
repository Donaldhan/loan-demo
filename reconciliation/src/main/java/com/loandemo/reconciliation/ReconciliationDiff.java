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

@Entity
@Table(name = "reconciliation_diff",
        indexes = @Index(name = "idx_reconciliation_diff_task", columnList = "task_id"))
@Getter
@NoArgsConstructor
public class ReconciliationDiff {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "task_id", nullable = false, length = 64)
    private String taskId;

    @Column(name = "business_id", nullable = false, length = 96)
    private String businessId;

    @Enumerated(EnumType.STRING)
    @Column(name = "diff_type", nullable = false, length = 32)
    private DiffType diffType;

    @Column(name = "source_amount_minor")
    private Long sourceAmountMinor;

    @Column(name = "target_amount_minor")
    private Long targetAmountMinor;

    @Column(name = "source_status", length = 24)
    private String sourceStatus;

    @Column(name = "target_status", length = 24)
    private String targetStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "diff_status", nullable = false, length = 24)
    private DiffStatus diffStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_type", length = 32)
    private ResolutionType resolutionType;

    @Column(name = "resolution_reference", length = 96)
    private String resolutionReference;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    public static ReconciliationDiff open(String id,
                                          String taskId,
                                          DiffCandidate candidate,
                                          Instant now) {
        ReconciliationDiff diff = new ReconciliationDiff();
        diff.id = id;
        diff.taskId = taskId;
        diff.businessId = candidate.businessId();
        diff.diffType = candidate.diffType();
        diff.sourceAmountMinor = candidate.sourceAmountMinor();
        diff.targetAmountMinor = candidate.targetAmountMinor();
        diff.sourceStatus = candidate.sourceStatus();
        diff.targetStatus = candidate.targetStatus();
        diff.diffStatus = DiffStatus.OPEN;
        diff.createdAt = now;
        return diff;
    }

    public void markAutoResolved(ResolutionType type, String reference, Instant now) {
        this.diffStatus = DiffStatus.AUTO_RESOLVED;
        this.resolutionType = type;
        this.resolutionReference = reference;
        this.resolvedAt = now;
    }

    public void markResolved(ResolutionType type, String reference, Instant now) {
        this.diffStatus = DiffStatus.RESOLVED;
        this.resolutionType = type;
        this.resolutionReference = reference;
        this.resolvedAt = now;
    }

    public void markManualReview(ResolutionType type, String reference) {
        this.diffStatus = DiffStatus.MANUAL_REVIEW;
        this.resolutionType = type;
        this.resolutionReference = reference;
    }
}
