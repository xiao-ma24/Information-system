package com.lab.reservation.common;

import com.lab.reservation.entity.Lab;
import com.lab.reservation.entity.ReservationRule;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Shared rules for creation, rescheduling and review. Intervals are [start, end). */
public final class ReservationRules {
    public static final List<String> ACTIVE_STATUSES = List.of("pending", "approved", "in-use");
    public static final List<String> EDITABLE_STATUSES = List.of("pending");
    private ReservationRules() {}

    public static LocalDate date(String value) {
        try {
            if (value == null || !value.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("date", "", 0);
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) { throw new BusinessException(ErrorCode.DATE_TIME_INVALID); }
    }
    public static LocalTime time(String value) {
        try {
            if (value == null || !value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) throw new DateTimeParseException("time", "", 0);
            return LocalTime.parse(value);
        } catch (DateTimeParseException e) { throw new BusinessException(ErrorCode.DATE_TIME_INVALID); }
    }
    public static void interval(String start, String end) {
        if (!time(start).isBefore(time(end))) throw new BusinessException(ErrorCode.TIME_RANGE_INVALID);
    }
    public static void validate(Lab lab, String date, String start, String end) {
        interval(start, end);
        if (!LocalDateTime.of(date(date), time(start)).isAfter(BusinessTime.now()))
            throw new BusinessException(ErrorCode.RESERVATION_TIME_PAST);
        if (lab == null) throw new BusinessException(ErrorCode.LAB_NOT_FOUND);
        if (!"open".equals(lab.getStatus())) throw new BusinessException(ErrorCode.LAB_CLOSED);
        String open = lab.getOpenTime() == null ? "08:00" : lab.getOpenTime();
        String close = lab.getCloseTime() == null ? "22:00" : lab.getCloseTime();
        interval(open, close);
        if (time(start).isBefore(time(open)) || time(end).isAfter(time(close)))
            throw new BusinessException(ErrorCode.OUTSIDE_OPEN_HOURS);
    }
    public static void limits(ReservationRule rule, Integer credit, long activeCount,
                              String date, String start, String end) {
        if (rule == null) return;
        if (credit == null || credit < rule.getMinCreditScore()) throw new BusinessException(ErrorCode.CREDIT_INSUFFICIENT);
        if (activeCount >= rule.getMaxActiveReservations()) throw new BusinessException(ErrorCode.MAX_RESERVATION_EXCEEDED);
        if (ChronoUnit.DAYS.between(BusinessTime.today(), date(date)) > rule.getMaxAdvanceDays())
            throw new BusinessException(ErrorCode.ADVANCE_DAYS_EXCEEDED);
        if (ChronoUnit.MINUTES.between(time(start), time(end)) > rule.getMaxDuration() * 60L)
            throw new BusinessException(ErrorCode.DURATION_EXCEEDED);
    }
}
