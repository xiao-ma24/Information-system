package com.lab.reservation.service.impl;

import com.lab.reservation.common.BusinessTime;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.AfterCommit;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.UsageDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.OrderService;
import com.lab.reservation.service.CreditService;
import com.lab.reservation.service.SseService;
import com.lab.reservation.service.UsageService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.RealtimeStatusVO;
import com.lab.reservation.vo.UsageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UsageServiceImpl implements UsageService {

    private final UsageRecordMapper usageRecordMapper;
    private final ReservationMapper reservationMapper;
    private final EquipmentMapper equipmentMapper;
    private final UserMapper userMapper;
    private final LabMapper labMapper;
    private final com.lab.reservation.service.VenueService venues;
    private final CreditService creditService;
    private final OrderService orderService;
    private final SseService sseService;

    @Override
    public PageResult<UsageVO> getUsageRecords(int page, int size, Long equipmentId) {
        Page<UsageRecord> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<UsageRecord> wrapper = new LambdaQueryWrapper<>();

        String currentRole = SecurityUtil.getCurrentRole();
        Long currentUserId = SecurityUtil.getCurrentUserId();
        if (!"admin".equals(currentRole)) {
            List<Long> managedEquipment = "teacher".equals(currentRole)
                    ? managedLabIds(currentUserId) : List.of();
            wrapper.and(scope -> {
                scope.eq(UsageRecord::getUserId, currentUserId);
                if (!managedEquipment.isEmpty()) scope.or().in(UsageRecord::getLabId, managedEquipment);
            });
        }

        if (equipmentId != null) {
            wrapper.eq(UsageRecord::getEquipmentId, equipmentId);
        }
        wrapper.orderByDesc(UsageRecord::getCreatedAt);

        Page<UsageRecord> result = usageRecordMapper.selectPage(pageParam, wrapper);
        List<UsageVO> records = result.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    @Override
    @Transactional
    public void submitAction(Long userId, UsageDTO.ActionRequest request) {
        String action = request.getAction();
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getId, userId).last("FOR UPDATE"));
        String operatorName = user != null ? user.getRealName() : "Unknown";

        if (!java.util.List.of("check-in", "check-out", "lock", "unlock").contains(action))
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        Reservation target = reservationMapper.selectById(request.getReservationId());
        if (target != null) venues.lockLabs(target.getLabId());
        if (target != null && target.getEquipmentId()!=null) {
            Equipment locked = equipmentMapper.selectOne(new LambdaQueryWrapper<Equipment>()
                    .eq(Equipment::getId, target.getEquipmentId()).last("FOR UPDATE"));
            if (locked == null) throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        }
        switch (action) {
            case "check-in":
                handleCheckIn(userId, request, operatorName);
                break;
            case "check-out":
                handleCheckOut(request, operatorName);
                break;
            case "lock":
                handleLock(request, operatorName);
                break;
            case "unlock":
                handleUnlock(request, operatorName);
                break;
            default:
                throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
    }

    @Override
    public List<RealtimeStatusVO> getRealtimeStatus(Long labId) {
        LambdaQueryWrapper<Equipment> wrapper = new LambdaQueryWrapper<>();
        if (labId != null) {
            wrapper.eq(Equipment::getLabId, labId);
        }
        List<Equipment> equipmentList = equipmentMapper.selectList(wrapper);

        List<RealtimeStatusVO> result = new ArrayList<>();
        for (Equipment equipment : equipmentList) {
            RealtimeStatusVO vo = new RealtimeStatusVO();
            vo.setEquipmentId(equipment.getId());
            vo.setEquipmentName(equipment.getName());
            vo.setStatus(equipment.getStatus());

            // Find active in-use reservation
            LambdaQueryWrapper<Reservation> resWrapper = new LambdaQueryWrapper<>();
            resWrapper.eq(Reservation::getEquipmentId, equipment.getId());
            resWrapper.eq(Reservation::getStatus, "in-use");
            resWrapper.last("LIMIT 1");
            Reservation activeRes = reservationMapper.selectOne(resWrapper);

            if (activeRes != null) {
                User resUser = userMapper.selectById(activeRes.getUserId());
                if (resUser != null) {
                    vo.setCurrentUser(resUser.getRealName());
                }
                vo.setEstimatedEndTime(activeRes.getEndTime());
            }

            result.add(vo);
        }

        return result;
    }

    private void handleCheckIn(Long userId, UsageDTO.ActionRequest request, String operatorName) {
        Reservation reservation = reservationMapper.selectById(request.getReservationId());
        if (reservation == null || !"approved".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }

        // Ownership check: only the reservation owner can check in
        Long currentUserId = SecurityUtil.getCurrentUserId();
        boolean rentalAdmin="external".equals(reservation.getSourceType())&&"admin".equals(SecurityUtil.getCurrentRole());
        if (!reservation.getUserId().equals(currentUserId)&&!rentalAdmin) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        venues.validateCheckIn(reservation);
        // Create usage record
        UsageRecord record = new UsageRecord();
        record.setReservationId(reservation.getId());
        record.setLabId(reservation.getLabId());
        record.setEquipmentId(reservation.getEquipmentId());
        record.setUserId(reservation.getUserId());
        record.setCheckInTime(BusinessTime.now());
        usageRecordMapper.insert(record);

        // Conditional update: only succeed if status is still 'approved' (race condition protection)
        reservation.setStatus("in-use");
        LambdaUpdateWrapper<Reservation> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Reservation::getId, reservation.getId());
        updateWrapper.eq(Reservation::getStatus, "approved");
        int rows = reservationMapper.update(reservation, updateWrapper);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }

        // Update equipment status
        Equipment equipment = reservation.getEquipmentId()==null ? null : equipmentMapper.selectById(reservation.getEquipmentId());
        if (equipment != null) {
            int changed = equipmentMapper.update(null, new LambdaUpdateWrapper<Equipment>()
                    .eq(Equipment::getId, equipment.getId()).eq(Equipment::getStatus, "available")
                    .set(Equipment::getStatus, "in-use"));
            if (changed == 0) throw new com.lab.reservation.common.BusinessException(
                    com.lab.reservation.common.ErrorCode.EQUIPMENT_UNAVAILABLE);
        }

        orderService.addEvent(reservation.getId(), "check-in", operatorName, "签到使用设备");

        // Broadcast SSE update
        AfterCommit.run(() -> sseService.broadcast(getRealtimeStatus(null)));
    }

    private void handleCheckOut(UsageDTO.ActionRequest request, String operatorName) {
        Reservation reservation = reservationMapper.selectById(request.getReservationId());
        if (reservation == null || !"in-use".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }

        // Ownership check: only the reservation owner can check out
        Long currentUserId = SecurityUtil.getCurrentUserId();
        boolean rentalAdmin="external".equals(reservation.getSourceType())&&"admin".equals(SecurityUtil.getCurrentRole());
        if (!reservation.getUserId().equals(currentUserId)&&!rentalAdmin) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        // Find usage record
        LambdaQueryWrapper<UsageRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UsageRecord::getReservationId, reservation.getId());
        wrapper.isNull(UsageRecord::getCheckOutTime);
        wrapper.last("LIMIT 1");
        UsageRecord record = usageRecordMapper.selectOne(wrapper);

        if (record != null) {
            record.setCheckOutTime(BusinessTime.now());
            record.setCondition(request.getCondition());
            record.setRemark(request.getRemark());
            usageRecordMapper.updateById(record);
        }

        // Conditional update: only succeed if status is still 'in-use' (race condition protection)
        reservation.setStatus("completed");
        LambdaUpdateWrapper<Reservation> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Reservation::getId, reservation.getId());
        updateWrapper.eq(Reservation::getStatus, "in-use");
        int rows = reservationMapper.update(reservation, updateWrapper);
        if (rows == 0) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }

        // Update equipment status
        Equipment equipment = reservation.getEquipmentId()==null ? null : equipmentMapper.selectById(reservation.getEquipmentId());
        if (equipment != null) {
            equipmentMapper.update(null, new LambdaUpdateWrapper<Equipment>()
                    .eq(Equipment::getId, equipment.getId()).eq(Equipment::getStatus, "in-use")
                    .set(Equipment::getStatus, "available"));
        }

        orderService.addEvent(reservation.getId(), "check-out", operatorName, "归还设备");

        // Handle damaged/lost credit deduction
        if (request.getCondition() != null) {
            int deduction = 0;
            String reason = null;
            if ("damaged".equals(request.getCondition())) {
                deduction = -20;
                reason = "设备损坏扣分";
            } else if ("lost".equals(request.getCondition())) {
                deduction = -50;
                reason = "设备丢失扣分";
            }

            if (deduction != 0) {
                creditService.adjustCredit(reservation.getUserId(), deduction, reason);
            }
        }

        // Broadcast SSE update
        AfterCommit.run(() -> sseService.broadcast(getRealtimeStatus(null)));
    }

    private void handleLock(UsageDTO.ActionRequest request, String operatorName) {
        // Role check: only admin or teacher can lock equipment
        String currentRole = SecurityUtil.getCurrentRole();
        if (!"admin".equals(currentRole) && !"teacher".equals(currentRole)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        Reservation reservation = reservationMapper.selectById(request.getReservationId());
        if (reservation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        Equipment equipment = reservation.getEquipmentId()==null ? null : equipmentMapper.selectById(reservation.getEquipmentId());
        requireEquipmentManager(equipment);
        if (equipment != null) {
            int changed = equipmentMapper.update(null, new LambdaUpdateWrapper<Equipment>()
                    .eq(Equipment::getId, equipment.getId()).in(Equipment::getStatus, "available", "in-use")
                    .set(Equipment::getStatus, "locked"));
            if (changed == 0) throw new BusinessException(ErrorCode.EQUIPMENT_UNAVAILABLE);
        }

        orderService.addEvent(reservation.getId(), "lock", operatorName,
                request.getRemark() != null ? request.getRemark() : "锁定设备");

        AfterCommit.run(() -> sseService.broadcast(getRealtimeStatus(null)));
    }

    private void handleUnlock(UsageDTO.ActionRequest request, String operatorName) {
        // Role check: only admin or teacher can unlock equipment
        String currentRole = SecurityUtil.getCurrentRole();
        if (!"admin".equals(currentRole) && !"teacher".equals(currentRole)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        Reservation reservation = reservationMapper.selectById(request.getReservationId());
        if (reservation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        Equipment equipment = reservation.getEquipmentId()==null ? null : equipmentMapper.selectById(reservation.getEquipmentId());
        requireEquipmentManager(equipment);
        if (equipment != null) {
            long inUse = reservationMapper.selectCount(new LambdaQueryWrapper<Reservation>()
                    .eq(Reservation::getEquipmentId, equipment.getId()).eq(Reservation::getStatus, "in-use"));
            equipmentMapper.update(null, new LambdaUpdateWrapper<Equipment>()
                    .eq(Equipment::getId, equipment.getId()).eq(Equipment::getStatus, "locked")
                    .set(Equipment::getStatus, inUse > 0 ? "in-use" : "available"));
        }

        orderService.addEvent(reservation.getId(), "unlock", operatorName,
                request.getRemark() != null ? request.getRemark() : "解锁设备");

        AfterCommit.run(() -> sseService.broadcast(getRealtimeStatus(null)));
    }

    private List<Long> managedLabIds(Long userId) {
        return labMapper.selectList(new LambdaQueryWrapper<Lab>().eq(Lab::getManagerId,userId))
                .stream().map(Lab::getId).collect(Collectors.toList());
    }

    private void requireEquipmentManager(Equipment equipment) {
        if (equipment == null) throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        if ("admin".equals(SecurityUtil.getCurrentRole())) return;
        Lab lab = labMapper.selectById(equipment.getLabId());
        if (!"teacher".equals(SecurityUtil.getCurrentRole()) || lab == null
                || !java.util.Objects.equals(lab.getManagerId(), SecurityUtil.getCurrentUserId()))
            throw new BusinessException(ErrorCode.FORBIDDEN);
    }

    private UsageVO toVO(UsageRecord record) {
        UsageVO vo = new UsageVO();
        vo.setId(record.getId());
        vo.setReservationId(record.getReservationId());
        vo.setLabId(record.getLabId());
        Lab lab=record.getLabId()==null?null:labMapper.selectById(record.getLabId());if(lab!=null)vo.setLabName(lab.getName());
        vo.setEquipmentId(record.getEquipmentId());
        vo.setUserId(record.getUserId());
        vo.setCheckInTime(ConvertUtil.formatDateTime(record.getCheckInTime()));
        vo.setCheckOutTime(ConvertUtil.formatDateTime(record.getCheckOutTime()));
        vo.setActualUsage(record.getActualUsage());
        vo.setCondition(record.getCondition());
        vo.setRemark(record.getRemark());

        // Enrich equipment name
        if (record.getEquipmentId() != null) {
            Equipment equipment = equipmentMapper.selectById(record.getEquipmentId());
            if (equipment != null) {
                vo.setEquipmentName(equipment.getName());
            }
        }

        // Enrich user name
        if (record.getUserId() != null) {
            User user = userMapper.selectById(record.getUserId());
            if (user != null) {
                vo.setUserName(user.getRealName());
            }
        }

        return vo;
    }
}
