package com.lab.reservation.service.teaching;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.common.ReservationRules;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.dto.teaching.TeachingDTO;
import com.lab.reservation.entity.Equipment;
import com.lab.reservation.entity.Lab;
import com.lab.reservation.entity.RescheduleRequest;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.teaching.TeachingCourse;
import com.lab.reservation.entity.teaching.TeachingSession;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.RescheduleRequestMapper;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.teaching.TeachingCourseMapper;
import com.lab.reservation.mapper.teaching.TeachingSessionMapper;
import com.lab.reservation.security.SecurityUtil;
import com.lab.reservation.service.RescheduleService;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.service.VenueService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.ReservationVO;
import com.lab.reservation.vo.teaching.TeachingCourseVO;
import com.lab.reservation.vo.teaching.AvailableTeachingLab;
import com.lab.reservation.vo.teaching.TeachingSessionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 组员2 教学排课业务实现。
 * 场地占用、冲突锁、取消时限与改期审批全部复用共享服务，不维护第二套可写占用状态。
 */
@Service
@RequiredArgsConstructor
public class TeachingServiceImpl implements TeachingService {

    private static final String ACTIVE = "active";
    private static final String INACTIVE = "inactive";
    private static final int MAX_BATCH_SIZE = 16;

    private final TeachingCourseMapper courseMapper;
    private final TeachingSessionMapper sessionMapper;
    private final ReservationMapper reservationMapper;
    private final RescheduleRequestMapper rescheduleMapper;
    private final UserMapper userMapper;
    private final LabMapper labMapper;
    private final EquipmentMapper equipmentMapper;
    private final ReservationService reservationService;
    private final RescheduleService rescheduleService;
    private final VenueService venueService;

    @Override
    @Transactional
    public TeachingCourseVO createCourse(TeachingDTO.CourseCreate request) {
        requireTeacherOrAdmin();
        String code = requireTrimmed(request.getCourseCode(), 50);
        String name = requireTrimmed(request.getCourseName(), 100);
        String semester = requireTrimmed(request.getSemester(), 30);
        String remark = trimToNull(request.getRemark(), 500);

        User teacher = resolveTargetTeacher(request.getTeacherId());
        assertUniqueCourseCode(code, null);

        TeachingCourse course = new TeachingCourse();
        course.setCourseCode(code);
        course.setCourseName(name);
        course.setTeacherId(teacher.getId());
        course.setSemester(semester);
        course.setStatus(ACTIVE);
        course.setRemark(remark);
        course.setCreatedBy(SecurityUtil.getCurrentUserId());
        try {
            courseMapper.insert(course);
        } catch (DuplicateKeyException e) {
            throw TeachingErrors.courseCodeDuplicated();
        }
        return assembleCourse(course);
    }

    @Override
    @Transactional
    public TeachingCourseVO updateCourse(Long courseId, TeachingDTO.CourseUpdate request) {
        requireTeacherOrAdmin();
        TeachingCourse course = lockCourse(courseId);
        assertCourseAccess(course);

        String code = requireTrimmed(request.getCourseCode(), 50);
        String name = requireTrimmed(request.getCourseName(), 100);
        String semester = requireTrimmed(request.getSemester(), 30);
        String remark = trimToNull(request.getRemark(), 500);

        Long requestedTeacherId = request.getTeacherId() != null ? request.getTeacherId() : course.getTeacherId();
        User teacher = resolveTargetTeacher(requestedTeacherId);
        if (!Objects.equals(teacher.getId(), course.getTeacherId())) {
            if (hasActiveSessions(course.getId())) {
                throw TeachingErrors.courseHasActiveSessions();
            }
            Long existingSessions = sessionMapper.selectCount(new LambdaQueryWrapper<TeachingSession>()
                    .eq(TeachingSession::getCourseId, course.getId()));
            if (existingSessions != null && existingSessions > 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "已存在历史课次的课程不可变更授课教师");
            }
        }
        assertUniqueCourseCode(code, course.getId());

