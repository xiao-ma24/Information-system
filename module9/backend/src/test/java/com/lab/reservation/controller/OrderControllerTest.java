package com.lab.reservation.controller;

import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.OrderService;
import com.lab.reservation.vo.OrderEventVO;
import com.lab.reservation.vo.OrderVO;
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
import java.util.Collections;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("OrderController tests")
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderService orderService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setUsername("student1");
        user.setRole("student");
        user.setStatus("active");
        LoginUser loginUser = new LoginUser(user);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private OrderVO createSampleOrderVO() {
        OrderVO vo = new OrderVO();
        vo.setId(1L);
        vo.setReservationId(10L);
        vo.setUserId(1L);
        vo.setUserName("Zhang San");
        vo.setEquipmentId(5L);
        vo.setEquipmentName("Spectrometer");
        vo.setStatus("ACTIVE");
        vo.setCreatedAt("2026-03-01 09:00:00");

        OrderEventVO event1 = new OrderEventVO();
        event1.setAction("CREATE");
        event1.setOperator("Zhang San");
        event1.setComment("Reservation created");
        event1.setTimestamp("2026-03-01 09:00:00");

        OrderEventVO event2 = new OrderEventVO();
        event2.setAction("APPROVE");
        event2.setOperator("Admin");
        event2.setComment("Approved");
        event2.setTimestamp("2026-03-01 10:00:00");

        vo.setTimeline(Arrays.asList(event1, event2));
        return vo;
    }

    // ---- GET /orders/{id} ----

    @Test
    @DisplayName("GET /orders/{id} - 200 returns order with timeline")
    void getOrder_success() throws Exception {
        OrderVO vo = createSampleOrderVO();
        when(orderService.getOrder(1L)).thenReturn(vo);

        mockMvc.perform(get("/orders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.reservationId").value(10))
                .andExpect(jsonPath("$.data.userName").value("Zhang San"))
                .andExpect(jsonPath("$.data.equipmentName").value("Spectrometer"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.timeline").isArray())
                .andExpect(jsonPath("$.data.timeline.length()").value(2))
                .andExpect(jsonPath("$.data.timeline[0].action").value("CREATE"))
                .andExpect(jsonPath("$.data.timeline[1].action").value("APPROVE"));
    }

    @Test
    @DisplayName("GET /orders/{id} - order with empty timeline")
    void getOrder_emptyTimeline() throws Exception {
        OrderVO vo = new OrderVO();
        vo.setId(2L);
        vo.setReservationId(20L);
        vo.setStatus("PENDING");
        vo.setTimeline(Collections.emptyList());

        when(orderService.getOrder(2L)).thenReturn(vo);

        mockMvc.perform(get("/orders/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(2))
                .andExpect(jsonPath("$.data.timeline.length()").value(0));
    }

    // ---- GET /reservations/{reservationId}/order ----

    @Test
    @DisplayName("GET /reservations/{reservationId}/order - 200 returns order by reservation")
    void getOrderByReservation_success() throws Exception {
        OrderVO vo = createSampleOrderVO();
        when(orderService.getOrderByReservation(10L)).thenReturn(vo);

        mockMvc.perform(get("/reservations/10/order"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.reservationId").value(10))
                .andExpect(jsonPath("$.data.userName").value("Zhang San"))
                .andExpect(jsonPath("$.data.equipmentName").value("Spectrometer"))
                .andExpect(jsonPath("$.data.timeline").isArray())
                .andExpect(jsonPath("$.data.timeline.length()").value(2));
    }
}
