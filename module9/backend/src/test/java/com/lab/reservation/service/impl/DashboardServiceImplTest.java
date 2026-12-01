package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.vo.DashboardVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DashboardServiceImpl unit tests")
class DashboardServiceImplTest {

    @Mock
    private EquipmentMapper equipmentMapper;

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    @BeforeAll
    static void initMybatisPlusLambdaCache() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, Equipment.class);
        TableInfoHelper.initTableInfo(assistant, Reservation.class);
        TableInfoHelper.initTableInfo(assistant, User.class);
    }

    // ---- getStatistics ----

    @Test
    @DisplayName("getStatistics - returns all statistics with populated data")
    void getStatistics_success() {
        // Equipment counts

        // Equipment by status
        Equipment available1 = new Equipment();
        available1.setStatus("available");
        Equipment available2 = new Equipment();
        available2.setStatus("available");
        Equipment inUse = new Equipment();
        inUse.setStatus("in_use");

        available1.setCategory("optical");
        available2.setCategory("optical");
        inUse.setCategory("electronic");
        // Set categories for the category query
        Equipment cat1 = new Equipment();
        cat1.setCategory("optical");
        Equipment cat2 = new Equipment();
        cat2.setCategory("optical");
        Equipment cat3 = new Equipment();
        cat3.setCategory("electronic");
        when(equipmentMapper.selectList(any())).thenReturn(
                Arrays.asList(available1, available2, inUse)
        );

        // Reservation counts
                when(reservationMapper.selectCount(any())).thenReturn(3L, 5L);

        when(reservationMapper.selectCount(isNull())).thenReturn(50L);

        // Recent reservations for trend
        LocalDate today = com.lab.reservation.common.BusinessTime.today();
        Reservation r1 = new Reservation();
        r1.setDate(today);
        Reservation r2 = new Reservation();
        r2.setDate(today);
        Reservation r3 = new Reservation();
        r3.setDate(today.minusDays(1));
        when(reservationMapper.selectList(any())).thenReturn(Arrays.asList(r1, r2, r3));

        // User count
        when(userMapper.selectCount(isNull())).thenReturn(25L);

        DashboardVO result = dashboardService.getStatistics();

        assertNotNull(result);
        assertEquals(3, result.getTotalEquipment());
        assertEquals(2, result.getAvailableEquipment());
        org.mockito.Mockito.verify(equipmentMapper, org.mockito.Mockito.times(1)).selectList(any());
        assertEquals(50, result.getTotalReservations());
        assertEquals(25, result.getTotalUsers());
        assertNotNull(result.getReservationTrend());
        assertEquals(7, result.getReservationTrend().size());
        assertNotNull(result.getEquipmentByStatus());
        assertNotNull(result.getEquipmentByCategory());
    }

    @Test
    @DisplayName("getStatistics - returns zeros when database is empty")
    void getStatistics_emptyDatabase() {
        when(equipmentMapper.selectList(any())).thenReturn(Collections.emptyList());

        when(reservationMapper.selectCount(isNull())).thenReturn(0L);
        when(reservationMapper.selectCount(any())).thenReturn(0L, 0L, 0L);
        when(reservationMapper.selectList(any())).thenReturn(Collections.emptyList());

        when(userMapper.selectCount(isNull())).thenReturn(0L);

        DashboardVO result = dashboardService.getStatistics();

        assertNotNull(result);
        assertEquals(0, result.getTotalEquipment());
        assertEquals(0, result.getAvailableEquipment());
        assertEquals(0, result.getTotalReservations());
        assertEquals(0, result.getTodayReservations());
        assertEquals(0, result.getPendingReviews());
        assertEquals(0, result.getTotalUsers());
        assertNotNull(result.getReservationTrend());
        assertEquals(7, result.getReservationTrend().size());
        for (DashboardVO.TrendItem item : result.getReservationTrend()) {
            assertEquals(0, item.getCount());
        }
        assertTrue(result.getEquipmentByCategory().isEmpty());
        assertTrue(result.getEquipmentByStatus().isEmpty());
    }

    @Test
    @DisplayName("getStatistics - handles null selectCount results gracefully")
    void getStatistics_nullCounts() {
        when(equipmentMapper.selectList(any())).thenReturn(Collections.emptyList());

        when(reservationMapper.selectCount(isNull())).thenReturn(null);
        when(reservationMapper.selectCount(any())).thenReturn(null, null, null);
        when(reservationMapper.selectList(any())).thenReturn(Collections.emptyList());

        when(userMapper.selectCount(isNull())).thenReturn(null);

        DashboardVO result = dashboardService.getStatistics();

        assertNotNull(result);
        assertEquals(0, result.getTotalEquipment());
        assertEquals(0, result.getAvailableEquipment());
        assertEquals(0, result.getTotalReservations());
        assertEquals(0, result.getTodayReservations());
        assertEquals(0, result.getPendingReviews());
        assertEquals(0, result.getTotalUsers());
    }

    @Test
    @DisplayName("getStatistics - trend dates are formatted as MM-dd")
    void getStatistics_trendDateFormat() {
        when(equipmentMapper.selectList(any())).thenReturn(Collections.emptyList());

        when(reservationMapper.selectCount(any())).thenReturn(0L);
        when(reservationMapper.selectCount(isNull())).thenReturn(0L);
        when(reservationMapper.selectList(any())).thenReturn(Collections.emptyList());

        when(userMapper.selectCount(isNull())).thenReturn(0L);

        DashboardVO result = dashboardService.getStatistics();

        assertNotNull(result.getReservationTrend());
        assertEquals(7, result.getReservationTrend().size());

        LocalDate today = com.lab.reservation.common.BusinessTime.today();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd");
        String expectedFirst = today.minusDays(6).format(formatter);
        String expectedLast = today.format(formatter);
        assertEquals(expectedFirst, result.getReservationTrend().get(0).getDate());
        assertEquals(expectedLast, result.getReservationTrend().get(6).getDate());
    }

    @Test
    @DisplayName("getStatistics - equipment categories sorted by count descending")
    void getStatistics_categoriesSortedDescending() {

        Equipment e1 = new Equipment();
        e1.setCategory("optical");
        Equipment e2 = new Equipment();
        e2.setCategory("electronic");
        Equipment e3 = new Equipment();
        e3.setCategory("electronic");
        Equipment e4 = new Equipment();
        e4.setCategory("electronic");
        Equipment e5 = new Equipment();
        e5.setStatus("available");
        Equipment e6 = new Equipment();
        e6.setStatus("available");

        when(equipmentMapper.selectList(any())).thenReturn(
                Arrays.asList(e1, e2, e3, e4, e5, e6)
        );

        when(reservationMapper.selectCount(any())).thenReturn(0L);
        when(reservationMapper.selectCount(isNull())).thenReturn(0L);
        when(reservationMapper.selectList(any())).thenReturn(Collections.emptyList());

        when(userMapper.selectCount(isNull())).thenReturn(0L);

        DashboardVO result = dashboardService.getStatistics();

        List<DashboardVO.CategoryItem> categories = result.getEquipmentByCategory();
        assertNotNull(categories);
        assertEquals(2, categories.size());
        assertEquals("electronic", categories.get(0).getCategory());
        assertEquals(3, categories.get(0).getCount());
        assertEquals("optical", categories.get(1).getCategory());
        assertEquals(1, categories.get(1).getCount());
    }

    @Test
    @DisplayName("getStatistics - equipment with null category filtered out")
    void getStatistics_nullCategoryFiltered() {

        Equipment withCategory = new Equipment();
        withCategory.setCategory("optical");
        Equipment noCategory = new Equipment();
        noCategory.setCategory(null);
        Equipment statusItem = new Equipment();
        statusItem.setStatus("available");

        when(equipmentMapper.selectList(any())).thenReturn(
                Arrays.asList(withCategory, noCategory, statusItem)
        );

        when(reservationMapper.selectCount(any())).thenReturn(0L);
        when(reservationMapper.selectCount(isNull())).thenReturn(0L);
        when(reservationMapper.selectList(any())).thenReturn(Collections.emptyList());

        when(userMapper.selectCount(isNull())).thenReturn(0L);

        DashboardVO result = dashboardService.getStatistics();

        List<DashboardVO.CategoryItem> categories = result.getEquipmentByCategory();
        assertNotNull(categories);
        assertEquals(1, categories.size());
        assertEquals("optical", categories.get(0).getCategory());
    }
}
