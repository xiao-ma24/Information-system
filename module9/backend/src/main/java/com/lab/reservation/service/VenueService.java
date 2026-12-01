package com.lab.reservation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.lab.reservation.common.*;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.vo.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

/** One lab row serializes bookings, closures and usage transitions. */
@Service @RequiredArgsConstructor
public class VenueService {
    private final LabMapper labs;
    private final EquipmentMapper equipment;
    private final ReservationMapper reservations;
    private final LabClosureMapper closures;

    public String labName(Long id) {
        Lab lab = labs.selectById(id);
        return lab == null ? "实验室 " + id : lab.getName();
    }

    public void lockLabs(Long... ids) {
        Arrays.stream(ids).filter(Objects::nonNull).distinct().sorted().forEach(id -> {
            if (labs.selectOne(new LambdaQueryWrapper<Lab>().eq(Lab::getId,id).last("FOR UPDATE"))==null)
                throw new BusinessException(ErrorCode.LAB_NOT_FOUND);
        });
    }
    public void validate(User user, Reservation r) {
        Lab lab=labs.selectOne(new LambdaQueryWrapper<Lab>().eq(Lab::getId,r.getLabId()).last("FOR UPDATE"));
        ReservationRules.validate(lab,r.getDate().toString(),r.getStartTime(),r.getEndTime());
        if (r.getEquipmentId()!=null) {
            Equipment e=equipment.selectOne(new LambdaQueryWrapper<Equipment>().eq(Equipment::getId,r.getEquipmentId()).last("FOR UPDATE"));
            if(e==null) throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
            if(!Objects.equals(e.getLabId(),r.getLabId())) throw new BusinessException(ErrorCode.EQUIPMENT_LAB_MISMATCH);
            if(!"available".equals(e.getStatus())) throw new BusinessException(ErrorCode.EQUIPMENT_UNAVAILABLE);
            if(!reservations.selectList(new LambdaQueryWrapper<Reservation>()
                    .eq(Reservation::getEquipmentId,r.getEquipmentId()).eq(Reservation::getDate,r.getDate())
                    .in(Reservation::getStatus,ReservationRules.ACTIVE_STATUSES)
                    .ne(r.getId()!=null,Reservation::getId,r.getId())
                    .lt(Reservation::getStartTime,r.getEndTime()).gt(Reservation::getEndTime,r.getStartTime())
                    .last("FOR UPDATE")).isEmpty()) throw new BusinessException(ErrorCode.TIME_SLOT_CONFLICT);
        }
        String source=r.getSourceType();
        boolean admin="admin".equals(user.getRole()), teacher="teacher".equals(user.getRole());
        if (source==null || !List.of("student","teacher","external","teaching","shared").contains(source)
                || ("student".equals(user.getRole()) && !"student".equals(source))
                || ("student".equals(source) && !"student".equals(user.getRole()))
                || (List.of("teacher","teaching","shared").contains(source) && !admin && !teacher)
                || ("external".equals(source) && !admin)) throw new BusinessException(ErrorCode.SOURCE_TYPE_INVALID);
        if ("student".equals(user.getRole())) {
            if(user.getGrade()==null || user.getGrade()<3 || user.getGrade()>6) throw new BusinessException(ErrorCode.GRADE_NOT_ALLOWED);
            if(!Boolean.TRUE.equals(user.getBookingPermission())) throw new BusinessException(ErrorCode.BOOKING_PERMISSION_DENIED);
        }
        if (!admin && List.of("student", "teacher", "shared").contains(source)
                && lab.getDepartment() != null && !lab.getDepartment().isBlank()
                && !Objects.equals(lab.getDepartment(), user.getDepartment())) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "仅限" + lab.getDepartment() + "师生预约该实验室");
        }
        String needed="teaching".equals(source)?"teaching":"teacher".equals(source)?"research":"shared";
        String labType=lab.getLabType()==null?"shared":lab.getLabType();
        if(!"shared".equals(labType)&&!needed.equals(labType)) throw new BusinessException(ErrorCode.LAB_TYPE_INVALID);
        if(lab.getCapacity()!=null && lab.getCapacity()>0 && r.getParticipants()!=null && r.getParticipants()>lab.getCapacity())
            throw new BusinessException(ErrorCode.CAPACITY_EXCEEDED);
        if("teaching".equals(source) && (r.getCourseName()==null||r.getCourseName().isBlank()
                ||r.getCourseTeacher()==null||r.getCourseTeacher().isBlank()||r.getWeekNo()==null||r.getWeekNo()<1))
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        assertNoClosure(r.getLabId(),r.getDate(),r.getStartTime(),r.getEndTime());
    }
    public void validateCheckIn(Reservation r) {
        lockLabs(r.getLabId());
        Lab lab=labs.selectOne(new LambdaQueryWrapper<Lab>().eq(Lab::getId,r.getLabId()).last("FOR UPDATE"));
        if(!"open".equals(lab.getStatus())) throw new BusinessException(ErrorCode.LAB_CLOSED);
        if(ReservationRules.time(r.getStartTime()).isBefore(ReservationRules.time(lab.getOpenTime()))
                ||ReservationRules.time(r.getEndTime()).isAfter(ReservationRules.time(lab.getCloseTime())))
            throw new BusinessException(ErrorCode.OUTSIDE_OPEN_HOURS);
        LocalDateTime now=BusinessTime.now();
        if(now.isBefore(LocalDateTime.of(r.getDate(),ReservationRules.time(r.getStartTime())))
                ||!now.isBefore(LocalDateTime.of(r.getDate(),ReservationRules.time(r.getEndTime())))) throw new BusinessException(ErrorCode.TIME_RANGE_INVALID);
        assertNoClosure(r.getLabId(),r.getDate(),r.getStartTime(),r.getEndTime());
    }
    public void assertNoClosure(Long labId,LocalDate date,String start,String end) {
        if(!closures.selectList(new LambdaQueryWrapper<LabClosure>().eq(LabClosure::getLabId,labId)
                .eq(LabClosure::getStatus,"active").lt(LabClosure::getStartAt,LocalDateTime.of(date,ReservationRules.time(end)))
                .gt(LabClosure::getEndAt,LocalDateTime.of(date,ReservationRules.time(start))).last("FOR UPDATE")).isEmpty())
            throw new BusinessException(ErrorCode.LAB_CLOSURE_CONFLICT);
    }
    public AvailabilityVO availability(Long labId,String date,String start,String end) {
        LocalDate day=ReservationRules.date(date);ReservationRules.interval(start,end);
        Lab lab=labs.selectById(labId);
        if(lab==null) throw new BusinessException(ErrorCode.LAB_NOT_FOUND);
        if(!"open".equals(lab.getStatus())) return new AvailabilityVO(false,"LAB_CLOSED","实验室未开放");
        if(ReservationRules.time(start).isBefore(ReservationRules.time(lab.getOpenTime()))
                ||ReservationRules.time(end).isAfter(ReservationRules.time(lab.getCloseTime())))
            return new AvailabilityVO(false,"OUTSIDE_OPEN_HOURS","不在开放时间内");
        boolean closed=closures.selectCount(new LambdaQueryWrapper<LabClosure>().eq(LabClosure::getLabId,labId)
                .eq(LabClosure::getStatus,"active").lt(LabClosure::getStartAt,LocalDateTime.of(day,ReservationRules.time(end)))
                .gt(LabClosure::getEndAt,LocalDateTime.of(day,ReservationRules.time(start))))>0;
        if(closed) return new AvailabilityVO(false,"LAB_CLOSURE_CONFLICT","场地已封闭");
        boolean occupied=reservations.selectCount(new LambdaQueryWrapper<Reservation>().eq(Reservation::getLabId,labId)
                .eq(Reservation::getDate,day).in(Reservation::getStatus,ReservationRules.ACTIVE_STATUSES)
                .lt(Reservation::getStartTime,end).gt(Reservation::getEndTime,start))>0;
        return new AvailabilityVO(!occupied,occupied?"TIME_SLOT_CONFLICT":"AVAILABLE",occupied?"时段已被占用":"可用");
    }
    public List<TimeSlotVO> slots(Long labId,String date) {
        Lab lab=labs.selectById(labId);if(lab==null) throw new BusinessException(ErrorCode.LAB_NOT_FOUND);
        LocalTime start=ReservationRules.time(lab.getOpenTime()),close=ReservationRules.time(lab.getCloseTime());
        ReservationRules.interval(lab.getOpenTime(),lab.getCloseTime());List<TimeSlotVO> result=new ArrayList<>();
        while(start.isBefore(close)) {
            LocalTime end=start.plusHours(1);if(!end.isAfter(start)||end.isAfter(close))end=close;
            TimeSlotVO slot=new TimeSlotVO();slot.setStartTime(start.toString());slot.setEndTime(end.toString());
            slot.setAvailable(availability(labId,date,start.toString(),end.toString()).isAvailable());result.add(slot);start=end;
        }
        return result;
    }
    public List<java.util.Map<String,Object>> calendar(Long labId,String from,String to) {
        LocalDate first=ReservationRules.date(from),last=ReservationRules.date(to);
        if(last.isBefore(first)||java.time.temporal.ChronoUnit.DAYS.between(first,last)>31) throw new BusinessException(ErrorCode.BAD_REQUEST);
        if(labs.selectById(labId)==null) throw new BusinessException(ErrorCode.LAB_NOT_FOUND);
        List<java.util.Map<String,Object>> result=new ArrayList<>();
        for(Reservation r:reservations.selectList(new LambdaQueryWrapper<Reservation>().eq(Reservation::getLabId,labId)
                .in(Reservation::getStatus,ReservationRules.ACTIVE_STATUSES).ge(Reservation::getDate,first).le(Reservation::getDate,last))) {
            java.util.Map<String,Object> row=new java.util.LinkedHashMap<>();row.put("type","reservation");
            row.put("sourceType",r.getSourceType());row.put("startAt",LocalDateTime.of(r.getDate(),ReservationRules.time(r.getStartTime())));
            row.put("endAt",LocalDateTime.of(r.getDate(),ReservationRules.time(r.getEndTime())));result.add(row);
        }
        for(LabClosure c:closures.selectList(new LambdaQueryWrapper<LabClosure>().eq(LabClosure::getLabId,labId).eq(LabClosure::getStatus,"active")
                .lt(LabClosure::getStartAt,last.plusDays(1).atStartOfDay()).gt(LabClosure::getEndAt,first.atStartOfDay()))) {
            java.util.Map<String,Object> row=new java.util.LinkedHashMap<>();row.put("type","closure");
            row.put("startAt",c.getStartAt());row.put("endAt",c.getEndAt());result.add(row);
        }
        result.sort(java.util.Comparator.comparing(row->(LocalDateTime)row.get("startAt")));return result;
    }
    private void requireManager(Long labId) {
        if (!"admin".equals(SecurityUtil.getCurrentRole())) throw new BusinessException(ErrorCode.FORBIDDEN);
    }
    @Transactional public LabClosure createClosure(Long labId,LocalDateTime start,LocalDateTime end,String reason) {
        if(start==null||end==null||!start.isBefore(end)||reason==null||reason.isBlank()||reason.length()>500) throw new BusinessException(ErrorCode.BAD_REQUEST);
        lockLabs(labId);requireManager(labId);
        if(!closures.selectList(new LambdaQueryWrapper<LabClosure>().eq(LabClosure::getLabId,labId).eq(LabClosure::getStatus,"active")
                .lt(LabClosure::getStartAt,end).gt(LabClosure::getEndAt,start).last("FOR UPDATE")).isEmpty()) throw new BusinessException(ErrorCode.LAB_CLOSURE_CONFLICT);
        List<Reservation> active=reservations.selectList(new LambdaQueryWrapper<Reservation>().eq(Reservation::getLabId,labId)
                .in(Reservation::getStatus,ReservationRules.ACTIVE_STATUSES).ge(Reservation::getDate,start.toLocalDate())
                .le(Reservation::getDate,end.toLocalDate()).last("FOR UPDATE"));
        for(Reservation r:active) if(LocalDateTime.of(r.getDate(),ReservationRules.time(r.getStartTime())).isBefore(end)
                &&LocalDateTime.of(r.getDate(),ReservationRules.time(r.getEndTime())).isAfter(start)) throw new BusinessException(ErrorCode.LAB_CLOSURE_CONFLICT);
        LabClosure c=new LabClosure();c.setLabId(labId);c.setStartAt(start);c.setEndAt(end);c.setReason(reason);
        c.setStatus("active");c.setCreatedBy(SecurityUtil.getCurrentUserId());closures.insert(c);return c;
    }
    @Transactional public void cancelClosure(Long id) {
        LabClosure c=closures.selectById(id);if(c==null) throw new BusinessException(ErrorCode.NOT_FOUND);
        lockLabs(c.getLabId());requireManager(c.getLabId());
        closures.update(null,new LambdaUpdateWrapper<LabClosure>().eq(LabClosure::getId,id).eq(LabClosure::getStatus,"active")
                .set(LabClosure::getStatus,"cancelled").set(LabClosure::getCancelledBy,SecurityUtil.getCurrentUserId())
                .set(LabClosure::getCancelledAt,BusinessTime.now()));
    }
}
