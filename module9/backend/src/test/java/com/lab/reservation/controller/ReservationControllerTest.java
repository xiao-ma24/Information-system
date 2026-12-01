package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.vo.ReservationVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReservationController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("ReservationController tests")
class ReservationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ReservationService reservationService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private LoginUser loginUser;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setUsername("student1");
        user.setRole("student");
        user.setStatus("active");
        loginUser = new LoginUser(user);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("GET /reservations - 200 with pagination")
    void getReservationList_success() throws Exception {
        ReservationVO vo = new ReservationVO();
        vo.setId(1L);
        vo.setStatus("pending");
        PageResult<ReservationVO> pageResult = new PageResult<>(Collections.singletonList(vo), 1, 1, 10, 1);

        when(reservationService.getReservationList(any(ReservationDTO.QueryRequest.class))).thenReturn(pageResult);

        mockMvc.perform(get("/reservations")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].status").value("pending"));
    }

    @Test
    @DisplayName("GET /reservations - with filters")
    void getReservationList_withFilters() throws Exception {
        PageResult<ReservationVO> pageResult = new PageResult<>(Collections.emptyList(), 0, 1, 10, 0);
        when(reservationService.getReservationList(any(ReservationDTO.QueryRequest.class))).thenReturn(pageResult);

        mockMvc.perform(get("/reservations")
                        .param("equipmentId", "1")
                        .param("userId", "1")
                        .param("status", "pending")
                        .param("dateFrom", "2026-03-01")
                        .param("dateTo", "2026-03-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("GET /reservations/{id} - 200")
    void getReservation_success() throws Exception {
        ReservationVO vo = new ReservationVO();
        vo.setId(1L);
        vo.setStatus("pending");
        vo.setPurpose("Experiment");
        when(reservationService.getReservation(1L)).thenReturn(vo);

        mockMvc.perform(get("/reservations/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.purpose").value("Experiment"));
    }

    @Test
    @DisplayName("POST /reservations - 200")
    void createReservation_success() throws Exception {
        ReservationDTO.CreateRequest request = new ReservationDTO.CreateRequest();
        request.setEquipmentId(1L);
        request.setDate("2026-03-01");
        request.setStartTime("09:00");
        request.setEndTime("10:00");
        request.setPurpose("Experiment");
        request.setParticipants(2);

        ReservationVO result = new ReservationVO();
        result.setId(1L);
        result.setStatus("pending");
        when(reservationService.createReservation(eq(1L), any(ReservationDTO.CreateRequest.class))).thenReturn(result);

        mockMvc.perform(post("/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("pending"));
    }

    @Test
    @DisplayName("PUT /reservations/{id} - 200")
    void updateReservation_success() throws Exception {
        ReservationDTO.CreateRequest request = new ReservationDTO.CreateRequest();
        request.setEquipmentId(1L);
        request.setDate("2026-03-02");
        request.setStartTime("10:00");
        request.setEndTime("11:00");
        request.setPurpose("Updated");
        request.setParticipants(3);

        ReservationVO result = new ReservationVO();
        result.setId(1L);
        result.setPurpose("Updated");
        when(reservationService.updateReservation(eq(1L), any(ReservationDTO.CreateRequest.class))).thenReturn(result);

        mockMvc.perform(put("/reservations/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.purpose").value("Updated"));
    }

    @Test
    @DisplayName("POST /reservations/{id}/cancel - 200")
    void cancelReservation_success() throws Exception {
        mockMvc.perform(post("/reservations/1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(reservationService).cancelReservation(1L, 1L);
    }
}
