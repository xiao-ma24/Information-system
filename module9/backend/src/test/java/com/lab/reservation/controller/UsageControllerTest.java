package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.UsageDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.SseService;
import com.lab.reservation.service.UsageService;
import com.lab.reservation.vo.RealtimeStatusVO;
import com.lab.reservation.vo.UsageVO;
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
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UsageController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("UsageController tests")
class UsageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UsageService usageService;

    @MockBean
    private SseService sseService;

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

    // ---- GET /usage ----

    @Test
    @DisplayName("GET /usage - 200 with pagination")
    void getUsageRecords_success() throws Exception {
        UsageVO vo = new UsageVO();
        vo.setId(1L);
        vo.setEquipmentName("Spectrometer");
        vo.setUserName("Zhang San");
        vo.setCheckInTime("2026-03-01 09:00:00");
        vo.setCondition("Normal");
        PageResult<UsageVO> pageResult = new PageResult<>(
                Collections.singletonList(vo), 1, 1, 10, 1);

        when(usageService.getUsageRecords(1, 10, null)).thenReturn(pageResult);

        mockMvc.perform(get("/usage")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].equipmentName").value("Spectrometer"))
                .andExpect(jsonPath("$.data.records[0].userName").value("Zhang San"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("GET /usage - with equipmentId filter")
    void getUsageRecords_withFilter() throws Exception {
        PageResult<UsageVO> pageResult = new PageResult<>(
                Collections.emptyList(), 0, 1, 10, 0);

        when(usageService.getUsageRecords(1, 10, 5L)).thenReturn(pageResult);

        mockMvc.perform(get("/usage")
                        .param("equipmentId", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(0));
    }

    // ---- POST /usage/action ----

    @Test
    @DisplayName("POST /usage/action - check in")
    void submitAction_checkIn() throws Exception {
        UsageDTO.ActionRequest request = new UsageDTO.ActionRequest();
        request.setReservationId(1L);
        request.setAction("check_in");

        mockMvc.perform(post("/usage/action")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"));

        verify(usageService).submitAction(eq(1L), any(UsageDTO.ActionRequest.class));
    }

    @Test
    @DisplayName("POST /usage/action - check out with condition")
    void submitAction_checkOut() throws Exception {
        UsageDTO.ActionRequest request = new UsageDTO.ActionRequest();
        request.setReservationId(1L);
        request.setAction("check_out");
        request.setCondition("Normal");
        request.setRemark("All good");

        mockMvc.perform(post("/usage/action")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"));

        verify(usageService).submitAction(eq(1L), any(UsageDTO.ActionRequest.class));
    }

    // ---- GET /usage/realtime ----

    @Test
    @DisplayName("GET /usage/realtime - returns realtime status list")
    void getRealtimeStatus_success() throws Exception {
        RealtimeStatusVO s1 = new RealtimeStatusVO();
        s1.setEquipmentId(1L);
        s1.setEquipmentName("Spectrometer");
        s1.setStatus("IN_USE");
        s1.setCurrentUser("Zhang San");
        s1.setEstimatedEndTime("11:00");

        RealtimeStatusVO s2 = new RealtimeStatusVO();
        s2.setEquipmentId(2L);
        s2.setEquipmentName("Microscope");
        s2.setStatus("IDLE");

        when(usageService.getRealtimeStatus(null))
                .thenReturn(Arrays.asList(s1, s2));

        mockMvc.perform(get("/usage/realtime"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].equipmentName").value("Spectrometer"))
                .andExpect(jsonPath("$.data[0].status").value("IN_USE"))
                .andExpect(jsonPath("$.data[0].currentUser").value("Zhang San"))
                .andExpect(jsonPath("$.data[1].status").value("IDLE"));
    }

    @Test
    @DisplayName("GET /usage/realtime - with labId filter")
    void getRealtimeStatus_withLabId() throws Exception {
        when(usageService.getRealtimeStatus(1L))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/usage/realtime")
                        .param("labId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    // ---- GET /usage/realtime/stream ----

    @Test
    @DisplayName("GET /usage/realtime/stream - returns SSE emitter")
    void stream_success() throws Exception {
        SseEmitter emitter = new SseEmitter();
        when(sseService.subscribe()).thenReturn(emitter);

        mockMvc.perform(get("/usage/realtime/stream")
                        .accept(MediaType.TEXT_EVENT_STREAM_VALUE))
                .andExpect(status().isOk());

        verify(sseService).subscribe();
    }
}
