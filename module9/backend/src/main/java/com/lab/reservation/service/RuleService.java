package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.RuleDTO;
import com.lab.reservation.entity.ReservationRule;
import com.lab.reservation.vo.RuleVO;

public interface RuleService {
    PageResult<RuleVO> getRuleList(int page, int size);
    RuleVO getRule(Long id);
    RuleVO createRule(RuleDTO.CreateRequest request);
    RuleVO updateRule(Long id, RuleDTO.CreateRequest request);
    void deleteRule(Long id);
    void toggleRule(Long id, boolean enabled);
    ReservationRule findMatchingRule(Long equipmentId, Long labId, String userRole);
}
