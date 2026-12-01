package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.RuleDTO;
import com.lab.reservation.entity.ReservationRule;
import com.lab.reservation.mapper.ReservationRuleMapper;
import com.lab.reservation.service.RuleService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.RuleVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RuleServiceImpl implements RuleService {

    private final ReservationRuleMapper ruleMapper;

    @Override
    public PageResult<RuleVO> getRuleList(int page, int size) {
        Page<ReservationRule> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<ReservationRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(ReservationRule::getPriority);

        Page<ReservationRule> result = ruleMapper.selectPage(pageParam, wrapper);
        List<RuleVO> records = result.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    @Override
    public RuleVO getRule(Long id) {
        ReservationRule rule = ruleMapper.selectById(id);
        if (rule == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return toVO(rule);
    }

    @Override
    public RuleVO createRule(RuleDTO.CreateRequest request) {
        ReservationRule rule = new ReservationRule();
        mapRequestToEntity(request, rule);
        rule.setEnabled(true);
        ruleMapper.insert(rule);
        return toVO(rule);
    }

    @Override
    public RuleVO updateRule(Long id, RuleDTO.CreateRequest request) {
        ReservationRule rule = ruleMapper.selectById(id);
        if (rule == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        mapRequestToEntity(request, rule);
        ruleMapper.updateById(rule);
        return toVO(rule);
    }

    @Override
    public void deleteRule(Long id) {
        ruleMapper.deleteById(id);
    }

    @Override
    public void toggleRule(Long id, boolean enabled) {
        ReservationRule rule = ruleMapper.selectById(id);
        if (rule == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        rule.setEnabled(enabled);
        ruleMapper.updateById(rule);
    }

    @Override
    public ReservationRule findMatchingRule(Long equipmentId, Long labId, String userRole) {
        LambdaQueryWrapper<ReservationRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ReservationRule::getEnabled, true);
        if(equipmentId==null) wrapper.isNull(ReservationRule::getEquipmentId);
        else wrapper.and(w -> w.eq(ReservationRule::getEquipmentId,equipmentId).or().isNull(ReservationRule::getEquipmentId));
        wrapper.and(w -> w.eq(ReservationRule::getLabId, labId)
                .or().isNull(ReservationRule::getLabId));
        wrapper.and(w -> w.eq(ReservationRule::getTargetRole, "all")
                .or().eq(ReservationRule::getTargetRole, userRole));
        wrapper.orderByDesc(ReservationRule::getPriority);
        wrapper.last("LIMIT 1");

        return ruleMapper.selectOne(wrapper);
    }

    private void mapRequestToEntity(RuleDTO.CreateRequest request, ReservationRule rule) {
        rule.setName(request.getName());
        rule.setEquipmentId(request.getEquipmentId());
        rule.setLabId(request.getLabId());
        rule.setTargetRole(request.getTargetRole());
        rule.setMaxDuration(request.getMaxDuration());
        rule.setMaxAdvanceDays(request.getMaxAdvanceDays());
        rule.setMinCancelHours(request.getMinCancelHours());
        rule.setMaxActiveReservations(request.getMaxActiveReservations());
        rule.setPriority(request.getPriority());
        rule.setMinCreditScore(request.getMinCreditScore());
    }

    private RuleVO toVO(ReservationRule rule) {
        RuleVO vo = new RuleVO();
        vo.setId(rule.getId());
        vo.setName(rule.getName());
        vo.setEquipmentId(rule.getEquipmentId());
        vo.setLabId(rule.getLabId());
        vo.setTargetRole(rule.getTargetRole());
        vo.setMaxDuration(rule.getMaxDuration());
        vo.setMaxAdvanceDays(rule.getMaxAdvanceDays());
        vo.setMinCancelHours(rule.getMinCancelHours());
        vo.setMaxActiveReservations(rule.getMaxActiveReservations());
        vo.setPriority(rule.getPriority());
        vo.setMinCreditScore(rule.getMinCreditScore());
        vo.setEnabled(rule.getEnabled());
        vo.setCreatedAt(ConvertUtil.formatDateTime(rule.getCreatedAt()));
        return vo;
    }
}
