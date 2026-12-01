package com.lab.reservation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.lab.reservation.common.*;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service @RequiredArgsConstructor
public class EquipmentStateService {
    private final EquipmentMapper equipment;
    private final LabMapper labs;
    private final ReservationMapper reservations;
    private final EquipmentStateRecordMapper records;
    private final VenueService venues;

    /** Call inside the caller's transaction: lab -> equipment, never the reverse. */
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public Equipment lockManaged(Long id) {
        Equipment initial=equipment.selectById(id);if(initial==null)throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        venues.lockLabs(initial.getLabId());
        Equipment e=equipment.selectOne(new LambdaQueryWrapper<Equipment>().eq(Equipment::getId,id).last("FOR UPDATE"));
        if(e==null||!Objects.equals(e.getLabId(),initial.getLabId()))throw new BusinessException(ErrorCode.EQUIPMENT_STATE_INVALID);
        Lab lab=labs.selectOne(new LambdaQueryWrapper<Lab>().eq(Lab::getId,e.getLabId()).last("FOR UPDATE"));
        if(!"admin".equals(SecurityUtil.getCurrentRole())&&!("teacher".equals(SecurityUtil.getCurrentRole())
                &&Objects.equals(lab.getManagerId(),SecurityUtil.getCurrentUserId())))throw new BusinessException(ErrorCode.FORBIDDEN);
        return e;
    }
    @Transactional public EquipmentStateRecord transition(Long id,String target,String reason) {
        if(target==null||!Set.of("maintenance","available","scrapped").contains(target)
                ||reason==null||reason.isBlank()||reason.length()>500)throw new BusinessException(ErrorCode.BAD_REQUEST);
        Equipment e=lockManaged(id);String before=e.getStatus();
        if("scrapped".equals(before)||before.equals(target)
                ||("available".equals(target)&&!Set.of("maintenance","locked").contains(before))
                ||("scrapped".equals(target)&&"in-use".equals(before)))throw new BusinessException(ErrorCode.EQUIPMENT_STATE_INVALID);
        if("scrapped".equals(target)&&!reservations.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getEquipmentId,id).in(Reservation::getStatus,ReservationRules.ACTIVE_STATUSES).last("FOR UPDATE")).isEmpty())
            throw new BusinessException(ErrorCode.EQUIPMENT_RESERVED);
        if("available".equals(target)&&!reservations.selectList(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getEquipmentId,id).eq(Reservation::getStatus,"in-use").last("FOR UPDATE")).isEmpty())target="in-use";
        int changed=equipment.update(null,new LambdaUpdateWrapper<Equipment>().eq(Equipment::getId,id)
                .eq(Equipment::getStatus,before).set(Equipment::getStatus,target));
        if(changed!=1)throw new BusinessException(ErrorCode.EQUIPMENT_STATE_INVALID);
        EquipmentStateRecord record=new EquipmentStateRecord();record.setEquipmentId(id);record.setFromStatus(before);
        record.setToStatus(target);record.setReason(reason);record.setOperatorId(SecurityUtil.getCurrentUserId());records.insert(record);return record;
    }
}
