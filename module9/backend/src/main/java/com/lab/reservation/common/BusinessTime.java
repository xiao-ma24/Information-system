package com.lab.reservation.common;

import java.time.*;

/** All business dates and timestamps use the same zone, independently of the host. */
public final class BusinessTime {
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Clock CLOCK = Clock.system(ZONE);
    private BusinessTime() {}
    public static LocalDate today() { return LocalDate.now(CLOCK); }
    public static LocalDateTime now() { return LocalDateTime.now(CLOCK); }
}
