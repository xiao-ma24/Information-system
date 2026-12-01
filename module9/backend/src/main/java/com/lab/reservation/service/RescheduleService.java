package com.lab.reservation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.*;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/** Requests do not reserve the target. Approval rechecks and replaces in one transaction. */
@Service @RequiredArgsConstructor
public class RescheduleService {
    private final RescheduleRequestMapper requests;
    private final ReservationMapper reservations;
    private final UserMapper users;
    private final VenueService venues;
    private final RuleService rules;
    private final OrderService orders;

    private Reservation booking(Long id) {
        Reservation r=reservations.selectById(id);
        if(r==null) throw new BusinessException(ErrorCode.NOT_FOUND);
        return r;
    }
    private void owner(Reservation r) {
        if(!"admin".equals(SecurityUtil.getCurrentRole())&&!Objects.equals(r.getUserId(),SecurityUtil.getCurrentUserId()))
            throw new BusinessException(ErrorCode.FORBIDDEN);
    }
    private User lockUser(Long id) {
        User user=users.selectOne(new LambdaQueryWrapper<User>().eq(User::getId,id).last("FOR UPDATE"));
        if(user==null) throw new BusinessException(ErrorCode.NOT_FOUND);
        return user;
    }
    private Reservation currentBooking(Long id) {
        Reservation r=reservations.selectOne(new LambdaQueryWrapper<Reservation>().eq(Reservation::getId,id).last("FOR UPDATE"));
        if(r==null||!"approved".equals(r.getStatus())) throw new BusinessException(ErrorCode.RESCHEDULE_PROCESSED);
        return r;
    }
    private void validate(User user,Reservation target) {
        venues.validate(user,target);
        if(!reservations.selectList(new LambdaQueryWrapper<Reservation>().eq(Reservation::getLabId,target.getLabId())
                .eq(Reservation::getDate,target.getDate()).in(Reservation::getStatus,ReservationRules.ACTIVE_STATUSES)
                .ne(Reservation::getId,target.getId()).lt(Reservation::getStartTime,target.getEndTime())
                .gt(Reservation::getEndTime,target.getStartTime()).last("FOR UPDATE")).isEmpty()) throw new BusinessException(ErrorCode.TIME_SLOT_CONFLICT);
        ReservationRule rule=rules.findMatchingRule(target.getEquipmentId(),target.getLabId(),user.getRole());
        long count=rule==null?0:reservations.selectCount(new LambdaQueryWrapper<Reservation>().eq(Reservation::getUserId,user.getId())
                .ne(Reservation::getId,target.getId()).in(Reservation::getStatus,ReservationRules.ACTIVE_STATUSES).last("FOR UPDATE"));
        ReservationRules.limits(rule,user.getCreditScore(),count,target.getDate().toString(),target.getStartTime(),target.getEndTime());
    }
    @Transactional public RescheduleRequest submit(Long reservationId,RescheduleDTO.Create dto) {
        Reservation initial=booking(reservationId);owner(initial);
        User user=lockUser(initial.getUserId());venues.lockLabs(initial.getLabId(),dto.getLabId());
        Reservation r=currentBooking(reservationId);
        if(!Objects.equals(initial.getLabId(),r.getLabId())) throw new BusinessException(ErrorCode.RESCHEDULE_PROCESSED);
        if(!java.time.LocalDateTime.of(r.getDate(),ReservationRules.time(r.getStartTime())).isAfter(BusinessTime.now()))
            throw new BusinessException(ErrorCode.RESCHEDULE_PROCESSED);
        RescheduleRequest request=new RescheduleRequest();request.setReservationId(r.getId());request.setApplicantId(SecurityUtil.getCurrentUserId());request.setOwnerId(r.getUserId());
        request.setOldLabId(r.getLabId());request.setOldEquipmentId(r.getEquipmentId());request.setOldDate(r.getDate());
        request.setOldStartTime(r.getStartTime());request.setOldEndTime(r.getEndTime());
        request.setLabId(dto.getLabId());request.setEquipmentId(dto.getEquipmentId());request.setDate(ReservationRules.date(dto.getDate()));
        request.setStartTime(dto.getStartTime());request.setEndTime(dto.getEndTime());request.setReason(dto.getReason());request.setStatus("pending");
        if(dto.getReason()==null||dto.getReason().isBlank()||dto.getReason().length()>500) throw new BusinessException(ErrorCode.BAD_REQUEST);
        apply(r,request);validate(user,r);
        try {requests.insert(request);} catch(DuplicateKeyException e) {throw new BusinessException(ErrorCode.RESCHEDULE_PENDING);}
        orders.addEvent(r.getId(),"reschedule-request",String.valueOf(SecurityUtil.getCurrentUserId()),dto.getReason());return request;
    }
    private void apply(Reservation r,RescheduleRequest request) {
        r.setLabId(request.getLabId());r.setEquipmentId(request.getEquipmentId());r.setDate(request.getDate());
        r.setStartTime(request.getStartTime());r.setEndTime(request.getEndTime());
    }
    private boolean sameSnapshot(Reservation r,RescheduleRequest q) {
        return Objects.equals(r.getLabId(),q.getOldLabId())&&Objects.equals(r.getEquipmentId(),q.getOldEquipmentId())
            &&Objects.equals(r.getDate(),q.getOldDate())&&Objects.equals(r.getStartTime(),q.getOldStartTime())&&Objects.equals(r.getEndTime(),q.getOldEndTime());
    }
    private RescheduleRequest request(Long id) {
        RescheduleRequest q=requests.selectById(id);if(q==null) throw new BusinessException(ErrorCode.NOT_FOUND);return q;
    }
    @Transactional public void review(Long id,RescheduleDTO.Review dto) {
        if(!"admin".equals(SecurityUtil.getCurrentRole())) throw new BusinessException(ErrorCode.FORBIDDEN);
        RescheduleRequest initial=request(id);Reservation old=booking(initial.getReservationId());
        User user=lockUser(old.getUserId());venues.lockLabs(old.getLabId(),initial.getLabId());
        RescheduleRequest q=requests.selectOne(new LambdaQueryWrapper<RescheduleRequest>().eq(RescheduleRequest::getId,id).last("FOR UPDATE"));
        if(q==null||!"pending".equals(q.getStatus())) throw new BusinessException(ErrorCode.RESCHEDULE_PROCESSED);
        if(!List.of("approve","reject").contains(dto.getAction())) throw new BusinessException(ErrorCode.BAD_REQUEST);
        if("approve".equals(dto.getAction())) {
            Reservation r=currentBooking(q.getReservationId());
            if(!sameSnapshot(r,q)||!Objects.equals(r.getLabId(),old.getLabId())
                    ||!java.time.LocalDateTime.of(r.getDate(),ReservationRules.time(r.getStartTime())).isAfter(BusinessTime.now()))
                throw new BusinessException(ErrorCode.RESCHEDULE_PROCESSED);
            apply(r,q);validate(user,r);
            int changed=reservations.update(null,new LambdaUpdateWrapper<Reservation>().eq(Reservation::getId,r.getId())
                .eq(Reservation::getStatus,"approved").set(Reservation::getLabId,r.getLabId()).set(Reservation::getEquipmentId,r.getEquipmentId())
                .set(Reservation::getDate,r.getDate()).set(Reservation::getStartTime,r.getStartTime()).set(Reservation::getEndTime,r.getEndTime()));
            if(changed!=1) throw new BusinessException(ErrorCode.RESCHEDULE_PROCESSED);
        }
        String detail = dto.getComment();
        if ("approve".equals(dto.getAction()) && "teaching".equals(old.getSourceType())) {
            detail = "《" + old.getCourseName() + "》第" + old.getWeekNo() + "周调课已通过。原安排："
                    + schedule(q.getOldDate(), q.getOldStartTime(), q.getOldEndTime(), q.getOldLabId())
                    + "；现调整为：" + schedule(q.getDate(), q.getStartTime(), q.getEndTime(), q.getLabId()) + "。";
        }
        finish(id,"approve".equals(dto.getAction())?"approved":"rejected",dto.getComment());
        orders.addEvent(q.getReservationId(),"reschedule-"+dto.getAction(),String.valueOf(SecurityUtil.getCurrentUserId()),detail);
    }
    private String schedule(java.time.LocalDate day, String start, String end, Long labId) {
        return day.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd（EEEE）", Locale.CHINA))
                + " " + start + "–" + end + " " + venues.labName(labId);
    }
    private void finish(Long id,String status,String comment) {
        int changed=requests.update(null,new LambdaUpdateWrapper<RescheduleRequest>().eq(RescheduleRequest::getId,id)
                .eq(RescheduleRequest::getStatus,"pending").set(RescheduleRequest::getStatus,status)
                .set(RescheduleRequest::getReviewerId,SecurityUtil.getCurrentUserId()).set(RescheduleRequest::getReviewComment,comment)
                .set(RescheduleRequest::getReviewedAt,BusinessTime.now()));
        if(changed!=1)throw new BusinessException(ErrorCode.RESCHEDULE_PROCESSED);
    }
    @Transactional public void withdraw(Long id) {
        RescheduleRequest q=request(id);Reservation r=booking(q.getReservationId());owner(r);
        venues.lockLabs(r.getLabId(),q.getLabId());finish(id,"withdrawn",null);
        orders.addEvent(r.getId(),"reschedule-withdraw",String.valueOf(SecurityUtil.getCurrentUserId()),null);
    }
    public PageResult<RescheduleRequest> list(Long reservationId,int page,int size) {
        LambdaQueryWrapper<RescheduleRequest> query=new LambdaQueryWrapper<>();
        if(reservationId!=null){owner(booking(reservationId));query.eq(RescheduleRequest::getReservationId,reservationId);}
        if(!"admin".equals(SecurityUtil.getCurrentRole())) query.eq(RescheduleRequest::getOwnerId,SecurityUtil.getCurrentUserId());
        Page<RescheduleRequest> result=requests.selectPage(new Page<>(page,size),query.orderByDesc(RescheduleRequest::getCreatedAt));
        return new PageResult<>(result.getRecords(),result.getTotal(),result.getCurrent(),result.getSize(),result.getPages());
    }
}
