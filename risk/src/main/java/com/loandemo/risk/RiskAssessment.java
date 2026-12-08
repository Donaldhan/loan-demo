package com.loandemo.risk;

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
@Table(name = "risk_assessment", indexes = @Index(name = "idx_risk_customer", columnList = "customer_id"))
@Getter
@NoArgsConstructor
public class RiskAssessment {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "requested_amount_minor", nullable = false)
    private long requestedAmountMinor;

    @Column(name = "term_months", nullable = false)
    private int termMonths;

    @Column(nullable = false)
    private int score;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RiskDecision decision;

    @Column(length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static RiskAssessment create(String id,
                                        String customerId,
                                        long requestedAmountMinor,
                                        int termMonths,
                                        int score,
                                        RiskDecision decision,
                                        String reason,
                                        Instant createdAt) {
        RiskAssessment assessment = new RiskAssessment();
        assessment.id = id;
        assessment.customerId = customerId;
        assessment.requestedAmountMinor = requestedAmountMinor;
        assessment.termMonths = termMonths;
        assessment.score = score;
        assessment.decision = decision;
        assessment.reason = reason;
        assessment.createdAt = createdAt;
        return assessment;
    }
}
