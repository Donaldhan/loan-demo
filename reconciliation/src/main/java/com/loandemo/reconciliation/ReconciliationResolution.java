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
 * 差异处理审计记录：保留修复前/后数据、操作人和原因。
 */
@Entity
@Table(name = "reconciliation_resolution",
        indexes = @Index(name = "idx_resolution_diff", columnList = "diff_id"))
@Getter
@NoArgsConstructor
public class ReconciliationResolution {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "diff_id", nullable = false, length = 64)
    private String diffId;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_type", nullable = false, length = 32)
    private ResolutionType resolutionType;

    @Column(name = "operated_by", nullable = false, length = 64)
    private String operator;

    @Column(name = "before_data", length = 4000)
    private String beforeData;

    @Column(name = "after_data", length = 4000)
    private String afterData;

    @Column(length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static ReconciliationResolution create(String id,
                                                  String diffId,
                                                  ResolutionType type,
                                                  String operator,
                                                  String beforeData,
                                                  String afterData,
                                                  String reason,
                                                  Instant now) {
        ReconciliationResolution resolution = new ReconciliationResolution();
        resolution.id = id;
        resolution.diffId = diffId;
        resolution.resolutionType = type;
        resolution.operator = operator;
        resolution.beforeData = beforeData;
        resolution.afterData = afterData;
        resolution.reason = reason;
        resolution.createdAt = now;
        return resolution;
    }
}
