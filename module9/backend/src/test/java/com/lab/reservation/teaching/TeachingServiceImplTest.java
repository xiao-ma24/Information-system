package com.lab.reservation.teaching;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.TestTables;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.BusinessTime;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.dto.teaching.TeachingDTO;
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
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.RescheduleService;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.service.VenueService;
import com.lab.reservation.service.teaching.TeachingErrors;
import com.lab.reservation.service.teaching.TeachingServiceImpl;
import com.lab.reservation.vo.ReservationVO;
import com.lab.reservation.vo.teaching.TeachingCourseVO;
import com.lab.reservation.vo.teaching.TeachingSessionVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TeachingServiceImpl unit tests")
class TeachingServiceImplTest {

    @Mock private TeachingCourseMapper courseMapper;
    @Mock private TeachingSessionMapper sessionMapper;
    @Mock private ReservationMapper reservationMapper;
    @Mock private RescheduleRequestMapper rescheduleMapper;
    @Mock private UserMapper userMapper;
    @Mock private LabMapper labMapper;
    @Mock private EquipmentMapper equipmentMapper;
    @Mock private ReservationService reservationService;
    @Mock private RescheduleService rescheduleService;
    @Mock private VenueService venueService;

    private TeachingServiceImpl teachingService;

    @BeforeAll
    static void initTables() {
        TestTables.init();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "teaching-test");
        TableInfoHelper.initTableInfo(assistant, TeachingCourse.class);
        TableInfoHelper.initTableInfo(assistant, TeachingSession.class);
    }

    @BeforeEach
    void setUp() {
        teachingService = new TeachingServiceImpl(
                courseMapper, sessionMapper, reservationMapper, rescheduleMapper,
                userMapper, labMapper, equipmentMapper,
                reservationService, rescheduleService, venueService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("学生不能创建课程或排课，返回 6002")
    void studentCannotAccessTeachingEndpoints() {
        loginAs(3L, "student");
        TeachingDTO.CourseCreate dto = new TeachingDTO.CourseCreate();
        dto.setCourseCode("CS101");
        dto.setCourseName("程序设计实验");
        dto.setSemester("2026-2027-1");

        BusinessException ex1 = assertThrows(BusinessException.class, () -> teachingService.createCourse(dto));
        assertEquals(TeachingErrors.COURSE_PERMISSION_DENIED, ex1.getCode());

        TeachingDTO.SessionCreate sessionDto = sessionItem(1L, 1, futureDate(2), "09:00", "11:00");
        BusinessException ex2 = assertThrows(BusinessException.class, () -> teachingService.createSession(10L, sessionDto));
        assertEquals(TeachingErrors.COURSE_PERMISSION_DENIED, ex2.getCode());
    }

    @Test
    @DisplayName("教师不能替他人创建课程，也不能读写他人课程")
    void teacherCannotManageOtherTeachersCourse() {
        loginAs(2L, "teacher");
        TeachingDTO.CourseCreate createOther = new TeachingDTO.CourseCreate();
        createOther.setCourseCode("CS102");
        createOther.setCourseName("操作系统实验");
        createOther.setTeacherId(99L);
        createOther.setSemester("2026-2027-1");

        BusinessException ex1 = assertThrows(BusinessException.class, () -> teachingService.createCourse(createOther));
        assertEquals(TeachingErrors.COURSE_PERMISSION_DENIED, ex1.getCode());

        TeachingCourse othersCourse = sampleCourse(20L, 99L, "active");
        when(courseMapper.selectById(20L)).thenReturn(othersCourse);
        BusinessException ex2 = assertThrows(BusinessException.class, () -> teachingService.getCourse(20L));
        assertEquals(TeachingErrors.COURSE_PERMISSION_DENIED, ex2.getCode());
    }

    @Test
    @DisplayName("管理员可指定有效教师代建课程并代录排课，课程字段由后端强制填入")
    void adminCreatesCourseAndSchedulesOnBehalfOfTeacher() {
        loginAs(1L, "admin");
        User teacher = activeTeacher(2L, "张教授");
        when(userMapper.selectById(2L)).thenReturn(teacher);
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(teacher));
        when(courseMapper.selectCount(any())).thenReturn(0L);
        doAnswer(inv -> {
            TeachingCourse c = inv.getArgument(0);
            c.setId(100L);
            return 1;
        }).when(courseMapper).insert(any(TeachingCourse.class));
        when(sessionMapper.selectList(any())).thenReturn(Collections.emptyList());

        TeachingDTO.CourseCreate createDto = new TeachingDTO.CourseCreate();
        createDto.setCourseCode("CS301");
        createDto.setCourseName("数据库系统实验");
        createDto.setTeacherId(2L);
        createDto.setSemester("2026-2027-1");
        TeachingCourseVO createdCourse = teachingService.createCourse(createDto);
        assertEquals(100L, createdCourse.getId());
        assertEquals(2L, createdCourse.getTeacherId());
        assertEquals("张教授", createdCourse.getTeacherName());

        TeachingCourse lockedCourse = sampleCourse(100L, 2L, "active");
        lockedCourse.setCourseCode("CS301");
        lockedCourse.setCourseName("数据库系统实验");
        when(courseMapper.selectOne(any())).thenReturn(lockedCourse);
        when(courseMapper.selectBatchIds(any())).thenReturn(List.of(lockedCourse));

        ReservationVO createdRes = new ReservationVO();
        createdRes.setId(501L);
        when(reservationService.createReservation(eq(2L), any())).thenReturn(createdRes);
        doAnswer(inv -> {
            TeachingSession s = inv.getArgument(0);
            s.setId(701L);
            return 1;
        }).when(sessionMapper).insert(any(TeachingSession.class));

        Reservation persisted = new Reservation();
        persisted.setId(501L);
        persisted.setLabId(3L);
        persisted.setUserId(2L);
        persisted.setSourceType("teaching");
        persisted.setDate(LocalDate.parse(futureDate(3)));
        persisted.setStartTime("08:00");
        persisted.setEndTime("10:00");
        persisted.setStatus("approved");
        when(reservationMapper.selectBatchIds(any())).thenReturn(List.of(persisted));

        Lab lab = new Lab();
        lab.setId(3L);
        lab.setName("软件工程教学室");
        when(labMapper.selectBatchIds(any())).thenReturn(List.of(lab));
        when(rescheduleMapper.selectList(any())).thenReturn(Collections.emptyList());

        TeachingSessionVO sessionVO = teachingService.createSession(
                100L, sessionItem(3L, 1, futureDate(3), "08:00", "10:00"));

        ArgumentCaptor<ReservationDTO.CreateRequest> captor = ArgumentCaptor.forClass(ReservationDTO.CreateRequest.class);
        verify(reservationService).createReservation(eq(2L), captor.capture());
        ReservationDTO.CreateRequest sent = captor.getValue();
        assertEquals("teaching", sent.getSourceType());
        assertEquals("数据库系统实验", sent.getCourseName());
        assertEquals("张教授", sent.getCourseTeacher());
        assertEquals(1, sent.getWeekNo());
        assertEquals(501L, sessionVO.getReservationId());
        assertEquals("approved", sessionVO.getReservationStatus());
    }

    @Test
    @DisplayName("批次参数校验：空批次、超过16课次、重复周次、同日重叠均返回 6003")
    void batchValidationRejectsInvalidInputsWith6003() {
        loginAs(2L, "teacher");
        TeachingCourse course = sampleCourse(10L, 2L, "active");
        when(courseMapper.selectOne(any())).thenReturn(course);
        when(userMapper.selectById(2L)).thenReturn(activeTeacher(2L, "张教授"));

        // 1. 空批次
        TeachingDTO.SessionBatchCreate emptyBatch = new TeachingDTO.SessionBatchCreate();
        emptyBatch.setSessions(Collections.emptyList());
        assertEquals(TeachingErrors.BATCH_INVALID,
                assertThrows(BusinessException.class, () -> teachingService.createSessionBatch(10L, emptyBatch)).getCode());

        // 2. 超过16个课次
        List<TeachingDTO.SessionCreate> seventeen = new ArrayList<>();
        for (int w = 1; w <= 17; w++) {
            seventeen.add(sessionItem(1L, w, futureDate(w), "08:00", "10:00"));
        }
        TeachingDTO.SessionBatchCreate oversize = new TeachingDTO.SessionBatchCreate();
        oversize.setSessions(seventeen);
        assertEquals(TeachingErrors.BATCH_INVALID,
                assertThrows(BusinessException.class, () -> teachingService.createSessionBatch(10L, oversize)).getCode());

        // 3. 重复周次
        TeachingDTO.SessionBatchCreate dupWeek = new TeachingDTO.SessionBatchCreate();
        dupWeek.setSessions(List.of(
                sessionItem(1L, 1, futureDate(2), "08:00", "10:00"),
                sessionItem(1L, 1, futureDate(9), "08:00", "10:00")
        ));
        assertEquals(TeachingErrors.BATCH_INVALID,
                assertThrows(BusinessException.class, () -> teachingService.createSessionBatch(10L, dupWeek)).getCode());

        // 4. 同日重叠时段
        TeachingDTO.SessionBatchCreate overlapSameDay = new TeachingDTO.SessionBatchCreate();
        overlapSameDay.setSessions(List.of(
                sessionItem(1L, 1, futureDate(5), "09:00", "11:00"),
                sessionItem(2L, 2, futureDate(5), "10:00", "12:00")
        ));
        assertEquals(TeachingErrors.BATCH_INVALID,
                assertThrows(BusinessException.class, () -> teachingService.createSessionBatch(10L, overlapSameDay)).getCode());

        verify(reservationService, never()).createReservation(any(), any());
    }

    @Test
    @DisplayName("批量排课中间课次冲突时抛出异常，触发外层事务回滚")
    void batchPropagatesMidwayConflictException() {
        loginAs(2L, "teacher");
        TeachingCourse course = sampleCourse(10L, 2L, "active");
        when(courseMapper.selectOne(any())).thenReturn(course);
        when(userMapper.selectById(2L)).thenReturn(activeTeacher(2L, "张教授"));

        AtomicLong seq = new AtomicLong(100);
        when(reservationService.createReservation(eq(2L), any()))
                .thenAnswer(inv -> {
                    long id = seq.incrementAndGet();
                    if (id == 102L) {
                        throw new BusinessException(ErrorCode.TIME_SLOT_CONFLICT);
                    }
                    ReservationVO vo = new ReservationVO();
                    vo.setId(id);
                    return vo;
                });

        TeachingDTO.SessionBatchCreate batch = new TeachingDTO.SessionBatchCreate();
        batch.setSessions(List.of(
                sessionItem(1L, 1, futureDate(3), "08:00", "10:00"),
                sessionItem(1L, 2, futureDate(10), "08:00", "10:00"),
                sessionItem(1L, 3, futureDate(17), "08:00", "10:00")
        ));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> teachingService.createSessionBatch(10L, batch));
        assertEquals(ErrorCode.TIME_SLOT_CONFLICT.getCode(), ex.getCode());
        verify(sessionMapper, times(1)).insert(any(TeachingSession.class));
    }

    @Test
    @DisplayName("存在有效课次时禁止停用课程（6004）；全部取消/完成后可停用并保留历史课次")
    void deactivateRejectsActiveSessionsAndKeepsHistoryWhenAllowed() {
        loginAs(2L, "teacher");
        TeachingCourse course = sampleCourse(10L, 2L, "active");
        when(courseMapper.selectOne(any())).thenReturn(course);

        TeachingSession s1 = new TeachingSession();
        s1.setId(1L);
        s1.setCourseId(10L);
        s1.setReservationId(88L);
        when(sessionMapper.selectList(any())).thenReturn(List.of(s1));
        when(reservationMapper.selectCount(any())).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class, () -> teachingService.deactivateCourse(10L));
        assertEquals(TeachingErrors.COURSE_HAS_ACTIVE_SESSIONS, ex.getCode());

        // 当有效预约数量为 0（例如已全部取消或已完成）时允许停用，且不删除历史课次
        when(reservationMapper.selectCount(any())).thenReturn(0L);
        Reservation cancelled = new Reservation();
        cancelled.setId(88L);
        cancelled.setStatus("cancelled");
        when(reservationMapper.selectBatchIds(any())).thenReturn(List.of(cancelled));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(activeTeacher(2L, "张教授")));

        TeachingCourseVO deactivated = teachingService.deactivateCourse(10L);
        assertEquals("inactive", deactivated.getStatus());
        assertEquals(1L, deactivated.getSessionCount());
        assertEquals(0L, deactivated.getActiveSessionCount());
        verify(sessionMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("课次改期与取消校验课程归属后转调共享服务；取消失败不篡改课次")
    void rescheduleAndCancelDelegateAfterOwnershipCheck() {
        TeachingSession session = new TeachingSession();
        session.setId(50L);
        session.setCourseId(10L);
        session.setReservationId(300L);
        when(sessionMapper.selectById(50L)).thenReturn(session);

        TeachingCourse course = sampleCourse(10L, 2L, "active");
        when(courseMapper.selectOne(any())).thenReturn(course);

        // 其他教师调用被 6002 拒绝
        loginAs(99L, "teacher");
        RescheduleDTO.Create rescheduleDto = new RescheduleDTO.Create();
        rescheduleDto.setLabId(2L);
        rescheduleDto.setDate(futureDate(8));
        rescheduleDto.setStartTime("14:00");
        rescheduleDto.setEndTime("16:00");
        rescheduleDto.setReason("实验室设备升级调课");

        assertEquals(TeachingErrors.COURSE_PERMISSION_DENIED,
                assertThrows(BusinessException.class, () -> teachingService.submitReschedule(50L, rescheduleDto)).getCode());
        assertEquals(TeachingErrors.COURSE_PERMISSION_DENIED,
                assertThrows(BusinessException.class, () -> teachingService.cancelSession(50L, "停电")).getCode());

        // 课程本人调用成功委托
        loginAs(2L, "teacher");
        RescheduleRequest createdReq = new RescheduleRequest();
        createdReq.setId(900L);
        createdReq.setReservationId(300L);
        createdReq.setStatus("pending");
        when(rescheduleService.submit(300L, rescheduleDto)).thenReturn(createdReq);

        RescheduleRequest actual = teachingService.submitReschedule(50L, rescheduleDto);
        assertNotNull(actual);
        assertEquals(900L, actual.getId());

        assertEquals(TeachingErrors.COURSE_PERMISSION_DENIED,
                assertThrows(BusinessException.class, () -> teachingService.cancelSession(50L, "停电")).getCode());
        verify(reservationService, never()).cancelReservation(anyLong(), anyLong(), any());
        verify(sessionMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("课次列表仅返回本人课程并自动展示改期后的根预约最新安排")
    void listSessionsReflectsUpdatedRootReservation() {
        loginAs(2L, "teacher");
        TeachingCourse ownCourse = sampleCourse(10L, 2L, "active");
        when(courseMapper.selectList(any())).thenReturn(List.of(ownCourse));
        when(courseMapper.selectBatchIds(any())).thenReturn(List.of(ownCourse));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(activeTeacher(2L, "张教授")));

        TeachingSession session = new TeachingSession();
        session.setId(50L);
        session.setCourseId(10L);
        session.setReservationId(300L);
        session.setWeekNo(3);

        Page<TeachingSession> page = new Page<>(1, 10);
        page.setRecords(List.of(session));
        page.setTotal(1);
        when(sessionMapper.selectPage(any(), any())).thenReturn(page);

        Reservation rescheduledRoot = new Reservation();
        rescheduledRoot.setId(300L);
        rescheduledRoot.setLabId(8L);
        rescheduledRoot.setDate(LocalDate.of(2030, 4, 15));
        rescheduledRoot.setStartTime("14:00");
        rescheduledRoot.setEndTime("16:00");
        rescheduledRoot.setStatus("approved");
        when(reservationMapper.selectBatchIds(any())).thenReturn(List.of(rescheduledRoot));

        Lab newLab = new Lab();
        newLab.setId(8L);
        newLab.setName("新教学机房B");
        when(labMapper.selectBatchIds(any())).thenReturn(List.of(newLab));
        when(rescheduleMapper.selectList(any())).thenReturn(Collections.emptyList());

        TeachingDTO.SessionQuery query = new TeachingDTO.SessionQuery();
        PageResult<TeachingSessionVO> res = teachingService.listSessions(query);
        assertEquals(1, res.getTotal());
        TeachingSessionVO vo = res.getRecords().get(0);
        assertEquals(300L, vo.getReservationId());
        assertEquals(8L, vo.getLabId());
        assertEquals("新教学机房B", vo.getLabName());
        assertEquals("2030-04-15", vo.getDate());
        assertEquals("14:00", vo.getStartTime());
    }

    private static void loginAs(Long id, String role) {
        User user = new User();
        user.setId(id);
        user.setUsername(role + id);
        user.setRealName("用户" + id);
        user.setRole(role);
        user.setStatus("active");
        LoginUser principal = new LoginUser(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static User activeTeacher(Long id, String realName) {
        User u = new User();
        u.setId(id);
        u.setUsername("teacher" + id);
        u.setRealName(realName);
        u.setRole("teacher");
        u.setStatus("active");
        return u;
    }

    private static TeachingCourse sampleCourse(Long id, Long teacherId, String status) {
        TeachingCourse c = new TeachingCourse();
        c.setId(id);
        c.setCourseCode("CODE-" + id);
        c.setCourseName("课程-" + id);
        c.setTeacherId(teacherId);
        c.setSemester("2026-2027-1");
        c.setStatus(status);
        return c;
    }

    private static TeachingDTO.SessionCreate sessionItem(Long labId, int weekNo, String date, String start, String end) {
        TeachingDTO.SessionCreate item = new TeachingDTO.SessionCreate();
        item.setLabId(labId);
        item.setWeekNo(weekNo);
        item.setDate(date);
        item.setStartTime(start);
        item.setEndTime(end);
        item.setParticipants(30);
        return item;
    }

    private static String futureDate(int plusDays) {
        return BusinessTime.today().plusDays(plusDays).toString();
    }
}
