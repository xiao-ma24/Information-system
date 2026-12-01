package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.ReservationRules;
import com.lab.reservation.dto.LabDTO;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.entity.LabSoftwareRel;
import com.lab.reservation.entity.Software;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.LabSoftwareRelMapper;
import com.lab.reservation.mapper.SoftwareMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.service.LabService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.LabVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LabServiceImpl implements LabService {

    private final LabMapper labMapper;
    private final UserMapper userMapper;
    private final EquipmentMapper equipmentMapper;
    private final com.lab.reservation.mapper.ReservationMapper reservations;
    private final com.lab.reservation.mapper.LabClosureMapper closures;
    private final com.lab.reservation.mapper.RescheduleRequestMapper reschedules;
    private final com.lab.reservation.service.VenueService venues;

    @Autowired(required = false)
    private LabSoftwareRelMapper labSoftwareRelMapper;

    @Autowired(required = false)
    private SoftwareMapper softwareMapper;

    @Autowired(required = false)
    private SoftwareServiceImpl softwareService;

    @Override
    public PageResult<LabVO> getLabList(int page, int size) {
        Page<Lab> pageParam = new Page<>(page, size);
        Page<Lab> result = labMapper.selectPage(pageParam,
                new LambdaQueryWrapper<Lab>().orderByDesc(Lab::getCreatedAt));

        List<LabVO> records = result.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    @Override
    public LabVO getLabDetail(Long id) {
        Lab lab = labMapper.selectById(id);
        if (lab == null) {
            throw new BusinessException(ErrorCode.LAB_NOT_FOUND);
        }
        return toVO(lab);
    }

    @Override
    @Transactional
    public LabVO createLab(LabDTO.CreateRequest request) {
        Lab lab = new Lab();
        lab.setLabCode(request.getLabCode());
        lab.setAssetRoomId(request.getAssetRoomId());
        lab.setScheduleRoomId(request.getScheduleRoomId());
        lab.setOrgId(request.getOrgId());
        lab.setName(request.getName());
        lab.setDepartment(request.getDepartment());
        lab.setLocation(request.getLocation());
        lab.setBuilding(request.getBuilding());
        lab.setFloor(request.getFloor());
        lab.setRoomNumber(request.getRoomNumber());
        lab.setManagerId(request.getManagerId());
        lab.setCapacity(request.getCapacity());
        ReservationRules.interval(request.getOpenTime(), request.getCloseTime());
        lab.setOpenTime(request.getOpenTime());
        lab.setCloseTime(request.getCloseTime());
        lab.setDescription(request.getDescription());
        lab.setSoftwareFeatures(request.getSoftwareFeatures());
        if (request.getLabType() != null) lab.setLabType(request.getLabType());
        lab.setStatus("open");
        if (lab.getLabType() == null) lab.setLabType("shared");

        labMapper.insert(lab);
        syncSoftwareAssociations(lab.getId(), request.getSoftwareIds());
        syncEquipmentAssociations(lab.getId(), request.getEquipmentIds(), false);
        return toVO(lab);
    }

    @Override
    @Transactional
    public LabVO updateLab(Long id, LabDTO.CreateRequest request) {
        Lab lab = labMapper.selectById(id);
        if (lab == null) {
            throw new BusinessException(ErrorCode.LAB_NOT_FOUND);
        }

        if (request.getLabCode() != null) lab.setLabCode(request.getLabCode());
        if (request.getAssetRoomId() != null) lab.setAssetRoomId(request.getAssetRoomId());
        if (request.getScheduleRoomId() != null) lab.setScheduleRoomId(request.getScheduleRoomId());
        if (request.getOrgId() != null) lab.setOrgId(request.getOrgId());
        lab.setName(request.getName());
        if (request.getDepartment() != null) lab.setDepartment(request.getDepartment());
        lab.setLocation(request.getLocation());
        lab.setBuilding(request.getBuilding());
        lab.setFloor(request.getFloor());
        lab.setRoomNumber(request.getRoomNumber());
        lab.setManagerId(request.getManagerId());
        lab.setCapacity(request.getCapacity());
        ReservationRules.interval(request.getOpenTime(), request.getCloseTime());
        lab.setOpenTime(request.getOpenTime());
        lab.setCloseTime(request.getCloseTime());
        lab.setDescription(request.getDescription());
        lab.setSoftwareFeatures(request.getSoftwareFeatures());
        if (request.getLabType() != null) lab.setLabType(request.getLabType());

        labMapper.updateById(lab);
        if (request.getSoftwareIds() != null) {
            syncSoftwareAssociations(id, request.getSoftwareIds());
        }
        if (request.getEquipmentIds() != null) {
            syncEquipmentAssociations(id, request.getEquipmentIds(), true);
        }
        return toVO(lab);
    }

    @Override
    @Transactional
    public void deleteLab(Long id) {
        venues.lockLabs(id);
        if (equipmentMapper.selectCount(new LambdaQueryWrapper<Equipment>().eq(Equipment::getLabId, id)) > 0
                || reservations.selectCount(new LambdaQueryWrapper<com.lab.reservation.entity.Reservation>().eq(com.lab.reservation.entity.Reservation::getLabId, id)) > 0
                || closures.selectCount(new LambdaQueryWrapper<com.lab.reservation.entity.LabClosure>().eq(com.lab.reservation.entity.LabClosure::getLabId, id)) > 0
                || reschedules.selectCount(new LambdaQueryWrapper<com.lab.reservation.entity.RescheduleRequest>().and(w -> w
                .eq(com.lab.reservation.entity.RescheduleRequest::getLabId, id).or().eq(com.lab.reservation.entity.RescheduleRequest::getOldLabId, id))) > 0)
            throw new BusinessException(ErrorCode.RESOURCE_REFERENCED);
        if (labSoftwareRelMapper != null) {
            labSoftwareRelMapper.delete(new LambdaQueryWrapper<LabSoftwareRel>().eq(LabSoftwareRel::getLabId, id));
        }
        labMapper.deleteById(id);
    }

    private void syncSoftwareAssociations(Long labId, List<Long> softwareIds) {
        if (labSoftwareRelMapper == null || softwareIds == null) return;
        labSoftwareRelMapper.delete(new LambdaQueryWrapper<LabSoftwareRel>().eq(LabSoftwareRel::getLabId, labId));
        for (Long sid : softwareIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList())) {
            LabSoftwareRel rel = new LabSoftwareRel();
            rel.setLabId(labId);
            rel.setSoftwareId(sid);
            labSoftwareRelMapper.insert(rel);
        }
    }

    private void syncEquipmentAssociations(Long labId, List<Long> equipmentIds, boolean clearUnselected) {
        if (equipmentIds == null) return;
        List<Long> cleanIds = equipmentIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (clearUnselected) {
            LambdaUpdateWrapper<Equipment> unassignWrapper = new LambdaUpdateWrapper<Equipment>()
                    .eq(Equipment::getLabId, labId)
                    .set(Equipment::getLabId, null);
            if (!cleanIds.isEmpty()) {
                unassignWrapper.notIn(Equipment::getId, cleanIds);
            }
            equipmentMapper.update(null, unassignWrapper);
        }
        if (!cleanIds.isEmpty()) {
            equipmentMapper.update(null, new LambdaUpdateWrapper<Equipment>()
                    .in(Equipment::getId, cleanIds)
                    .set(Equipment::getLabId, labId));
        }
    }

    private LabVO toVO(Lab lab) {
        LabVO vo = new LabVO();
        vo.setId(lab.getId());
        vo.setLabCode(lab.getLabCode());
        vo.setAssetRoomId(lab.getAssetRoomId());
        vo.setScheduleRoomId(lab.getScheduleRoomId());
        vo.setOrgId(lab.getOrgId());
        vo.setName(lab.getName());
        vo.setDepartment(lab.getDepartment());
        vo.setLocation(lab.getLocation());
        vo.setBuilding(lab.getBuilding());
        vo.setFloor(lab.getFloor());
        vo.setRoomNumber(lab.getRoomNumber());
        vo.setManagerId(lab.getManagerId());
        vo.setCapacity(lab.getCapacity());
        vo.setOpenTime(lab.getOpenTime());
        vo.setCloseTime(lab.getCloseTime());
        vo.setDescription(lab.getDescription());
        vo.setSoftwareFeatures(lab.getSoftwareFeatures());
        vo.setImage(lab.getImage());
        vo.setStatus(lab.getStatus());
        vo.setLabType(lab.getLabType());
        vo.setCreatedAt(ConvertUtil.formatDateTime(lab.getCreatedAt()));

        if (lab.getManagerId() != null) {
            User manager = userMapper.selectById(lab.getManagerId());
            if (manager != null) {
                vo.setManager(manager.getRealName());
            }
        }

        Long count = equipmentMapper.selectCount(
                new LambdaQueryWrapper<Equipment>()
                        .eq(Equipment::getLabId, lab.getId())
                        .ne(Equipment::getStatus, "scrapped"));
        vo.setEquipmentCount(count != null ? count.intValue() : 0);

        List<Equipment> labEquipments = equipmentMapper.selectList(
                new LambdaQueryWrapper<Equipment>()
                        .eq(Equipment::getLabId, lab.getId())
                        .ne(Equipment::getStatus, "scrapped"));
        if (labEquipments != null) {
            vo.setEquipmentIds(labEquipments.stream().map(Equipment::getId).collect(Collectors.toList()));
        } else {
            vo.setEquipmentIds(Collections.emptyList());
        }

        if (labSoftwareRelMapper != null && softwareMapper != null) {
            List<LabSoftwareRel> rels = labSoftwareRelMapper.selectList(
                    new LambdaQueryWrapper<LabSoftwareRel>().eq(LabSoftwareRel::getLabId, lab.getId()));
            List<Long> sids = rels.stream().map(LabSoftwareRel::getSoftwareId).distinct().collect(Collectors.toList());
            vo.setSoftwareIds(sids);
            if (!sids.isEmpty()) {
                List<Software> softwares = softwareMapper.selectBatchIds(sids);
                if (softwareService != null) {
                    vo.setSoftwareList(softwares.stream().map(softwareService::toVO).collect(Collectors.toList()));
                }
            } else {
                vo.setSoftwareList(Collections.emptyList());
            }
        }

        return vo;
    }
}
