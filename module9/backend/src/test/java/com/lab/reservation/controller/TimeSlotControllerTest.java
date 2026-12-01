package com.lab.reservation.controller;

import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.vo.TimeSlotVO;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TimeSlotController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("TimeSlotController tests")
class TimeSlotControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReservationService reservationService;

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

    @Test
    @DisplayName("GET /equipment/{id}/slots?date= - 200 returns time slots")
    void getTimeSlots_success() throws Exception {
        TimeSlotVO slot1 = new TimeSlotVO();
        slot1.setStartTime("08:00");
        slot1.setEndTime("09:00");
        slot1.setAvailable(true);

        TimeSlotVO slot2 = new TimeSlotVO();
        slot2.setStartTime("09:00");
        slot2.setEndTime("10:00");
        slot2.setAvailable(false);
        slot2.setReservationId(5L);

        when(reservationService.getTimeSlots(1L, "2026-03-01"))
                .thenReturn(Arrays.asList(slot1, slot2));

        mockMvc.perform(get("/equipment/1/slots")
                        .param("date", "2026-03-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].startTime").value("08:00"))
                .andExpect(jsonPath("$.data[0].available").value(true))
                .andExpect(jsonPath("$.data[1].available").value(false))
                .andExpect(jsonPath("$.data[1].reservationId").value(5));
    }

    @Test
    @DisplayName("GET /equipment/{id}/slots - empty list")
    void getTimeSlots_empty() throws Exception {
        when(reservationService.getTimeSlots(999L, "2026-03-01"))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/equipment/999/slots")
                        .param("date", "2026-03-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
