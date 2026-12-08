package com.loandemo.reconciliation;

import com.loandemo.common.money.Currencies;
import com.loandemo.common.time.BusinessDates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@ConditionalOnProperty(name = "reconciliation.enabled", havingValue = "true", matchIfMissing = true)
public class ReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationJob.class);

    private final ReconciliationService reconciliationService;

    public ReconciliationJob(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @Scheduled(cron = "${reconciliation.cron:0 30 2 * * *}")
    public void daily() {
        LocalDate businessDate = LocalDate.now(BusinessDates.BUSINESS_ZONE).minusDays(1);
        try {
            reconciliationService.runAll(businessDate, Currencies.PHP);
            log.info("daily reconciliation finished for {}", businessDate);
        } catch (Exception e) {
            log.error("daily reconciliation failed for {}", businessDate, e);
        }
    }
}
