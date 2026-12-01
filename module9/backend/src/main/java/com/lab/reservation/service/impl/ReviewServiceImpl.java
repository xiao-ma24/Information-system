package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ReservationRules;
import com.lab.reservation.service.RuleService;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.ReviewDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.service.OrderService;
import com.lab.reservation.service.ReviewService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.ReservationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReservationMapper reservationMapper;
    private final UserMapper userMapper;
    private final EquipmentMapper equipmentMapper;
    private final LabMapper labMapper;
    private final OrderService orderService;
    private final RuleService ruleService;
    private final com.lab.reservation.service.VenueService venues;

    @Override
    public PageResult<ReservationVO> getPendingReviews(int page, int size) {
        Page<Reservation> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Reservation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Reservation::getStatus, "pending");
        wrapper.orderByAsc(Reservation::getCreatedAt);

        Page<Reservation> result = reservationMapper.selectPage(pageParam, wrapper);
        List<ReservationVO> records = toVOList(result.getRecords());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    @Override
    public PageResult<ReservationVO> getReviewedList(int page, int size) {
        Page<Reservation> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Reservation> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(Reservation::getStatus, Arrays.asList("approved", "rejected"));
        wrapper.orderByDesc(Reservation::getUpdatedAt);

        Page<Reservation> result = reservationMapper.selectPage(pageParam, wrapper);
        List<ReservationVO> records = toVOList(result.getRecords());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    @Override
    @Transactional
    public void submitReview(Long reviewerId, ReviewDTO.ReviewRequest request) {
        Reservation reservation = reservationMapper.selectById(request.getReservationId());
        if (reservation == null || !"pending".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }

        User ownerLock = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getId, reservation.getUserId()).last("FOR UPDATE"));
        if (ownerLock == null) throw new BusinessException(ErrorCode.NOT_FOUND);
        User reviewer = userMapper.selectById(reviewerId);
        String reviewerName = reviewer != null ? reviewer.getRealName() : "Admin";

        String action = request.getAction();
        reservation.setReviewerId(reviewerId);
        reservation.setReviewComment(request.getComment());

        switch (action) {
            case "approve":
                venues.lockLabs(reservation.getLabId());
                Reservation current = lockPending(request.getReservationId());
                if (!java.util.Objects.equals(current.getLabId(), reservation.getLabId()))
                    throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
                reservation = current;
                reservation.setReviewerId(reviewerId);
                reservation.setReviewComment(request.getComment());
                validateApproval(reservation,ownerLock);
                reservation.setStatus("approved");
                conditionalUpdatePending(reservation);
                orderService.addEvent(reservation.getId(), "approve", reviewerName,
                        request.getComment() != null ? request.getComment() : "审核通过");
                break;

            case "reject":
                reservation.setStatus("rejected");
                conditionalUpdatePending(reservation);
                orderService.addEvent(reservation.getId(), "reject", reviewerName,
                        request.getComment() != null ? request.getComment() : "审核拒绝");
                break;

            case "modify":
                venues.lockLabs(reservation.getLabId());
                Reservation modifiedCurrent = lockPending(request.getReservationId());
                if (!java.util.Objects.equals(modifiedCurrent.getLabId(), reservation.getLabId()))
                    throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
                reservation = modifiedCurrent;
                if (request.getModifiedStartTime() != null) {
                    reservation.setStartTime(request.getModifiedStartTime());
                }
                if (request.getModifiedEndTime() != null) {
                    reservation.setEndTime(request.getModifiedEndTime());
                }
                ReservationRules.interval(reservation.getStartTime(), reservation.getEndTime());
                // Check time slot conflict for modified times (with pessimistic lock)
                checkTimeSlotConflict(reservation.getLabId(),
                        reservation.getDate().toString(),
                        reservation.getStartTime(), reservation.getEndTime(),
                        reservation.getId());
                reservation.setReviewerId(reviewerId);
                reservation.setReviewComment(request.getComment());
                validateApproval(reservation,ownerLock);
                reservation.setStatus("approved");
                conditionalUpdatePending(reservation);
                orderService.addEvent(reservation.getId(), "modify", reviewerName,
                        request.getComment() != null ? request.getComment() : "审核通过(已调整时间)");
                break;

            default:
                throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
    }

    /**
     * Conditional update: only succeed if reservation status is still 'pending'.
     * Prevents race condition where two reviewers process the same reservation concurrently.
     */
    private Reservation lockPending(Long id) {
        Reservation current = reservationMapper.selectOne(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getId, id).last("FOR UPDATE"));
        if (current == null || !"pending".equals(current.getStatus()))
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        return current;
    }

    private void validateApproval(Reservation reservation,User owner) {
        if (owner == null) throw new BusinessException(ErrorCode.NOT_FOUND);
        venues.validate(owner,reservation);
        ReservationRule rule = ruleService.findMatchingRule(reservation.getEquipmentId(), reservation.getLabId(), owner.getRole());
        long count = rule == null ? 0 : reservationMapper.selectCount(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, owner.getId()).in(Reservation::getStatus, ACTIVE_STATUSES)
                .ne(Reservation::getId, reservation.getId()));
        ReservationRules.limits(rule, owner.getCreditScore(), count, reservation.getDate().toString(),
                reservation.getStartTime(), reservation.getEndTime());
    }

    private void conditionalUpdatePending(Reservation reservation) {
        LambdaUpdateWrapper<Reservation> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Reservation::getId, reservation.getId());
        updateWrapper.eq(Reservation::getStatus, "pending");
        int rows;
        try {
            updateWrapper.set(Reservation::getStatus, reservation.getStatus())
                    .set(Reservation::getReviewerId, reservation.getReviewerId())
                    .set(Reservation::getReviewComment, reservation.getReviewComment());
            if ("approved".equals(reservation.getStatus())) {
                updateWrapper.set(Reservation::getStartTime, reservation.getStartTime())
                        .set(Reservation::getEndTime, reservation.getEndTime());
            }
            rows = reservationMapper.update(null, updateWrapper);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.TIME_SLOT_CONFLICT);
        }
        if (rows == 0) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }
    }

    private static final List<String> ACTIVE_STATUSES = ReservationRules.ACTIVE_STATUSES;

    private void checkTimeSlotConflict(Long labId, String date,
                                        String startTime, String endTime, Long excludeId) {
        LambdaQueryWrapper<Reservation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Reservation::getLabId, labId);
        wrapper.eq(Reservation::getDate, LocalDate.parse(date));
        wrapper.in(Reservation::getStatus, ACTIVE_STATUSES);
        if (excludeId != null) {
            wrapper.ne(Reservation::getId, excludeId);
        }
        wrapper.lt(Reservation::getStartTime, endTime);
        wrapper.gt(Reservation::getEndTime, startTime);
        wrapper.last("FOR UPDATE");

        Long count = reservationMapper.selectCount(wrapper);
        if (count > 0) {
            throw new BusinessException(ErrorCode.TIME_SLOT_CONFLICT);
        }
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
        vo.setLabId(reservation.getLabId());vo.setSourceType(reservation.getSourceType());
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
