package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.RuleDTO;
import com.lab.reservation.entity.ReservationRule;
import com.lab.reservation.mapper.ReservationRuleMapper;
import com.lab.reservation.vo.RuleVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("RuleServiceImpl unit tests")
class RuleServiceImplTest {

    @Mock
    private ReservationRuleMapper ruleMapper;

    @InjectMocks
    private RuleServiceImpl ruleService;

    private ReservationRule testRule;

    @BeforeEach
    void setUp() {
        testRule = new ReservationRule();
        testRule.setId(1L);
        testRule.setName("Default Rule");
        testRule.setEquipmentId(null);
        testRule.setLabId(null);
        testRule.setTargetRole("all");
        testRule.setMaxDuration(120);
        testRule.setMaxAdvanceDays(14);
        testRule.setMinCancelHours(24);
        testRule.setMaxActiveReservations(3);
        testRule.setPriority(1);
        testRule.setMinCreditScore(60);
        testRule.setEnabled(true);
    }

    // ---- getRuleList ----

    @Test
    @DisplayName("getRuleList - returns paginated results")
    void getRuleList_success() {
        Page<ReservationRule> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(testRule));
        page.setTotal(1);
        page.setPages(1);

        when(ruleMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<RuleVO> result = ruleService.getRuleList(1, 10);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        assertEquals("Default Rule", result.getRecords().get(0).getName());
        assertTrue(result.getRecords().get(0).getEnabled());
    }

    // ---- getRule ----

    @Test
    @DisplayName("getRule - success")
    void getRule_success() {
        when(ruleMapper.selectById(1L)).thenReturn(testRule);

        RuleVO result = ruleService.getRule(1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("Default Rule", result.getName());
        assertEquals(120, result.getMaxDuration());
    }

    @Test
    @DisplayName("getRule - not found throws NOT_FOUND")
    void getRule_notFound() {
        when(ruleMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> ruleService.getRule(999L));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    // ---- createRule ----

    @Test
    @DisplayName("createRule - success with enabled=true by default")
    void createRule_success() {
        RuleDTO.CreateRequest request = new RuleDTO.CreateRequest();
        request.setName("New Rule");
        request.setTargetRole("student");
        request.setMaxDuration(60);
        request.setMaxAdvanceDays(7);
        request.setMinCancelHours(12);
        request.setMaxActiveReservations(2);
        request.setPriority(5);
        request.setMinCreditScore(80);

        when(ruleMapper.insert(any(ReservationRule.class))).thenReturn(1);

        RuleVO result = ruleService.createRule(request);

        assertNotNull(result);
        assertEquals("New Rule", result.getName());
        assertTrue(result.getEnabled());
        verify(ruleMapper).insert(argThat(rule -> rule.getEnabled()));
    }

    // ---- updateRule ----

    @Test
    @DisplayName("updateRule - success")
    void updateRule_success() {
        RuleDTO.CreateRequest request = new RuleDTO.CreateRequest();
        request.setName("Updated Rule");
        request.setTargetRole("teacher");
        request.setMaxDuration(180);
        request.setMaxAdvanceDays(30);
        request.setMinCancelHours(6);
        request.setMaxActiveReservations(5);
        request.setPriority(10);
        request.setMinCreditScore(50);

        when(ruleMapper.selectById(1L)).thenReturn(testRule);
        when(ruleMapper.updateById(any(ReservationRule.class))).thenReturn(1);

        RuleVO result = ruleService.updateRule(1L, request);

        assertNotNull(result);
        assertEquals("Updated Rule", result.getName());
        assertEquals(180, result.getMaxDuration());
        verify(ruleMapper).updateById(any(ReservationRule.class));
    }

    @Test
    @DisplayName("updateRule - not found throws NOT_FOUND")
    void updateRule_notFound() {
        when(ruleMapper.selectById(999L)).thenReturn(null);

        RuleDTO.CreateRequest request = new RuleDTO.CreateRequest();
        request.setName("X");

        BusinessException ex = assertThrows(BusinessException.class, () -> ruleService.updateRule(999L, request));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    // ---- deleteRule ----

    @Test
    @DisplayName("deleteRule - success")
    void deleteRule_success() {
        when(ruleMapper.deleteById(1L)).thenReturn(1);

        assertDoesNotThrow(() -> ruleService.deleteRule(1L));
        verify(ruleMapper).deleteById(1L);
    }

    // ---- toggleRule ----

    @Test
    @DisplayName("toggleRule - disable rule")
    void toggleRule_disable() {
        when(ruleMapper.selectById(1L)).thenReturn(testRule);
        when(ruleMapper.updateById(any(ReservationRule.class))).thenReturn(1);

        assertDoesNotThrow(() -> ruleService.toggleRule(1L, false));
        verify(ruleMapper).updateById(argThat(rule -> !rule.getEnabled()));
    }

    @Test
    @DisplayName("toggleRule - enable rule")
    void toggleRule_enable() {
        testRule.setEnabled(false);
        when(ruleMapper.selectById(1L)).thenReturn(testRule);
        when(ruleMapper.updateById(any(ReservationRule.class))).thenReturn(1);

        assertDoesNotThrow(() -> ruleService.toggleRule(1L, true));
        verify(ruleMapper).updateById(argThat(rule -> rule.getEnabled()));
    }

    @Test
    @DisplayName("toggleRule - not found throws NOT_FOUND")
    void toggleRule_notFound() {
        when(ruleMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> ruleService.toggleRule(999L, true));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
    }

    // ---- findMatchingRule ----

    @Test
    @DisplayName("findMatchingRule - returns matching rule")
    void findMatchingRule_found() {
        when(ruleMapper.selectOne(any())).thenReturn(testRule);

        ReservationRule result = ruleService.findMatchingRule(1L, 1L, "student");

        assertNotNull(result);
        assertEquals("Default Rule", result.getName());
    }

    @Test
    @DisplayName("findMatchingRule - no match returns null")
    void findMatchingRule_notFound() {
        when(ruleMapper.selectOne(any())).thenReturn(null);

        ReservationRule result = ruleService.findMatchingRule(999L, 999L, "guest");

        assertNull(result);
    }
}
