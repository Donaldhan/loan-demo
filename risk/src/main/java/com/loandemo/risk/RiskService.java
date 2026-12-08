package com.loandemo.risk;

import com.loandemo.common.id.Ids;
import com.loandemo.common.time.BusinessClock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 简化版风控规则：
 * - 单笔金额上限 20,000 PHP，期限上限 24 个月；
 * - 其余按金额区间给出评分，评分低于 600 拒绝。
 */
@Service
public class RiskService {

    public static final long MAX_SINGLE_LOAN_MINOR = 2_000_000L;

    private final RiskAssessmentRepository repository;
    private final BusinessClock clock;

    public RiskService(RiskAssessmentRepository repository, BusinessClock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public RiskAssessment assess(String customerId, long amountMinor, int termMonths) {
        int score = 650;
        RiskDecision decision = RiskDecision.APPROVE;
        String reason = "standard approval";

        if (amountMinor > MAX_SINGLE_LOAN_MINOR) {
            score = 520;
            decision = RiskDecision.REJECT;
            reason = "amount exceeds single loan limit";
        } else if (amountMinor > 1_000_000L) {
            score = 610;
            reason = "medium amount, manual review threshold";
        }
        if (termMonths > 24) {
            score = Math.min(score, 560);
            decision = RiskDecision.REJECT;
            reason = "term exceeds 24 months";
        }
        if (termMonths <= 0) {
            score = 500;
            decision = RiskDecision.REJECT;
            reason = "invalid term";
        }
        if (score < 600 && decision != RiskDecision.REJECT) {
            decision = RiskDecision.REJECT;
        }

        return repository.save(RiskAssessment.create(
                Ids.uuid(), customerId, amountMinor, termMonths, score, decision, reason, clock.now()
        ));
    }
}
