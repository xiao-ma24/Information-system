package com.lab.reservation.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.entity.UsageRecord;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UsageRecordMapper;
import com.lab.reservation.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationSchedulerHelper {

    private final ReservationMapper reservationMapper;
    private final EquipmentMapper equipmentMapper;
    private final UsageRecordMapper usageRecordMapper;
    private final OrderService orderService;
    private final com.lab.reservation.service.VenueService venues;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean processCheckIn(Reservation reservation, LocalDateTime now) {
        venues.lockLabs(reservation.getLabId());
        Reservation current=reservationMapper.selectOne(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getId,reservation.getId()).last("FOR UPDATE"));
        if(current==null || !java.util.Objects.equals(current.getLabId(),reservation.getLabId())) return false;
        reservation=current;
        if (!java.time.LocalDateTime.of(reservation.getDate(),com.lab.reservation.common.ReservationRules.time(reservation.getEndTime())).isAfter(now)) {
            int expired=reservationMapper.update(null,new LambdaUpdateWrapper<Reservation>()
                    .eq(Reservation::getId,reservation.getId()).eq(Reservation::getStatus,"approved")
                    .set(Reservation::getStatus,"completed"));
            if(expired>0) orderService.addEvent(reservation.getId(),"auto-check-out","系统","时段已过，结束未签到预约");
            return expired>0;
        }
        Equipment locked = reservation.getEquipmentId()==null?null:equipmentMapper.selectOne(new LambdaQueryWrapper<Equipment>()
                .eq(Equipment::getId, reservation.getEquipmentId()).last("FOR UPDATE"));
        if (reservation.getEquipmentId()!=null && locked == null) throw new com.lab.reservation.common.BusinessException(
                com.lab.reservation.common.ErrorCode.EQUIPMENT_NOT_FOUND);
        venues.validateCheckIn(reservation);
        LambdaUpdateWrapper<Reservation> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Reservation::getId, reservation.getId());
        updateWrapper.eq(Reservation::getStatus, "approved");
        updateWrapper.set(Reservation::getStatus, "in-use");
        int rows = reservationMapper.update(null, updateWrapper);
        if (rows == 0) {
            return false;
        }

        UsageRecord record = new UsageRecord();
        record.setReservationId(reservation.getId());
        record.setLabId(reservation.getLabId());
        record.setEquipmentId(reservation.getEquipmentId());
        record.setUserId(reservation.getUserId());
        record.setCheckInTime(now);
        usageRecordMapper.insert(record);

        Equipment equipment = reservation.getEquipmentId()==null?null:equipmentMapper.selectById(reservation.getEquipmentId());
        if (equipment != null) {
            int changed = equipmentMapper.update(null, new LambdaUpdateWrapper<Equipment>()
                    .eq(Equipment::getId, equipment.getId()).eq(Equipment::getStatus, "available")
                    .set(Equipment::getStatus, "in-use"));
            if (changed == 0) throw new com.lab.reservation.common.BusinessException(
                    com.lab.reservation.common.ErrorCode.EQUIPMENT_UNAVAILABLE);
        }

        orderService.addEvent(reservation.getId(), "auto-check-in", "系统", "系统自动签到");
        log.info("Auto check-in: reservation={}, equipment={}", reservation.getId(), reservation.getEquipmentId());
        return true;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean processCheckOut(Reservation reservation, LocalDateTime now) {
        venues.lockLabs(reservation.getLabId());
        Reservation current=reservationMapper.selectOne(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getId,reservation.getId()).last("FOR UPDATE"));
        if(current==null || !java.util.Objects.equals(current.getLabId(),reservation.getLabId())) return false;
        reservation=current;
        Equipment locked = reservation.getEquipmentId()==null?null:equipmentMapper.selectOne(new LambdaQueryWrapper<Equipment>()
                .eq(Equipment::getId, reservation.getEquipmentId()).last("FOR UPDATE"));
        if (reservation.getEquipmentId()!=null && locked == null) throw new com.lab.reservation.common.BusinessException(
                com.lab.reservation.common.ErrorCode.EQUIPMENT_NOT_FOUND);
        LambdaUpdateWrapper<Reservation> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Reservation::getId, reservation.getId());
        updateWrapper.eq(Reservation::getStatus, "in-use");
        updateWrapper.set(Reservation::getStatus, "completed");
        int rows = reservationMapper.update(null, updateWrapper);
        if (rows == 0) {
            return false;
        }

        LambdaQueryWrapper<UsageRecord> usageWrapper = new LambdaQueryWrapper<>();
        usageWrapper.eq(UsageRecord::getReservationId, reservation.getId());
        usageWrapper.isNull(UsageRecord::getCheckOutTime);
        usageWrapper.last("LIMIT 1");
        UsageRecord usageRecord = usageRecordMapper.selectOne(usageWrapper);
        if (usageRecord != null) {
            usageRecord.setCheckOutTime(now);
            usageRecordMapper.updateById(usageRecord);
        }

        // Only set equipment to available if no other in-use reservations exist for this equipment
        LambdaQueryWrapper<Reservation> otherInUseWrapper = new LambdaQueryWrapper<>();
        otherInUseWrapper.eq(Reservation::getEquipmentId, reservation.getEquipmentId());
        otherInUseWrapper.eq(Reservation::getStatus, "in-use");
        otherInUseWrapper.ne(Reservation::getId, reservation.getId());
        Long otherInUseCount = reservation.getEquipmentId()==null?1L:reservationMapper.selectCount(otherInUseWrapper);

        if (otherInUseCount == 0) {
            Equipment equipment = reservation.getEquipmentId()==null?null:equipmentMapper.selectById(reservation.getEquipmentId());
            if (equipment != null) {
                equipmentMapper.update(null, new LambdaUpdateWrapper<Equipment>()
                    .eq(Equipment::getId, equipment.getId()).eq(Equipment::getStatus, "in-use")
                    .set(Equipment::getStatus, "available"));
            }
        }

        orderService.addEvent(reservation.getId(), "auto-check-out", "系统", "系统自动签退");
        log.info("Auto check-out: reservation={}, equipment={}", reservation.getId(), reservation.getEquipmentId());
        return true;
    }
}
