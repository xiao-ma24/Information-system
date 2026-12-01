package com.lab.reservation.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.RuleDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.security.JwtAuthenticationFilter;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.RuleService;
import com.lab.reservation.vo.RuleVO;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RuleController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("RuleController integration tests")
class RuleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RuleService ruleService;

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

    private RuleVO createSampleRuleVO() {
        RuleVO vo = new RuleVO();
        vo.setId(1L);
        vo.setName("Student General Rule");
        vo.setTargetRole("STUDENT");
        vo.setMaxDuration(120);
        vo.setMaxAdvanceDays(7);
        vo.setMinCancelHours(2);
        vo.setMaxActiveReservations(3);
        vo.setPriority(10);
        vo.setMinCreditScore(60);
        vo.setEnabled(true);
        return vo;
    }

    private RuleDTO.CreateRequest createSampleRequest() {
        RuleDTO.CreateRequest request = new RuleDTO.CreateRequest();
        request.setName("Student General Rule");
        request.setTargetRole("STUDENT");
        request.setMaxDuration(120);
        request.setMaxAdvanceDays(7);
        request.setMinCancelHours(2);
        request.setMaxActiveReservations(3);
        request.setPriority(10);
        request.setMinCreditScore(60);
        return request;
    }

    // ---- GET /rules ----

    @Test
    @DisplayName("GET /rules - returns paginated rule list")
    void getRuleList_success() throws Exception {
        RuleVO vo = createSampleRuleVO();
        PageResult<RuleVO> pageResult = new PageResult<>(
                Collections.singletonList(vo), 1L, 1L, 10L, 1L);

        when(ruleService.getRuleList(1, 10)).thenReturn(pageResult);

        mockMvc.perform(get("/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].name").value("Student General Rule"))
                .andExpect(jsonPath("$.data.records[0].maxDuration").value(120))
                .andExpect(jsonPath("$.data.records[0].enabled").value(true))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    // ---- GET /rules/{id} ----

    @Test
    @DisplayName("GET /rules/{id} - returns rule detail")
    void getRule_success() throws Exception {
        RuleVO vo = createSampleRuleVO();
        when(ruleService.getRule(1L)).thenReturn(vo);

        mockMvc.perform(get("/rules/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.name").value("Student General Rule"))
                .andExpect(jsonPath("$.data.targetRole").value("STUDENT"))
                .andExpect(jsonPath("$.data.minCreditScore").value(60));
    }

    // ---- POST /rules ----

    @Test
    @DisplayName("POST /rules - creates new rule")
    void createRule_success() throws Exception {
        RuleDTO.CreateRequest request = createSampleRequest();
        RuleVO vo = createSampleRuleVO();

        when(ruleService.createRule(any(RuleDTO.CreateRequest.class))).thenReturn(vo);

        mockMvc.perform(post("/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("Student General Rule"));
    }

    // ---- PUT /rules/{id} ----

    @Test
    @DisplayName("PUT /rules/{id} - updates rule")
    void updateRule_success() throws Exception {
        RuleDTO.CreateRequest request = createSampleRequest();
        request.setMaxDuration(180);

        RuleVO updatedVO = createSampleRuleVO();
        updatedVO.setMaxDuration(180);

        when(ruleService.updateRule(eq(1L), any(RuleDTO.CreateRequest.class))).thenReturn(updatedVO);

        mockMvc.perform(put("/rules/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.maxDuration").value(180));
    }

    // ---- DELETE /rules/{id} ----

    @Test
    @DisplayName("DELETE /rules/{id} - deletes rule")
    void deleteRule_success() throws Exception {
        mockMvc.perform(delete("/rules/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"));

        verify(ruleService).deleteRule(1L);
    }

    // ---- PATCH /rules/{id}/toggle ----

    @Test
    @DisplayName("PATCH /rules/{id}/toggle - toggles rule enabled status")
    void toggleRule_success() throws Exception {
        RuleDTO.ToggleRequest request = new RuleDTO.ToggleRequest();
        request.setEnabled(false);

        mockMvc.perform(patch("/rules/1/toggle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("success"));

        verify(ruleService).toggleRule(1L, false);
    }
}
