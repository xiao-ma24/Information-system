package com.lab.reservation.service.impl;

import com.lab.reservation.common.BusinessTime;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.service.DashboardService;
import com.lab.reservation.vo.DashboardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final EquipmentMapper equipmentMapper;
    private final ReservationMapper reservationMapper;
    private final UserMapper userMapper;

    @Override
    @Cacheable(cacheNames = "dashboardStatistics", key = "'global'")
    public DashboardVO getStatistics() {
        DashboardVO vo = new DashboardVO();

        // Single equipment query: derive total/available/status/category in-memory
        List<Equipment> equipmentSnapshot = equipmentMapper.selectList(
                new LambdaQueryWrapper<Equipment>()
                        .select(Equipment::getStatus, Equipment::getCategory));
        if (equipmentSnapshot == null) equipmentSnapshot = Collections.emptyList();

        Map<String, Long> statusMap = equipmentSnapshot.stream()
                .collect(Collectors.groupingBy(
                        e -> e.getStatus() != null ? e.getStatus() : "unknown",
                        Collectors.counting()));
        vo.setEquipmentByStatus(statusMap);
        vo.setTotalEquipment(statusMap.values().stream().mapToLong(Long::longValue).sum());
        vo.setAvailableEquipment(statusMap.getOrDefault("available", 0L));

        Map<String, Long> categoryMap = equipmentSnapshot.stream()
                .filter(e -> e.getCategory() != null)
                .collect(Collectors.groupingBy(Equipment::getCategory, Collectors.counting()));
        List<DashboardVO.CategoryItem> categoryItems = categoryMap.entrySet().stream()
                .map(entry -> {
                    DashboardVO.CategoryItem item = new DashboardVO.CategoryItem();
                    item.setCategory(entry.getKey());
                    item.setCount(entry.getValue());
                    return item;
                })
                .sorted((a, b) -> Long.compare(b.getCount(), a.getCount()))
                .collect(Collectors.toList());
        vo.setEquipmentByCategory(categoryItems);

        // Reservation counts
        Long totalReservations = reservationMapper.selectCount(null);
        vo.setTotalReservations(totalReservations != null ? totalReservations : 0);

        LocalDate today = BusinessTime.today();
        Long todayReservations = reservationMapper.selectCount(
                new LambdaQueryWrapper<Reservation>().eq(Reservation::getDate, today));
        vo.setTodayReservations(todayReservations != null ? todayReservations : 0);

        // Pending reviews
        Long pendingReviews = reservationMapper.selectCount(
                new LambdaQueryWrapper<Reservation>().eq(Reservation::getStatus, "pending"));
        vo.setPendingReviews(pendingReviews != null ? pendingReviews : 0);

        // User count
        Long totalUsers = userMapper.selectCount(null);
        vo.setTotalUsers(totalUsers != null ? totalUsers : 0);

        // 7-day reservation trend
        LocalDate startDate = today.minusDays(6);
        List<Reservation> recentReservations = reservationMapper.selectList(
                new LambdaQueryWrapper<Reservation>()
                        .select(Reservation::getDate)
                        .ge(Reservation::getDate, startDate)
                        .le(Reservation::getDate, today));

        Map<LocalDate, Long> dateCountMap = recentReservations.stream()
                .collect(Collectors.groupingBy(Reservation::getDate, Collectors.counting()));

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd");
        List<DashboardVO.TrendItem> trendItems = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate date = startDate.plusDays(i);
            DashboardVO.TrendItem item = new DashboardVO.TrendItem();
            item.setDate(date.format(formatter));
            item.setCount(dateCountMap.getOrDefault(date, 0L));
            trendItems.add(item);
        }
        vo.setReservationTrend(trendItems);

        return vo;
    }
}
