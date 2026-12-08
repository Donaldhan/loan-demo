package com.loandemo.platform.time;

import com.loandemo.common.time.BusinessClock;
import com.loandemo.common.time.BusinessDates;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

@Component
public class SystemBusinessClock implements BusinessClock {

    @Override
    public Instant now() {
        return Instant.now();
    }

    @Override
    public LocalDate businessDate() {
        return LocalDate.now(BusinessDates.BUSINESS_ZONE);
    }

    @Override
    public ZoneId businessZone() {
        return BusinessDates.BUSINESS_ZONE;
    }
}
