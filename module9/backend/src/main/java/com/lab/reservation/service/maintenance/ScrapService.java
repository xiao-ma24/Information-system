package com.lab.reservation.service.maintenance;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.*;
import com.lab.reservation.dto.maintenance.ScrapDTO;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.EquipmentStateRecord;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.maintenance.EquipmentScrap;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.maintenance.EquipmentScrapMapper;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.EquipmentStateService;
import com.lab.reservation.vo.maintenance.EquipmentScrapVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 设备报废移交：状态变更走共享 EquipmentStateService，本模块只追加移交记录。
 */
@Service
@RequiredArgsConstructor
public class ScrapService {

    private final EquipmentScrapMapper scraps;
    private final EquipmentMapper equipmentMapper;
    private final LabMapper labMapper;
    private final UserMapper userMapper;
    private final EquipmentStateService states;

    @Transactional
    public EquipmentScrapVO scrap(Long equipmentId, ScrapDTO.Create dto) {
        Equipment equipment = equipmentMapper.selectById(equipmentId);
        if (equipment == null) throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        requireManager(equipment);
        Long operator = SecurityUtil.getCurrentUserId();
        EquipmentScrap existing = scraps.selectOne(new LambdaQueryWrapper<EquipmentScrap>()
                .eq(EquipmentScrap::getEquipmentId, equipmentId));
        if (existing != null) throw MaintenanceErrors.scrapDuplicate();
        EquipmentStateRecord record = states.transition(equipmentId, "scrapped", dto.getReason().trim());
        EquipmentScrap scrap = new EquipmentScrap();
        scrap.setEquipmentId(equipmentId);
        scrap.setStateRecordId(record.getId());
        scrap.setHandoverNo(dto.getHandoverNo().trim());
        scrap.setReason(dto.getReason().trim());
        scrap.setOperatorId(operator);
        try {
            scraps.insert(scrap);
        } catch (DuplicateKeyException duplicate) {
            throw MaintenanceErrors.scrapDuplicate();
        }
        return toVOs(List.of(scrap)).get(0);
    }

    public EquipmentScrapVO detail(Long equipmentId) {
        Equipment equipment = requireEquipment(equipmentId);
        requireManager(equipment);
        EquipmentScrap scrap = scraps.selectOne(new LambdaQueryWrapper<EquipmentScrap>()
                .eq(EquipmentScrap::getEquipmentId, equipmentId));
        return scrap == null ? null : toVOs(List.of(scrap)).get(0);
    }

    public PageResult<EquipmentScrapVO> list(int page, int size) {
        LambdaQueryWrapper<EquipmentScrap> query = new LambdaQueryWrapper<>();
        if (!"admin".equals(SecurityUtil.getCurrentRole())) {
            Long operator = SecurityUtil.getCurrentUserId();
            List<Long> labIds = labMapper.selectList(new LambdaQueryWrapper<Lab>()
                            .eq(Lab::getManagerId, operator)).stream()
                    .map(Lab::getId).collect(Collectors.toList());
            List<Long> equipmentIds = labIds.isEmpty() ? List.of()
                    : equipmentMapper.selectList(new LambdaQueryWrapper<Equipment>()
                            .in(Equipment::getLabId, labIds)).stream()
                    .map(Equipment::getId).collect(Collectors.toList());
            if (equipmentIds.isEmpty()) return new PageResult<>(List.of(), 0, page, size, 0);
            query.in(EquipmentScrap::getEquipmentId, equipmentIds);
        }
        query.orderByDesc(EquipmentScrap::getCreatedAt);
        Page<EquipmentScrap> result = scraps.selectPage(new Page<>(page, size), query);
        return new PageResult<>(toVOs(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize(), result.getPages());
    }

    private Equipment requireEquipment(Long equipmentId) {
        Equipment equipment = equipmentMapper.selectById(equipmentId);
        if (equipment == null) throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        return equipment;
    }

    private void requireManager(Equipment equipment) {
        if ("admin".equals(SecurityUtil.getCurrentRole())) return;
        if (!"teacher".equals(SecurityUtil.getCurrentRole())) throw new BusinessException(ErrorCode.FORBIDDEN);
        Lab lab = labMapper.selectById(equipment.getLabId());
        if (lab == null || !Objects.equals(lab.getManagerId(), SecurityUtil.getCurrentUserId()))
            throw new BusinessException(ErrorCode.FORBIDDEN);
    }

    private List<EquipmentScrapVO> toVOs(List<EquipmentScrap> rows) {
        if (rows.isEmpty()) return List.of();
        List<Long> equipmentIds = rows.stream().map(EquipmentScrap::getEquipmentId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        java.util.Map<Long, String> equipmentNames = equipmentMapper.selectBatchIds(equipmentIds).stream()
                .collect(Collectors.toMap(Equipment::getId, Equipment::getName));
        List<Long> operatorIds = rows.stream().map(EquipmentScrap::getOperatorId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        java.util.Map<Long, String> operatorNames = operatorIds.isEmpty() ? java.util.Map.of()
                : userMapper.selectBatchIds(operatorIds).stream()
                .collect(Collectors.toMap(User::getId, User::getRealName));
        return rows.stream().map(row -> {
            EquipmentScrapVO vo = new EquipmentScrapVO();
            vo.setId(row.getId());
            vo.setEquipmentId(row.getEquipmentId());
            vo.setEquipmentName(equipmentNames.get(row.getEquipmentId()));
            vo.setStateRecordId(row.getStateRecordId());
            vo.setHandoverNo(row.getHandoverNo());
            vo.setReason(row.getReason());
            vo.setOperatorId(row.getOperatorId());
            vo.setOperatorName(operatorNames.get(row.getOperatorId()));
            vo.setCreatedAt(row.getCreatedAt());
            return vo;
        }).collect(Collectors.toList());
    }
}