        try {
            courseMapper.update(null, new LambdaUpdateWrapper<TeachingCourse>()
                    .eq(TeachingCourse::getId, course.getId())
                    .set(TeachingCourse::getCourseCode, code)
                    .set(TeachingCourse::getCourseName, name)
                    .set(TeachingCourse::getTeacherId, teacher.getId())
                    .set(TeachingCourse::getSemester, semester)
                    .set(TeachingCourse::getRemark, remark));
        } catch (DuplicateKeyException e) {
            throw TeachingErrors.courseCodeDuplicated();
        }

        course.setCourseCode(code);
        course.setCourseName(name);
        course.setTeacherId(teacher.getId());
        course.setSemester(semester);
        course.setRemark(remark);
        return assembleCourse(course);
    }

    @Override
    @Transactional
    public TeachingCourseVO deactivateCourse(Long courseId) {
        requireTeacherOrAdmin();
        TeachingCourse course = lockCourse(courseId);
        assertCourseAccess(course);

        if (hasActiveSessions(course.getId())) {
            throw TeachingErrors.courseHasActiveSessions();
        }
        if (!INACTIVE.equals(course.getStatus())) {
            courseMapper.update(null, new LambdaUpdateWrapper<TeachingCourse>()
                    .eq(TeachingCourse::getId, course.getId())
                    .set(TeachingCourse::getStatus, INACTIVE));
            course.setStatus(INACTIVE);
        }
        return assembleCourse(course);
    }

    @Override
    @Transactional
    public TeachingCourseVO activateCourse(Long courseId) {
        requireTeacherOrAdmin();
        TeachingCourse course = lockCourse(courseId);
        assertCourseAccess(course);
        requireActiveTeacher(course.getTeacherId());

        if (!ACTIVE.equals(course.getStatus())) {
            courseMapper.update(null, new LambdaUpdateWrapper<TeachingCourse>()
                    .eq(TeachingCourse::getId, course.getId())
                    .set(TeachingCourse::getStatus, ACTIVE));
            course.setStatus(ACTIVE);
        }
        return assembleCourse(course);
    }

    @Override
    public TeachingCourseVO getCourse(Long courseId) {
        requireTeacherOrAdmin();
        TeachingCourse course = courseMapper.selectById(courseId);
        if (course == null) {
            throw TeachingErrors.courseNotFound();
        }
        assertCourseAccess(course);
        return assembleCourse(course);
    }

    @Override
    public PageResult<TeachingCourseVO> listCourses(TeachingDTO.CourseQuery query) {
        requireTeacherOrAdmin();
        int page = Math.max(query.getPage(), 1);
        int size = Math.min(Math.max(query.getSize(), 1), 100);

        LambdaQueryWrapper<TeachingCourse> wrapper = new LambdaQueryWrapper<>();
        String role = SecurityUtil.getCurrentRole();
        Long currentUserId = SecurityUtil.getCurrentUserId();
        if (!"admin".equals(role)) {
            if (query.getTeacherId() != null && !Objects.equals(query.getTeacherId(), currentUserId)) {
                throw TeachingErrors.permissionDenied();
            }
            wrapper.eq(TeachingCourse::getTeacherId, currentUserId);
        } else if (query.getTeacherId() != null) {
            wrapper.eq(TeachingCourse::getTeacherId, query.getTeacherId());
        }

        if (notBlank(query.getSemester())) {
            wrapper.eq(TeachingCourse::getSemester, query.getSemester().trim());
        }
        if (notBlank(query.getStatus())) {
            String st = query.getStatus().trim();
            if (!List.of(ACTIVE, INACTIVE).contains(st)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST);
            }
            wrapper.eq(TeachingCourse::getStatus, st);
        }
        if (notBlank(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(TeachingCourse::getCourseCode, kw)
                    .or().like(TeachingCourse::getCourseName, kw));
        }
        wrapper.orderByDesc(TeachingCourse::getCreatedAt).orderByDesc(TeachingCourse::getId);

        Page<TeachingCourse> result = courseMapper.selectPage(new Page<>(page, size), wrapper);
        return new PageResult<>(toCourseVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize(), result.getPages());
    }

    @Override
    @Transactional
    public TeachingSessionVO createSession(Long courseId, TeachingDTO.SessionCreate request) {
        requireTeacherOrAdmin();
        TeachingCourse course = lockCourse(courseId);
        assertCourseAccess(course);
        if (!ACTIVE.equals(course.getStatus())) {
            throw TeachingErrors.batchInvalid("课程已停用，无法新增排课");
        }
        User teacher = requireActiveTeacher(course.getTeacherId());
        validateSingleSessionInput(request);

        TeachingSession session = insertScheduledSession(course, teacher, request, null);
        return toSessionVOList(Collections.singletonList(session)).get(0);
    }

    @Override
    @Transactional
    public List<TeachingSessionVO> createSessionBatch(Long courseId, TeachingDTO.SessionBatchCreate request) {
        requireTeacherOrAdmin();
        TeachingCourse course = lockCourse(courseId);
        assertCourseAccess(course);
        if (!ACTIVE.equals(course.getStatus())) {
            throw TeachingErrors.batchInvalid("课程已停用，无法批量排课");
        }
        User teacher = requireActiveTeacher(course.getTeacherId());

        if (request == null || request.getSessions() == null
                || request.getSessions().isEmpty() || request.getSessions().size() > MAX_BATCH_SIZE) {
            throw TeachingErrors.batchInvalid("批量排课课次数量必须在1到16之间");
        }

        List<TeachingDTO.SessionCreate> items = request.getSessions();
        validateBatchItems(items);

        Long[] distinctLabs = items.stream()
                .map(TeachingDTO.SessionCreate::getLabId)
                .distinct()
                .sorted()
                .toArray(Long[]::new);
        venueService.lockLabs(distinctLabs);

        String batchNo = "TB-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        List<TeachingSession> createdSessions = new ArrayList<>(items.size());
        for (TeachingDTO.SessionCreate item : items) {
            createdSessions.add(insertScheduledSession(course, teacher, item, batchNo));
        }
        return toSessionVOList(createdSessions);
    }

    @Override
    public PageResult<TeachingSessionVO> listSessions(TeachingDTO.SessionQuery query) {
        requireTeacherOrAdmin();
        int page = Math.max(query.getPage(), 1);
        int size = Math.min(Math.max(query.getSize(), 1), 100);

        String role = SecurityUtil.getCurrentRole();
        Long currentUserId = SecurityUtil.getCurrentUserId();

        LocalDate fromDate = notBlank(query.getDateFrom()) ? ReservationRules.date(query.getDateFrom().trim()) : null;
        LocalDate toDate = notBlank(query.getDateTo()) ? ReservationRules.date(query.getDateTo().trim()) : null;
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }

        Set<Long> allowedCourseIds = null;
        if (query.getCourseId() != null) {
            TeachingCourse targetCourse = courseMapper.selectById(query.getCourseId());
            if (targetCourse == null) {
                throw TeachingErrors.courseNotFound();
            }
            assertCourseAccess(targetCourse);
            if (notBlank(query.getSemester()) && !query.getSemester().trim().equals(targetCourse.getSemester())) {
                return emptyPage(page, size);
            }
            allowedCourseIds = Collections.singleton(targetCourse.getId());
        } else if (!"admin".equals(role) || notBlank(query.getSemester())) {
            LambdaQueryWrapper<TeachingCourse> courseWrapper = new LambdaQueryWrapper<>();
            if (!"admin".equals(role)) {
                courseWrapper.eq(TeachingCourse::getTeacherId, currentUserId);
            }
            if (notBlank(query.getSemester())) {
                courseWrapper.eq(TeachingCourse::getSemester, query.getSemester().trim());
            }
            List<TeachingCourse> matchedCourses = courseMapper.selectList(courseWrapper);
            if (matchedCourses.isEmpty()) {
                return emptyPage(page, size);
            }
            allowedCourseIds = matchedCourses.stream().map(TeachingCourse::getId).collect(Collectors.toSet());
        }

        Set<Long> filteredReservationIds = null;
        if (fromDate != null || toDate != null || notBlank(query.getStatus())) {
            LambdaQueryWrapper<Reservation> resWrapper = new LambdaQueryWrapper<>();
            resWrapper.eq(Reservation::getSourceType, "teaching");
            if (!"admin".equals(role)) {
                resWrapper.eq(Reservation::getUserId, currentUserId);
            }
            if (fromDate != null) {
                resWrapper.ge(Reservation::getDate, fromDate);
            }
            if (toDate != null) {
                resWrapper.le(Reservation::getDate, toDate);
            }
            if (notBlank(query.getStatus())) {
                resWrapper.eq(Reservation::getStatus, query.getStatus().trim());
            }
            List<Reservation> matchedReservations = reservationMapper.selectList(resWrapper);
            if (matchedReservations.isEmpty()) {
                return emptyPage(page, size);
            }
            filteredReservationIds = matchedReservations.stream().map(Reservation::getId).collect(Collectors.toSet());
        }

        LambdaQueryWrapper<TeachingSession> sessionWrapper = new LambdaQueryWrapper<>();
        if (allowedCourseIds != null) {
            sessionWrapper.in(TeachingSession::getCourseId, allowedCourseIds);
        }
        if (query.getWeekNo() != null) {
            if (query.getWeekNo() < 1) {
                throw new BusinessException(ErrorCode.BAD_REQUEST);
            }
            sessionWrapper.eq(TeachingSession::getWeekNo, query.getWeekNo());
        }
        if (filteredReservationIds != null) {
            sessionWrapper.in(TeachingSession::getReservationId, filteredReservationIds);
        }
        sessionWrapper.orderByAsc(TeachingSession::getWeekNo).orderByAsc(TeachingSession::getId);

        Page<TeachingSession> result = sessionMapper.selectPage(new Page<>(page, size), sessionWrapper);
        return new PageResult<>(toSessionVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize(), result.getPages());
    }

    @Override
    public TeachingSessionVO getSession(Long sessionId) {
        requireTeacherOrAdmin();
        TeachingSession session = requireSession(sessionId);
        TeachingCourse course = requireCourse(session.getCourseId());
        assertCourseAccess(course);
        return toSessionVOList(Collections.singletonList(session)).get(0);
    }

    @Override
    @Transactional
    public RescheduleRequest submitReschedule(Long sessionId, RescheduleDTO.Create request) {
        requireTeacherOrAdmin();
        TeachingSession session = requireSession(sessionId);
        TeachingCourse course = lockCourse(session.getCourseId());
        assertCourseAccess(course);
        return rescheduleService.submit(session.getReservationId(), request);
    }

    @Override
    public List<AvailableTeachingLab> availableLabs(Long sessionId, String date, String startTime, String endTime) {
        TeachingSessionVO session = getSession(sessionId);
        LocalDate day = ReservationRules.date(date);
        ReservationRules.interval(startTime, endTime);
        if (!day.atTime(ReservationRules.time(startTime)).isAfter(com.lab.reservation.common.BusinessTime.now()))
            return Collections.emptyList();
        return labMapper.availableForTeaching(session.getReservationId(),
                session.getParticipants() == null ? 0 : session.getParticipants(), day, startTime, endTime);
    }

    @Override
    @Transactional
    public void cancelSession(Long sessionId, String reason) {
        if (!"admin".equals(SecurityUtil.getCurrentRole())) throw TeachingErrors.permissionDenied();
        TeachingSession session = requireSession(sessionId);
        TeachingCourse course = lockCourse(session.getCourseId());
        assertCourseAccess(course);
        reservationService.cancelReservation(session.getReservationId(), SecurityUtil.getCurrentUserId(), reason);
    }

    private TeachingSession insertScheduledSession(TeachingCourse course, User teacher,
                                                   TeachingDTO.SessionCreate item, String batchNo) {
        ReservationDTO.CreateRequest req = new ReservationDTO.CreateRequest();
        req.setLabId(item.getLabId());
        req.setEquipmentId(item.getEquipmentId());
        req.setSourceType("teaching");
        req.setCourseName(course.getCourseName());
        req.setCourseTeacher(teacher.getRealName());
        req.setWeekNo(item.getWeekNo());
        req.setDate(item.getDate().trim());
        req.setStartTime(item.getStartTime().trim());
        req.setEndTime(item.getEndTime().trim());
        req.setParticipants(item.getParticipants() != null ? item.getParticipants() : 1);
        req.setPurpose(notBlank(item.getPurpose())
                ? item.getPurpose().trim()
                : "教学排课：" + course.getCourseName() + "（第" + item.getWeekNo() + "周）");
        req.setRemark(trimToNull(item.getRemark(), 500));

        ReservationVO created = reservationService.createReservation(course.getTeacherId(), req);

        TeachingSession session = new TeachingSession();
        session.setCourseId(course.getId());
        session.setReservationId(created.getId());
        session.setWeekNo(item.getWeekNo());
        session.setBatchNo(batchNo);
        try {
            sessionMapper.insert(session);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.RESERVATION_PROCESSED);
        }
        return session;
    }

    private void validateSingleSessionInput(TeachingDTO.SessionCreate item) {
        if (item == null || item.getLabId() == null || item.getLabId() < 1
                || item.getWeekNo() == null || item.getWeekNo() < 1 || item.getWeekNo() > 60
                || !notBlank(item.getDate()) || !notBlank(item.getStartTime()) || !notBlank(item.getEndTime())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        if (item.getEquipmentId() != null && item.getEquipmentId() < 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        if (item.getParticipants() != null && item.getParticipants() < 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        ReservationRules.date(item.getDate().trim());
        ReservationRules.interval(item.getStartTime().trim(), item.getEndTime().trim());
    }

    private void validateBatchItems(List<TeachingDTO.SessionCreate> items) {
        Set<Integer> seenWeeks = new HashSet<>();
        Set<LocalDate> seenDates = new HashSet<>();
        List<LocalDate> dates = new ArrayList<>(items.size());
        List<LocalTime> starts = new ArrayList<>(items.size());
        List<LocalTime> ends = new ArrayList<>(items.size());

        for (TeachingDTO.SessionCreate item : items) {
            if (item == null || item.getLabId() == null || item.getLabId() < 1
                    || item.getWeekNo() == null || item.getWeekNo() < 1 || item.getWeekNo() > 60
                    || !notBlank(item.getDate()) || !notBlank(item.getStartTime()) || !notBlank(item.getEndTime())) {
                throw TeachingErrors.batchInvalid("批次课次缺少有效场地、日期、时段或周次");
            }
            if (item.getEquipmentId() != null && item.getEquipmentId() < 1) {
                throw TeachingErrors.batchInvalid("批次课次设备ID无效");
            }
            if (item.getParticipants() != null && item.getParticipants() < 1) {
                throw TeachingErrors.batchInvalid("批次课次人数必须为正整数");
            }
            if ((item.getPurpose() != null && item.getPurpose().length() > 500)
                    || (item.getRemark() != null && item.getRemark().length() > 500)) {
                throw TeachingErrors.batchInvalid("批次课次文本长度超出限制");
            }

            LocalDate date;
            LocalTime start;
            LocalTime end;
            try {
                date = ReservationRules.date(item.getDate().trim());
                ReservationRules.interval(item.getStartTime().trim(), item.getEndTime().trim());
                start = ReservationRules.time(item.getStartTime().trim());
                end = ReservationRules.time(item.getEndTime().trim());
            } catch (BusinessException ex) {
                throw TeachingErrors.batchInvalid("批次课次日期或时段不合法");
            }

            if (!seenWeeks.add(item.getWeekNo())) {
                throw TeachingErrors.batchInvalid("批次内存在重复教学周次：" + item.getWeekNo());
            }
            for (int i = 0; i < dates.size(); i++) {
                if (dates.get(i).equals(date) && start.isBefore(ends.get(i)) && end.isAfter(starts.get(i))) {
                    throw TeachingErrors.batchInvalid("批次内存在同日重叠时段：" + date);
                }
            }
            if (!seenDates.add(date)) {
                throw TeachingErrors.batchInvalid("批次内存在重复日期：" + date);
            }
            dates.add(date);
            starts.add(start);
            ends.add(end);
        }
    }

    private boolean hasActiveSessions(Long courseId) {
        List<TeachingSession> sessions = sessionMapper.selectList(new LambdaQueryWrapper<TeachingSession>()
                .eq(TeachingSession::getCourseId, courseId));
        if (sessions.isEmpty()) {
            return false;
        }
        Set<Long> reservationIds = sessions.stream()
                .map(TeachingSession::getReservationId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (reservationIds.isEmpty()) {
            return false;
        }
        Long activeCount = reservationMapper.selectCount(new LambdaQueryWrapper<Reservation>()
                .in(Reservation::getId, reservationIds)
                .in(Reservation::getStatus, ReservationRules.ACTIVE_STATUSES));
        return activeCount != null && activeCount > 0;
    }

    private void requireTeacherOrAdmin() {
        String role = SecurityUtil.getCurrentRole();
        if (!"admin".equals(role) && !"teacher".equals(role)) {
            throw TeachingErrors.permissionDenied();
        }
    }

    private void assertCourseAccess(TeachingCourse course) {
        String role = SecurityUtil.getCurrentRole();
        if (!"admin".equals(role) && !Objects.equals(course.getTeacherId(), SecurityUtil.getCurrentUserId())) {
            throw TeachingErrors.permissionDenied();
        }
    }

    private User resolveTargetTeacher(Long requestedTeacherId) {
        String role = SecurityUtil.getCurrentRole();
        Long currentUserId = SecurityUtil.getCurrentUserId();
        Long targetId;
        if ("teacher".equals(role)) {
            if (requestedTeacherId != null && !Objects.equals(requestedTeacherId, currentUserId)) {
                throw TeachingErrors.permissionDenied("普通教师不能替其他教师创建或维护课程");
            }
            targetId = currentUserId;
        } else {
            if (requestedTeacherId == null || requestedTeacherId < 1) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "管理员必须指定授课教师ID");
            }
            targetId = requestedTeacherId;
        }
        return requireActiveTeacher(targetId);
    }

    private User requireActiveTeacher(Long teacherId) {
        User teacher = userMapper.selectById(teacherId);
        if (teacher == null || !"teacher".equals(teacher.getRole()) || !"active".equals(teacher.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "指定的授课教师不存在或非有效教师账号");
        }
        return teacher;
    }

    private TeachingCourse requireCourse(Long courseId) {
        TeachingCourse course = courseMapper.selectById(courseId);
        if (course == null) {
            throw TeachingErrors.courseNotFound();
        }
        return course;
    }

    private TeachingCourse lockCourse(Long courseId) {
        TeachingCourse course = courseMapper.selectOne(new LambdaQueryWrapper<TeachingCourse>()
                .eq(TeachingCourse::getId, courseId).last("FOR UPDATE"));
        if (course == null) {
            throw TeachingErrors.courseNotFound();
        }
        return course;
    }

    private TeachingSession requireSession(Long sessionId) {
        TeachingSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return session;
    }

    private void assertUniqueCourseCode(String code, Long excludeId) {
        LambdaQueryWrapper<TeachingCourse> wrapper = new LambdaQueryWrapper<TeachingCourse>()
                .eq(TeachingCourse::getCourseCode, code);
        if (excludeId != null) {
            wrapper.ne(TeachingCourse::getId, excludeId);
        }
        Long count = courseMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw TeachingErrors.courseCodeDuplicated();
        }
    }

    private TeachingCourseVO assembleCourse(TeachingCourse course) {
        return toCourseVOList(Collections.singletonList(course)).get(0);
    }

    private List<TeachingCourseVO> toCourseVOList(List<TeachingCourse> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> teacherIds = list.stream()
                .map(TeachingCourse::getTeacherId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, User> teacherMap = teacherIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(teacherIds).stream()
                    .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));

        Set<Long> courseIds = list.stream().map(TeachingCourse::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        List<TeachingSession> allSessions = courseIds.isEmpty() ? Collections.emptyList()
                : sessionMapper.selectList(new LambdaQueryWrapper<TeachingSession>().in(TeachingSession::getCourseId, courseIds));

        Set<Long> reservationIds = allSessions.stream()
                .map(TeachingSession::getReservationId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Reservation> resMap = reservationIds.isEmpty() ? Collections.emptyMap()
                : reservationMapper.selectBatchIds(reservationIds).stream()
                    .collect(Collectors.toMap(Reservation::getId, Function.identity(), (a, b) -> a));

        Map<Long, Long> totalCounts = new HashMap<>();
        Map<Long, Long> activeCounts = new HashMap<>();
        for (TeachingSession s : allSessions) {
            totalCounts.merge(s.getCourseId(), 1L, Long::sum);
            Reservation r = resMap.get(s.getReservationId());
            if (r != null && ReservationRules.ACTIVE_STATUSES.contains(r.getStatus())) {
                activeCounts.merge(s.getCourseId(), 1L, Long::sum);
            }
        }

        return list.stream().map(course -> {
            TeachingCourseVO vo = new TeachingCourseVO();
            vo.setId(course.getId());
            vo.setCourseCode(course.getCourseCode());
            vo.setCourseName(course.getCourseName());
            vo.setTeacherId(course.getTeacherId());
            User teacher = teacherMap.get(course.getTeacherId());
            vo.setTeacherName(teacher != null ? teacher.getRealName() : null);
            vo.setSemester(course.getSemester());
            vo.setStatus(course.getStatus());
            vo.setRemark(course.getRemark());
            vo.setSessionCount(totalCounts.getOrDefault(course.getId(), 0L));
            vo.setActiveSessionCount(activeCounts.getOrDefault(course.getId(), 0L));
            vo.setCreatedBy(course.getCreatedBy());
            vo.setCreatedAt(ConvertUtil.formatDateTime(course.getCreatedAt()));
            vo.setUpdatedAt(ConvertUtil.formatDateTime(course.getUpdatedAt()));
            return vo;
        }).collect(Collectors.toList());
    }

    private List<TeachingSessionVO> toSessionVOList(List<TeachingSession> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> courseIds = new LinkedHashSet<>();
        Set<Long> reservationIds = new LinkedHashSet<>();
        for (TeachingSession s : list) {
            if (s.getCourseId() != null) courseIds.add(s.getCourseId());
            if (s.getReservationId() != null) reservationIds.add(s.getReservationId());
        }

        Map<Long, TeachingCourse> courseMap = courseIds.isEmpty() ? Collections.emptyMap()
                : courseMapper.selectBatchIds(courseIds).stream()
                    .collect(Collectors.toMap(TeachingCourse::getId, Function.identity(), (a, b) -> a));
        Set<Long> teacherIds = courseMap.values().stream()
                .map(TeachingCourse::getTeacherId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> teacherMap = teacherIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(teacherIds).stream()
                    .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));

        Map<Long, Reservation> resMap = reservationIds.isEmpty() ? Collections.emptyMap()
                : reservationMapper.selectBatchIds(reservationIds).stream()
                    .collect(Collectors.toMap(Reservation::getId, Function.identity(), (a, b) -> a));

        Set<Long> labIds = new LinkedHashSet<>();
        Set<Long> equipmentIds = new LinkedHashSet<>();
        for (Reservation r : resMap.values()) {
            if (r.getLabId() != null) labIds.add(r.getLabId());
            if (r.getEquipmentId() != null) equipmentIds.add(r.getEquipmentId());
        }
        Map<Long, Lab> labMap = labIds.isEmpty() ? Collections.emptyMap()
                : labMapper.selectBatchIds(labIds).stream()
                    .collect(Collectors.toMap(Lab::getId, Function.identity(), (a, b) -> a));
        Map<Long, Equipment> equipMap = equipmentIds.isEmpty() ? Collections.emptyMap()
                : equipmentMapper.selectBatchIds(equipmentIds).stream()
                    .collect(Collectors.toMap(Equipment::getId, Function.identity(), (a, b) -> a));

        Map<Long, String> pendingRescheduleMap = new HashMap<>();
        if (!reservationIds.isEmpty()) {
            List<RescheduleRequest> pendingList = rescheduleMapper.selectList(
                    new LambdaQueryWrapper<RescheduleRequest>()
                            .in(RescheduleRequest::getReservationId, reservationIds)
                            .eq(RescheduleRequest::getStatus, "pending"));
            for (RescheduleRequest rr : pendingList) {
                pendingRescheduleMap.put(rr.getReservationId(), rr.getStatus());
            }
        }

        return list.stream().map(session -> {
            TeachingSessionVO vo = new TeachingSessionVO();
            vo.setId(session.getId());
            vo.setCourseId(session.getCourseId());
            vo.setWeekNo(session.getWeekNo());
            vo.setBatchNo(session.getBatchNo());
            vo.setReservationId(session.getReservationId());
            vo.setCreatedAt(ConvertUtil.formatDateTime(session.getCreatedAt()));

            TeachingCourse course = courseMap.get(session.getCourseId());
            if (course != null) {
                vo.setCourseCode(course.getCourseCode());
                vo.setCourseName(course.getCourseName());
                vo.setSemester(course.getSemester());
                vo.setTeacherId(course.getTeacherId());
                User teacher = teacherMap.get(course.getTeacherId());
                vo.setTeacherName(teacher != null ? teacher.getRealName() : null);
            }

            Reservation r = resMap.get(session.getReservationId());
            if (r != null) {
                vo.setLabId(r.getLabId());
                Lab lab = labMap.get(r.getLabId());
                if (lab != null) vo.setLabName(lab.getName());
                vo.setEquipmentId(r.getEquipmentId());
                Equipment eq = r.getEquipmentId() != null ? equipMap.get(r.getEquipmentId()) : null;
                if (eq != null) vo.setEquipmentName(eq.getName());
                vo.setDate(r.getDate() != null ? r.getDate().toString() : null);
                vo.setStartTime(r.getStartTime());
                vo.setEndTime(r.getEndTime());
                vo.setPurpose(r.getPurpose());
                vo.setParticipants(r.getParticipants());
                vo.setRemark(r.getRemark());
                vo.setReservationStatus(r.getStatus());
                vo.setRescheduleStatus(pendingRescheduleMap.get(r.getId()));
            }
            return vo;
        }).collect(Collectors.toList());
    }

    private static <T> PageResult<T> emptyPage(int page, int size) {
        return new PageResult<>(Collections.emptyList(), 0, page, size, 0);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static String requireTrimmed(String value, int maxLen) {
        if (value == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.length() > maxLen) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        return trimmed;
    }

    private static String trimToNull(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLen) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        return trimmed.isEmpty() ? null : trimmed;
    }
}
