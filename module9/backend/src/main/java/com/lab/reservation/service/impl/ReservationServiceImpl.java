package com.lab.reservation.service.impl;

import com.lab.reservation.common.BusinessTime;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ReservationRules;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.OrderService;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.service.RuleService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.ReservationVO;
import com.lab.reservation.vo.TimeSlotVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {

    private final ReservationMapper reservationMapper;
    private final UserMapper userMapper;
    private final EquipmentMapper equipmentMapper;
    private final LabMapper labMapper;
    private final RuleService ruleService;
    private final OrderService orderService;
    private final com.lab.reservation.service.VenueService venues;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final List<String> ACTIVE_STATUSES = ReservationRules.ACTIVE_STATUSES;

    @Override
    public PageResult<ReservationVO> getReservationList(ReservationDTO.QueryRequest query) {
        Page<Reservation> pageParam = new Page<>(query.getPage(), query.getSize());
        LambdaQueryWrapper<Reservation> wrapper = new LambdaQueryWrapper<>();

        // IDOR: non-admin users can only see their own reservations
        String currentRole = SecurityUtil.getCurrentRole();
        if (!"admin".equals(currentRole)) {
            wrapper.eq(Reservation::getUserId, SecurityUtil.getCurrentUserId());
        } else if (query.getUserId() != null) {
            wrapper.eq(Reservation::getUserId, query.getUserId());
        }

        if(query.getLabId()!=null) wrapper.eq(Reservation::getLabId,query.getLabId());
        if(query.getSourceType()!=null) wrapper.eq(Reservation::getSourceType,query.getSourceType());
        if (query.getEquipmentId() != null) {
            wrapper.eq(Reservation::getEquipmentId, query.getEquipmentId());
        }
        if (query.getStatus() != null && !query.getStatus().isEmpty()) {
            wrapper.eq(Reservation::getStatus, query.getStatus());
        }
        if (query.getDateFrom() != null && !query.getDateFrom().isEmpty()) {
            wrapper.ge(Reservation::getDate, ReservationRules.date(query.getDateFrom()));
        }
        if (query.getDateTo() != null && !query.getDateTo().isEmpty()) {
            wrapper.le(Reservation::getDate, ReservationRules.date(query.getDateTo()));
        }
        wrapper.orderByDesc(Reservation::getCreatedAt);

        Page<Reservation> result = reservationMapper.selectPage(pageParam, wrapper);
        List<ReservationVO> records = toVOList(result.getRecords());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    @Override
    public ReservationVO getReservation(Long id) {
        Reservation reservation = reservationMapper.selectById(id);
        if (reservation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        // IDOR: non-admin users can only view their own reservations
        String currentRole = SecurityUtil.getCurrentRole();
        if (!"admin".equals(currentRole) && !reservation.getUserId().equals(SecurityUtil.getCurrentUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        return buildReservationVO(reservation);
    }

    @Override
    @Transactional
    public ReservationVO createReservation(Long userId, ReservationDTO.CreateRequest request) {
        User user = lockUser(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        Long labId = resolveLab(request);
        venues.lockLabs(labId);
        Lab lab = labMapper.selectById(labId);
        ReservationRule rule = ruleService.findMatchingRule(request.getEquipmentId(), labId, user.getRole());
        LocalDate reservationDate = ReservationRules.date(request.getDate());
        ReservationRules.validate(lab, request.getDate(), request.getStartTime(), request.getEndTime());
        LambdaQueryWrapper<Reservation> countWrapper = new LambdaQueryWrapper<>();
        countWrapper.eq(Reservation::getUserId, userId).in(Reservation::getStatus, ACTIVE_STATUSES);
        long activeCount = rule == null ? 0 : reservationMapper.selectCount(countWrapper.last("FOR UPDATE"));
        ReservationRules.limits(rule, user.getCreditScore(), activeCount,
                request.getDate(), request.getStartTime(), request.getEndTime());

        // Check time slot conflict
        checkTimeSlotConflict(labId, request.getDate(),
                request.getStartTime(), request.getEndTime(), null);

        // Create reservation
        Reservation reservation = new Reservation();
        reservation.setUserId(userId);
        reservation.setLabId(labId);
        applyVenueFields(reservation, request, user);
        reservation.setEquipmentId(request.getEquipmentId());
        reservation.setDate(reservationDate);
        reservation.setStartTime(request.getStartTime());
        reservation.setEndTime(request.getEndTime());
        reservation.setPurpose(request.getPurpose());
        reservation.setParticipants(request.getParticipants());
        reservation.setRemark(request.getRemark());
        venues.validate(user, reservation);
        validateApplicantInfo(reservation, lab);
        reservation.setStatus("teaching".equals(reservation.getSourceType()) ? "approved" : "pending");

        try {
            reservationMapper.insert(reservation);
        } catch (DuplicateKeyException ex) {
            // Defensive fallback when DB uniqueness guard rejects a concurrent conflicting reservation.
            throw new BusinessException(ErrorCode.TIME_SLOT_CONFLICT);
        }

        // Create order event
        orderService.addEvent(reservation.getId(), "submit", user.getRealName(), "提交预约申请");

        return buildReservationVO(reservation);
    }

    @Override
    @Transactional
    public ReservationVO updateReservation(Long id, ReservationDTO.CreateRequest request) {
        Reservation reservation = reservationMapper.selectById(id);
        if (reservation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        // Ownership check: only the reservation owner or admin can update
        Long currentUserId = SecurityUtil.getCurrentUserId();
        String currentRole = SecurityUtil.getCurrentRole();
        if (!reservation.getUserId().equals(currentUserId) && !"admin".equals(currentRole)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        if (!ReservationRules.EDITABLE_STATUSES.contains(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }
        LocalDate reservationDate = ReservationRules.date(request.getDate());
        Long labId = resolveLab(request);
        User owner = lockUser(reservation.getUserId());
        if (owner == null) throw new BusinessException(ErrorCode.NOT_FOUND);
        venues.lockLabs(reservation.getLabId(), labId);
        Lab lab = labMapper.selectById(labId);
        ReservationRules.validate(lab, request.getDate(), request.getStartTime(), request.getEndTime());
        if (request.getSourceType()!=null && !request.getSourceType().equals(reservation.getSourceType()))
            throw new BusinessException(ErrorCode.SOURCE_TYPE_INVALID);
        ReservationRule rule = ruleService.findMatchingRule(request.getEquipmentId(), labId, owner.getRole());
        LambdaQueryWrapper<Reservation> countWrapper = new LambdaQueryWrapper<>();
        countWrapper.eq(Reservation::getUserId, owner.getId()).in(Reservation::getStatus, ACTIVE_STATUSES)
                .ne(Reservation::getId, id);
        ReservationRules.limits(rule, owner.getCreditScore(), rule == null ? 0 : reservationMapper.selectCount(countWrapper.last("FOR UPDATE")),
                request.getDate(), request.getStartTime(), request.getEndTime());

        // Check time slot conflict (exclude self)
        checkTimeSlotConflict(labId, request.getDate(),
                request.getStartTime(), request.getEndTime(), id);

        Long previousLabId = reservation.getLabId();
        reservation.setLabId(labId);
        applyVenueFields(reservation, request, owner);
        reservation.setEquipmentId(request.getEquipmentId());
        reservation.setDate(reservationDate);
        reservation.setStartTime(request.getStartTime());
        reservation.setEndTime(request.getEndTime());
        reservation.setPurpose(request.getPurpose());
        reservation.setParticipants(request.getParticipants());
        reservation.setRemark(request.getRemark());

        venues.validate(owner, reservation);
        validateApplicantInfo(reservation, lab);
        try {
            int rows = reservationMapper.update(null, new LambdaUpdateWrapper<Reservation>()
                    .eq(Reservation::getId, id).eq(Reservation::getStatus, "pending").eq(Reservation::getLabId, previousLabId)
                    .set(Reservation::getLabId, labId)
                    .set(Reservation::getCourseName, reservation.getCourseName()).set(Reservation::getCourseTeacher, reservation.getCourseTeacher())
                    .set(Reservation::getWeekNo, reservation.getWeekNo())
                    .set(Reservation::getEquipmentId, request.getEquipmentId())
                    .set(Reservation::getDate, reservationDate)
                    .set(Reservation::getStartTime, request.getStartTime()).set(Reservation::getEndTime, request.getEndTime())
                    .set(Reservation::getPurpose, request.getPurpose()).set(Reservation::getParticipants, request.getParticipants())
                    .set(Reservation::getRemark, request.getRemark())
                    .set(Reservation::getAdvisor, reservation.getAdvisor())
                    .set(Reservation::getEquipmentRequirement, reservation.getEquipmentRequirement()));
            if (rows == 0) throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.TIME_SLOT_CONFLICT);
        }
        return buildReservationVO(reservation);
    }

    @Override
    @Transactional
    public void cancelReservation(Long id, Long userId) {
        cancelReservation(id, userId, null);
    }

    @Override
    @Transactional
    public void cancelReservation(Long id, Long userId, String reason) {
        Reservation reservation = reservationMapper.selectById(id);
        if (reservation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        boolean teaching = "teaching".equals(reservation.getSourceType());
        if (teaching) {
            if (!"admin".equals(SecurityUtil.getCurrentRole())) throw new BusinessException(ErrorCode.FORBIDDEN);
            if (reason == null || reason.isBlank() || reason.length() > 500)
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "请填写停课原因（最多500字）");
        }
        // Ownership check: only the reservation owner or admin can cancel
        Long currentUserId = SecurityUtil.getCurrentUserId();
        String currentRole = SecurityUtil.getCurrentRole();
        if (!reservation.getUserId().equals(currentUserId) && !"admin".equals(currentRole)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        if (!"pending".equals(reservation.getStatus()) && !"approved".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }

        // Check cancel time constraint from rule
        venues.lockLabs(reservation.getLabId());
        Long labId = reservation.getLabId();
        User user = userMapper.selectById(reservation.getUserId());
        String userRole = user != null ? user.getRole() : "student";

        ReservationRule rule = ruleService.findMatchingRule(reservation.getEquipmentId(), labId, userRole);
        if (rule != null && rule.getMinCancelHours() > 0) {
            LocalDateTime reservationStart = LocalDateTime.of(
                    reservation.getDate(),
                    LocalTime.parse(reservation.getStartTime(), TIME_FORMATTER));
            long hoursUntil = ChronoUnit.HOURS.between(BusinessTime.now(), reservationStart);
            if (hoursUntil < rule.getMinCancelHours()) {
                throw new BusinessException(ErrorCode.CANCEL_TIMEOUT);
            }
        }

        reservation.setStatus("cancelled");

        // Conditional update: only succeed if status is still pending/approved (race condition protection)
        LambdaUpdateWrapper<Reservation> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Reservation::getId, id);
        updateWrapper.in(Reservation::getStatus, Arrays.asList("pending", "approved"));
        int rows = reservationMapper.update(null, updateWrapper.set(Reservation::getStatus, "cancelled"));
        if (rows == 0) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }

        String operatorName = user != null ? user.getRealName() : "Unknown";
        if (teaching) {
            User admin = userMapper.selectById(currentUserId);
            operatorName = admin == null ? currentUserId.toString() : admin.getRealName();
        }
        orderService.addEvent(reservation.getId(), "cancel", operatorName, teaching ? reason.trim() : "取消预约");
    }

    @Override
    public List<TimeSlotVO> getTimeSlots(Long equipmentId, String date) {
        Equipment equipment = equipmentMapper.selectById(equipmentId);
        if (equipment == null) throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        return venues.slots(equipment.getLabId(), date);
    }

    private Long resolveLab(ReservationDTO.CreateRequest request) {
        if (request.getLabId()!=null) return request.getLabId();
        if (request.getEquipmentId()==null) throw new BusinessException(ErrorCode.BAD_REQUEST);
        Equipment e=equipmentMapper.selectById(request.getEquipmentId());
        if(e==null) throw new BusinessException(ErrorCode.EQUIPMENT_NOT_FOUND);
        if(!"available".equals(e.getStatus())) throw new BusinessException(ErrorCode.EQUIPMENT_UNAVAILABLE);
        return e.getLabId();
    }
    private void applyVenueFields(Reservation r,ReservationDTO.CreateRequest request,User owner) {
        if(r.getSourceType()==null) r.setSourceType(request.getSourceType()!=null?request.getSourceType():
                "student".equals(owner.getRole())?"student":"teacher");
        r.setCourseName(request.getCourseName());r.setCourseTeacher(request.getCourseTeacher());r.setWeekNo(request.getWeekNo());
        r.setAdvisor(trimToNull(request.getAdvisor()));
        r.setEquipmentRequirement(trimToNull(request.getEquipmentRequirement()));
    }

    private void validateApplicantInfo(Reservation reservation, Lab lab) {
        if ("student".equals(reservation.getSourceType())
                && reservation.getEquipmentId() == null
                && (reservation.getAdvisor() == null || reservation.getAdvisor().isEmpty())) {
            throw new BusinessException(ErrorCode.ADVISOR_REQUIRED);
        }
        if (lab != null && lab.getCapacity() != null && lab.getCapacity() > 0
                && reservation.getParticipants() != null
                && reservation.getParticipants() > lab.getCapacity()) {
            throw new BusinessException(ErrorCode.CAPACITY_EXCEEDED);
        }
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void checkTimeSlotConflict(Long labId, String date,
                                        String startTime, String endTime, Long excludeId) {
        LambdaQueryWrapper<Reservation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Reservation::getLabId, labId);
        wrapper.eq(Reservation::getDate, ReservationRules.date(date));
        wrapper.in(Reservation::getStatus, ACTIVE_STATUSES);
        if (excludeId != null) {
            wrapper.ne(Reservation::getId, excludeId);
        }
        // Overlap: existing.start < new.end AND existing.end > new.start
        wrapper.lt(Reservation::getStartTime, endTime);
        wrapper.gt(Reservation::getEndTime, startTime);
        // Pessimistic lock: serialize concurrent conflict checks within the same transaction
        wrapper.last("FOR UPDATE");

        Long count = reservationMapper.selectCount(wrapper);
        if (count > 0) {
            throw new BusinessException(ErrorCode.TIME_SLOT_CONFLICT);
        }
    }

    private User lockUser(Long userId) {
        return userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getId, userId).last("FOR UPDATE"));
    }

    private ReservationVO buildReservationVO(Reservation reservation) {
        return toVOList(Collections.singletonList(reservation)).get(0);
    }

    private List<ReservationVO> toVOList(List<Reservation> reservations) {
        if (reservations == null || reservations.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> userIds = new LinkedHashSet<>();
        Set<Long> equipmentIds = new LinkedHashSet<>();
        for (Reservation r : reservations) {
            if (r.getUserId() != null) userIds.add(r.getUserId());
            if (r.getReviewerId() != null) userIds.add(r.getReviewerId());
            if (r.getEquipmentId() != null) equipmentIds.add(r.getEquipmentId());
        }

        Map<Long, User> userMap = userIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(userIds).stream()
                    .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        Map<Long, Equipment> equipMap = equipmentIds.isEmpty() ? Collections.emptyMap()
                : equipmentMapper.selectBatchIds(equipmentIds).stream()
                    .collect(Collectors.toMap(Equipment::getId, Function.identity(), (a, b) -> a));
        Set<Long> labIds = equipMap.values().stream()
                .map(Equipment::getLabId).filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        reservations.stream().map(Reservation::getLabId).filter(Objects::nonNull).forEach(labIds::add);
        Map<Long, Lab> labMap = labIds.isEmpty() ? Collections.emptyMap()
                : labMapper.selectBatchIds(labIds).stream()
                    .collect(Collectors.toMap(Lab::getId, Function.identity(), (a, b) -> a));

        return reservations.stream().map(r -> toVO(r, userMap, equipMap, labMap)).collect(Collectors.toList());
    }

    private ReservationVO toVO(Reservation reservation, Map<Long, User> userMap,
                               Map<Long, Equipment> equipMap, Map<Long, Lab> labMap) {
        ReservationVO vo = new ReservationVO();
        vo.setId(reservation.getId());
        vo.setUserId(reservation.getUserId());
        vo.setLabId(reservation.getLabId());
        vo.setSourceType(reservation.getSourceType());
        vo.setCourseName(reservation.getCourseName());vo.setCourseTeacher(reservation.getCourseTeacher());vo.setWeekNo(reservation.getWeekNo());
        vo.setEquipmentId(reservation.getEquipmentId());
        vo.setDate(reservation.getDate() != null ? reservation.getDate().toString() : null);
        vo.setStartTime(reservation.getStartTime());
        vo.setEndTime(reservation.getEndTime());
        vo.setPurpose(reservation.getPurpose());
        vo.setParticipants(reservation.getParticipants());
        vo.setRemark(reservation.getRemark());
        vo.setAdvisor(reservation.getAdvisor());
        vo.setEquipmentRequirement(reservation.getEquipmentRequirement());
        vo.setStatus(reservation.getStatus());
        vo.setReviewerId(reservation.getReviewerId());
        vo.setReviewComment(reservation.getReviewComment());
        vo.setCreatedAt(ConvertUtil.formatDateTime(reservation.getCreatedAt()));
        vo.setUpdatedAt(ConvertUtil.formatDateTime(reservation.getUpdatedAt()));

        Lab venue=labMap.get(reservation.getLabId());if(venue!=null) vo.setLabName(venue.getName());
        User user = reservation.getUserId() != null ? userMap.get(reservation.getUserId()) : null;
        if (user != null) {
            vo.setUserName(user.getRealName());
            vo.setApplicantNo(user.getStudentId() != null ? user.getStudentId() : user.getUsername());
            vo.setApplicantGrade(user.getGrade());
            vo.setApplicantRole(user.getRole());
        }

        Equipment equipment = reservation.getEquipmentId() != null ? equipMap.get(reservation.getEquipmentId()) : null;
        if (equipment != null) {
            vo.setEquipmentName(equipment.getName());
            Lab lab = equipment.getLabId() != null ? labMap.get(equipment.getLabId()) : null;
            if (lab != null && vo.getLabName()==null) vo.setLabName(lab.getName());
        }

        User reviewer = reservation.getReviewerId() != null ? userMap.get(reservation.getReviewerId()) : null;
        if (reviewer != null) vo.setReviewerName(reviewer.getRealName());

        return vo;
    }
}
