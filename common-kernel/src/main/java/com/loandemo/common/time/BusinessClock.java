package com.loandemo.common.time;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public interface BusinessClock {

    Instant now();

    LocalDate businessDate();

    ZoneId businessZone();
}
