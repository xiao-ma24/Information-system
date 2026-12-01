package com.lab.reservation.scheduler;

import com.lab.reservation.common.BusinessTime;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.service.SseService;
import com.lab.reservation.service.UsageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationScheduler {

    private final ReservationMapper reservationMapper;
    private final ReservationSchedulerHelper schedulerHelper;
    private final SseService sseService;
    private final UsageService usageService;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * Auto check-in: approved -> in-use when current time >= reservation date + start time.
     * Runs every 60 seconds.
     */
    @Scheduled(fixedRate = 60000)
    public void autoCheckIn() {
        LocalDateTime now = BusinessTime.now();
        LocalDate today = now.toLocalDate();
        String currentTime = now.toLocalTime().format(TIME_FORMATTER);

        LambdaQueryWrapper<Reservation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Reservation::getStatus, "approved");
        wrapper.ne(Reservation::getSourceType, "external");
        wrapper.le(Reservation::getDate, today);
        List<Reservation> reservations = reservationMapper.selectList(wrapper);

        boolean changed = false;
        for (Reservation reservation : reservations) {
            if (!shouldAutoCheckIn(reservation, today, currentTime)) {
                continue;
            }
            try {
                if (schedulerHelper.processCheckIn(reservation, now)) {
                    changed = true;
                }
            } catch (Exception e) {
                log.error("Auto check-in failed: reservation={}", reservation.getId(), e);
            }
        }

        if (changed) {
            sseService.broadcast(usageService.getRealtimeStatus(null));
        }
    }

    /**
     * Auto check-out: in-use -> completed when current time >= reservation date + end time.
     * Runs every 60 seconds.
     */
    @Scheduled(fixedRate = 60000)
    public void autoCheckOut() {
        LocalDateTime now = BusinessTime.now();
        LocalDate today = now.toLocalDate();
        String currentTime = now.toLocalTime().format(TIME_FORMATTER);

        LambdaQueryWrapper<Reservation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Reservation::getStatus, "in-use");
        wrapper.ne(Reservation::getSourceType, "external");
        wrapper.le(Reservation::getDate, today);
        List<Reservation> reservations = reservationMapper.selectList(wrapper);

        boolean changed = false;
        for (Reservation reservation : reservations) {
            if (!shouldAutoCheckOut(reservation, today, currentTime)) {
                continue;
            }
            try {
                if (schedulerHelper.processCheckOut(reservation, now)) {
                    changed = true;
                }
            } catch (Exception e) {
                log.error("Auto check-out failed: reservation={}", reservation.getId(), e);
            }
        }

        if (changed) {
            sseService.broadcast(usageService.getRealtimeStatus(null));
        }
    }

    private boolean shouldAutoCheckIn(Reservation reservation, LocalDate today, String currentTime) {
        if (reservation.getDate().isBefore(today)) {
            return true;
        }
        return reservation.getDate().isEqual(today) && reservation.getStartTime().compareTo(currentTime) <= 0;
    }

    private boolean shouldAutoCheckOut(Reservation reservation, LocalDate today, String currentTime) {
        if (reservation.getDate().isBefore(today)) {
            return true;
        }
        return reservation.getDate().isEqual(today) && reservation.getEndTime().compareTo(currentTime) <= 0;
    }
}
