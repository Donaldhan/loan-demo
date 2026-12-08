package com.loandemo.common.time;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 菲律宾业务统一使用 Asia/Manila（UTC+8）作为业务时区，数据库时间统一存 UTC。
 */
public final class BusinessDates {

    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Manila");

    private BusinessDates() {
    }

    public static LocalDate businessDate(Instant instant) {
        return instant.atZone(BUSINESS_ZONE).toLocalDate();
    }

    public static LocalDate businessDate(Instant instant, ZoneId zone) {
        return instant.atZone(zone).toLocalDate();
    }
}
