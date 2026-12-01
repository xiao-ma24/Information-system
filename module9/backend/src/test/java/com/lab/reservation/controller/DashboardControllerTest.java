package com.lab.reservation.controller;

import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.DashboardService;
import com.lab.reservation.vo.DashboardVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DashboardController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("DashboardController integration tests")
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DashboardService dashboardService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setUsername("admin");
        user.setRole("admin");
        user.setStatus("active");
        LoginUser loginUser = new LoginUser(user);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private DashboardVO createSampleDashboardVO() {
        DashboardVO vo = new DashboardVO();
        vo.setTotalEquipment(50);
        vo.setAvailableEquipment(35);
        vo.setTodayReservations(12);
        vo.setTotalReservations(320);
        vo.setPendingReviews(5);
        vo.setTotalUsers(100);

        DashboardVO.TrendItem trend1 = new DashboardVO.TrendItem();
        trend1.setDate("02-18");
        trend1.setCount(3);
        DashboardVO.TrendItem trend2 = new DashboardVO.TrendItem();
        trend2.setDate("02-19");
        trend2.setCount(5);
        vo.setReservationTrend(Arrays.asList(trend1, trend2));

        DashboardVO.CategoryItem cat1 = new DashboardVO.CategoryItem();
        cat1.setCategory("optical");
        cat1.setCount(15);
        DashboardVO.CategoryItem cat2 = new DashboardVO.CategoryItem();
        cat2.setCategory("electronic");
        cat2.setCount(10);
        vo.setEquipmentByCategory(Arrays.asList(cat1, cat2));

        Map<String, Long> statusMap = new HashMap<>();
        statusMap.put("available", 35L);
        statusMap.put("in_use", 10L);
        statusMap.put("maintenance", 5L);
        vo.setEquipmentByStatus(statusMap);

        return vo;
    }

    // ---- GET /dashboard/statistics ----

    @Test
    @DisplayName("GET /dashboard/statistics - returns dashboard statistics")
    void getStatistics_success() throws Exception {
        DashboardVO vo = createSampleDashboardVO();
        when(dashboardService.getStatistics()).thenReturn(vo);

        mockMvc.perform(get("/dashboard/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.totalEquipment").value(50))
                .andExpect(jsonPath("$.data.availableEquipment").value(35))
                .andExpect(jsonPath("$.data.todayReservations").value(12))
                .andExpect(jsonPath("$.data.totalReservations").value(320))
                .andExpect(jsonPath("$.data.pendingReviews").value(5))
                .andExpect(jsonPath("$.data.totalUsers").value(100));
    }

    @Test
    @DisplayName("GET /dashboard/statistics - returns reservation trend data")
    void getStatistics_trendData() throws Exception {
        DashboardVO vo = createSampleDashboardVO();
        when(dashboardService.getStatistics()).thenReturn(vo);

        mockMvc.perform(get("/dashboard/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reservationTrend").isArray())
                .andExpect(jsonPath("$.data.reservationTrend[0].date").value("02-18"))
                .andExpect(jsonPath("$.data.reservationTrend[0].count").value(3))
                .andExpect(jsonPath("$.data.reservationTrend[1].date").value("02-19"))
                .andExpect(jsonPath("$.data.reservationTrend[1].count").value(5));
    }

    @Test
    @DisplayName("GET /dashboard/statistics - returns equipment category data")
    void getStatistics_categoryData() throws Exception {
        DashboardVO vo = createSampleDashboardVO();
        when(dashboardService.getStatistics()).thenReturn(vo);

        mockMvc.perform(get("/dashboard/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.equipmentByCategory").isArray())
                .andExpect(jsonPath("$.data.equipmentByCategory[0].category").value("optical"))
                .andExpect(jsonPath("$.data.equipmentByCategory[0].count").value(15))
                .andExpect(jsonPath("$.data.equipmentByCategory[1].category").value("electronic"))
                .andExpect(jsonPath("$.data.equipmentByCategory[1].count").value(10));
    }

    @Test
    @DisplayName("GET /dashboard/statistics - returns equipment status data")
    void getStatistics_statusData() throws Exception {
        DashboardVO vo = createSampleDashboardVO();
        when(dashboardService.getStatistics()).thenReturn(vo);

        mockMvc.perform(get("/dashboard/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.equipmentByStatus.available").value(35))
                .andExpect(jsonPath("$.data.equipmentByStatus.in_use").value(10))
                .andExpect(jsonPath("$.data.equipmentByStatus.maintenance").value(5));
    }
}
