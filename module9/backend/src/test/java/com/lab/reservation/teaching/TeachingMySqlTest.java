package com.lab.reservation.teaching;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.BusinessTime;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.config.MyBatisMetaHandler;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.dto.teaching.TeachingDTO;
import com.lab.reservation.entity.RescheduleRequest;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabClosureMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.OrderEventMapper;
import com.lab.reservation.mapper.RescheduleRequestMapper;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.teaching.TeachingCourseMapper;
import com.lab.reservation.mapper.teaching.TeachingSessionMapper;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.OrderService;
import com.lab.reservation.service.RescheduleService;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.service.RuleService;
import com.lab.reservation.service.VenueService;
import com.lab.reservation.service.impl.NotificationProjector;
import com.lab.reservation.service.impl.OrderServiceImpl;
import com.lab.reservation.service.impl.ReservationServiceImpl;
import com.lab.reservation.service.teaching.TeachingErrors;
import com.lab.reservation.service.teaching.TeachingService;
import com.lab.reservation.service.teaching.TeachingServiceImpl;
import com.lab.reservation.vo.teaching.TeachingCourseVO;
import com.lab.reservation.vo.teaching.TeachingSessionVO;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * 教学排课真库事务、批量回滚、并发冲突与改期闭环测试（使用独立库 lab_teaching_test）。
 */
@EnabledIfSystemProperty(named = "lab.mysql.url", matches = "jdbc:mysql://127\\.0\\.0\\.1:13317/lab_rules_test.*")
class TeachingMySqlTest {

    static DriverManagerDataSource ds;
    static JdbcTemplate jdbc;
    static DataSourceTransactionManager tm;

    static TeachingCourseMapper courses;
    static TeachingSessionMapper sessions;
    static ReservationMapper reservations;
    static RescheduleRequestMapper reschedules;
    static UserMapper users;
    static LabMapper labs;
    static EquipmentMapper equipment;
    static LabClosureMapper closures;
    static OrderEventMapper events;

    VenueService venues;
    RuleService rules;
    OrderService orders;
    ReservationService bookings;
    RescheduleService rescheduleService;
    TeachingService teaching;

    @BeforeAll
    static void setup() throws Exception {
        String baseUrl = System.getProperty("lab.mysql.url");
        DriverManagerDataSource server = new DriverManagerDataSource(
                baseUrl.replace("/lab_rules_test", "/mysql"), "root", "");
        JdbcTemplate admin = new JdbcTemplate(server);
        admin.execute("DROP DATABASE IF EXISTS lab_teaching_test");
        admin.execute("CREATE DATABASE lab_teaching_test");

        String testUrl = baseUrl.replace("/lab_rules_test", "/lab_teaching_test");
        ds = new DriverManagerDataSource(testUrl, "root", "");
        jdbc = new JdbcTemplate(ds);
        tm = new DataSourceTransactionManager(ds);

        String schema = Files.readString(Path.of("src/main/resources/schema.sql"))
                .replace("lab_reservation", "lab_teaching_test");
        String teachingSql = Files.readString(Path.of("src/main/resources/migrations/2026-11-25-team2-teaching.sql"));
        try (Connection c = ds.getConnection()) {
            ScriptUtils.executeSqlScript(c, new ByteArrayResource(schema.getBytes(StandardCharsets.UTF_8)));
            ScriptUtils.executeSqlScript(c, new ByteArrayResource(teachingSql.getBytes(StandardCharsets.UTF_8)));
        }

        MybatisConfiguration config = new MybatisConfiguration();
        config.setMapUnderscoreToCamelCase(true);
        MybatisPlusInterceptor pagination = new MybatisPlusInterceptor();
        pagination.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        config.addInterceptor(pagination);

        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(ds);
        factory.setConfiguration(config);
        factory.setGlobalConfig(new GlobalConfig()
                .setDbConfig(new GlobalConfig.DbConfig())
                .setMetaObjectHandler(new MyBatisMetaHandler()));
        SqlSessionFactory built = factory.getObject();
        for (Class<?> mapper : new Class<?>[]{
                TeachingCourseMapper.class, TeachingSessionMapper.class,
                ReservationMapper.class, RescheduleRequestMapper.class,
                UserMapper.class, LabMapper.class, EquipmentMapper.class,
                LabClosureMapper.class, OrderEventMapper.class}) {
            built.getConfiguration().addMapper(mapper);
        }
        SqlSessionTemplate session = new SqlSessionTemplate(built);
        courses = session.getMapper(TeachingCourseMapper.class);
        sessions = session.getMapper(TeachingSessionMapper.class);
        reservations = session.getMapper(ReservationMapper.class);
        reschedules = session.getMapper(RescheduleRequestMapper.class);
        users = session.getMapper(UserMapper.class);
        labs = session.getMapper(LabMapper.class);
        equipment = session.getMapper(EquipmentMapper.class);
        closures = session.getMapper(LabClosureMapper.class);
        events = session.getMapper(OrderEventMapper.class);
    }

    @SuppressWarnings("unchecked")
    static <T> T transactional(T target) {
        ProxyFactory proxy = new ProxyFactory(target);
        proxy.addAdvice(new TransactionInterceptor(tm, new AnnotationTransactionAttributeSource()));
        return (T) proxy.getProxy();
    }

    @BeforeEach
    void seed() {
        for (String table : new String[]{
                "teaching_session", "teaching_course", "reschedule_request",
                "order_event", "lab_closure", "reservation", "equipment", "lab", "sys_user"}) {
            jdbc.update("DELETE FROM " + table);
        }
        jdbc.update("INSERT INTO sys_user(id,username,password,real_name,email,phone,role,grade,booking_permission,status) VALUES"
                + "(1,'admin','x','系统管理员','a@x','1','admin',NULL,0,'active'),"
                + "(2,'teacher1','x','陈教授','t1@x','2','teacher',NULL,0,'active'),"
                + "(3,'teacher2','x','林教授','t2@x','3','teacher',NULL,0,'active'),"
                + "(4,'student1','x','李同学','s1@x','4','student',3,1,'active')");
        jdbc.update("INSERT INTO lab(id,name,location,building,floor,room_number,manager_id,capacity,lab_type,status) VALUES"
                + "(1,'软件教学实验室','信息楼301','信息楼',3,'301',2,45,'teaching','open'),"
                + "(2,'公共共享实验室','理工楼201','理工楼',2,'201',2,30,'shared','open'),"
                + "(3,'精密科研实验室','科研楼101','科研楼',1,'101',3,15,'research','open')");

        venues = transactional(new VenueService(labs, equipment, reservations, closures));
        rules = mock(RuleService.class);
        orders = transactional(new OrderServiceImpl(
                reservations, events, users, equipment, labs, mock(NotificationProjector.class), reschedules));
        bookings = transactional(new ReservationServiceImpl(
                reservations, users, equipment, labs, rules, orders, venues));
        rescheduleService = transactional(new RescheduleService(
                reschedules, reservations, users, venues, rules, orders));
        teaching = transactional(new TeachingServiceImpl(
                courses, sessions, reservations, reschedules,
                users, labs, equipment, bookings, rescheduleService, venues));
    }

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("多课次批量排课成功；中间课次与已有预约冲突时整批原子回滚")
    void batchSchedulesAtomicallyAndRollsBackEverythingOnMidwayConflict() {
        login(4L, "student");
        ReservationDTO.CreateRequest studentBooking = new ReservationDTO.CreateRequest();
        studentBooking.setLabId(2L);
        studentBooking.setDate(day(10));
        studentBooking.setStartTime("09:00");
        studentBooking.setEndTime("11:00");
        studentBooking.setPurpose("学生创新实验");
        studentBooking.setParticipants(2);
        studentBooking.setAdvisor("陈教授");
        bookings.createReservation(4L, studentBooking); // 占用第10天共享实验室 09:00-11:00

        login(2L, "teacher");
        TeachingCourseVO course = createSampleCourse("CS301", "数据库系统实验");

        // 第2个课次与学生预约冲突，第1个课次也必须完全回滚
        TeachingDTO.SessionBatchCreate conflictingBatch = new TeachingDTO.SessionBatchCreate();
        conflictingBatch.setSessions(List.of(
                item(2L, 1, day(3), "09:00", "11:00"),
                item(2L, 2, day(10), "10:00", "12:00"),
                item(2L, 3, day(17), "09:00", "11:00")
        ));
        BusinessException conflict = assertThrows(BusinessException.class,
                () -> teaching.createSessionBatch(course.getId(), conflictingBatch));
        assertEquals(ErrorCode.TIME_SLOT_CONFLICT.getCode(), conflict.getCode());
        assertEquals(0, count("SELECT COUNT(*) FROM teaching_session"));
        assertEquals(0, count("SELECT COUNT(*) FROM reservation WHERE source_type='teaching'"));

        // 避开冲突后整批排课成功，且不可选 research 场地
        TeachingDTO.SessionCreate researchAttempt = item(3L, 1, day(4), "09:00", "11:00");
        assertEquals(ErrorCode.LAB_TYPE_INVALID.getCode(),
                assertThrows(BusinessException.class, () -> teaching.createSession(course.getId(), researchAttempt)).getCode());

        TeachingDTO.SessionBatchCreate validBatch = new TeachingDTO.SessionBatchCreate();
        validBatch.setSessions(List.of(
                item(1L, 1, day(3), "08:00", "10:00"),
                item(1L, 2, day(10), "08:00", "10:00"),
                item(2L, 3, day(17), "14:00", "16:00")
        ));
        List<TeachingSessionVO> created = teaching.createSessionBatch(course.getId(), validBatch);
        assertEquals(3, created.size());
        assertEquals(3, count("SELECT COUNT(*) FROM teaching_session WHERE course_id=?", course.getId()));
        assertEquals(3, count("SELECT COUNT(*) FROM reservation WHERE source_type='teaching' AND status='approved'"));
    }

    @Test
    @DisplayName("并发排课竞争同一教学场地时段时仅一方成功")
    void concurrentSessionCreationHonorsVenueLock() throws Exception {
        login(2L, "teacher");
        Long c1 = createSampleCourse("CS301", "数据库实验").getId();
        login(3L, "teacher");
        Long c2 = createSampleCourse("CS302", "编译原理实验").getId();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Integer> t1 = () -> {
                login(2L, "teacher");
                start.await();
                try {
                    teaching.createSession(c1, item(1L, 1, day(6), "09:00", "11:00"));
                    return 200;
                } catch (BusinessException e) {
                    return e.getCode();
                } finally {
                    clearAuth();
                }
            };
            Callable<Integer> t2 = () -> {
                login(3L, "teacher");
                start.await();
                try {
                    teaching.createSession(c2, item(1L, 1, day(6), "10:00", "12:00"));
                    return 200;
                } catch (BusinessException e) {
                    return e.getCode();
                } finally {
                    clearAuth();
                }
            };
            Future<Integer> f1 = pool.submit(t1);
            Future<Integer> f2 = pool.submit(t2);
            start.countDown();
            List<Integer> codes = List.of(f1.get(15, TimeUnit.SECONDS), f2.get(15, TimeUnit.SECONDS));
            assertEquals(1, Collections.frequency(codes, 200));
            assertEquals(1, Collections.frequency(codes, ErrorCode.TIME_SLOT_CONFLICT.getCode()));
            assertEquals(1, count("SELECT COUNT(*) FROM teaching_session"));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("调课待审及驳回显示原安排；审批通过后 reservation_id 不变且课次显示新安排")
    void rescheduleLifecyclePreservesReservationIdAndUpdatesSessionView() {
        login(2L, "teacher");
        TeachingCourseVO course = createSampleCourse("CS401", "软件测试实验");
        TeachingSessionVO session = teaching.createSession(course.getId(), item(1L, 1, day(5), "08:00", "10:00"));
        Long originalResId = session.getReservationId();
        assertThrows(BusinessException.class, () -> bookings.cancelReservation(originalResId, 2L));
        assertEquals(2, teaching.availableLabs(session.getId(), day(5), "08:00", "10:00").size());
        assertEquals(0, teaching.availableLabs(session.getId(), day(5), "06:00", "07:00").size());
        jdbc.update("UPDATE lab SET capacity=29 WHERE id=2");
        assertEquals(1, teaching.availableLabs(session.getId(), day(5), "08:00", "10:00").size());
        jdbc.update("UPDATE lab SET capacity=30 WHERE id=2");

        RescheduleDTO.Create req = new RescheduleDTO.Create();
        req.setLabId(2L);
        req.setDate(day(6));
        req.setStartTime("14:00");
        req.setEndTime("16:00");
        req.setReason("全校运动会调课");
        RescheduleRequest pending = teaching.submitReschedule(session.getId(), req);

        // 待审期间仍显示原安排
        TeachingSessionVO whilePending = teaching.getSession(session.getId());
        assertEquals(1L, whilePending.getLabId());
        assertEquals(day(5), whilePending.getDate());
        assertEquals("pending", whilePending.getRescheduleStatus());

        // 驳回后仍显示原安排
        login(1L, "admin");
        RescheduleDTO.Review reject = new RescheduleDTO.Review();
        reject.setAction("reject");
        reject.setComment("目标时段另有安排");
        rescheduleService.review(pending.getId(), reject);

        login(2L, "teacher");
        TeachingSessionVO afterReject = teaching.getSession(session.getId());
        assertEquals(1L, afterReject.getLabId());
        assertEquals(day(5), afterReject.getDate());

        // 再次提交并审批通过，reservation_id 不变，查询展示新场地与新日期时段
        RescheduleRequest second = teaching.submitReschedule(session.getId(), req);
        login(1L, "admin");
        RescheduleDTO.Review approve = new RescheduleDTO.Review();
        approve.setAction("approve");
        approve.setComment("同意调课");
        rescheduleService.review(second.getId(), approve);
        String notice = jdbc.queryForObject("SELECT comment FROM order_event WHERE reservation_id=? AND action='reschedule-approve' AND user_id=2",
                String.class, originalResId);
        assertTrue(notice.contains("软件测试实验") && notice.contains("第1周") && notice.contains(day(5))
                && notice.contains(day(6)) && notice.contains("08:00–10:00") && notice.contains("14:00–16:00")
                && notice.contains("软件教学实验室") && notice.contains("公共共享实验室"));

        login(2L, "teacher");
        TeachingSessionVO afterApprove = teaching.getSession(session.getId());
        assertEquals(originalResId, afterApprove.getReservationId());
        assertEquals(2L, afterApprove.getLabId());
        assertEquals("公共共享实验室", afterApprove.getLabName());
        assertEquals(day(6), afterApprove.getDate());
        assertEquals("14:00", afterApprove.getStartTime());
        assertEquals("16:00", afterApprove.getEndTime());

        // 存在有效课次时不能停用课程（6004）；取消课次后可停用且保留课次历史
        assertEquals(TeachingErrors.COURSE_HAS_ACTIVE_SESSIONS,
                assertThrows(BusinessException.class, () -> teaching.deactivateCourse(course.getId())).getCode());

        assertThrows(BusinessException.class, () -> teaching.cancelSession(session.getId(), "停电"));
        login(1L, "admin");
        teaching.cancelSession(session.getId(), "停电");
        assertEquals("cancelled", teaching.getSession(session.getId()).getReservationStatus());
        assertEquals("inactive", teaching.deactivateCourse(course.getId()).getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM teaching_session WHERE id=?", session.getId()));
    }

    @Test
    @DisplayName("教学演示数据脚本可在真实 MySQL 上重复幂等执行")
    void demoTeachingSqlLoadsIdempotently() throws Exception {
        String demoSql = Files.readString(Path.of("src/test/resources/team2/demo-teaching.sql"));
        try (Connection c = ds.getConnection()) {
            ScriptUtils.executeSqlScript(c, new ByteArrayResource(demoSql.getBytes(StandardCharsets.UTF_8)));
            ScriptUtils.executeSqlScript(c, new ByteArrayResource(demoSql.getBytes(StandardCharsets.UTF_8)));
        }
        assertEquals(2, count("SELECT COUNT(*) FROM teaching_course WHERE id BETWEEN 8101 AND 8110"));
        assertEquals(2, count("SELECT COUNT(*) FROM teaching_session WHERE id BETWEEN 8101 AND 8120"));
    }

    private TeachingCourseVO createSampleCourse(String code, String name) {
        TeachingDTO.CourseCreate dto = new TeachingDTO.CourseCreate();
        dto.setCourseCode(code);
        dto.setCourseName(name);
        dto.setSemester("2026-2027-1");
        return teaching.createCourse(dto);
    }

    private static TeachingDTO.SessionCreate item(Long labId, int weekNo, String date, String start, String end) {
        TeachingDTO.SessionCreate i = new TeachingDTO.SessionCreate();
        i.setLabId(labId);
        i.setWeekNo(weekNo);
        i.setDate(date);
        i.setStartTime(start);
        i.setEndTime(end);
        i.setParticipants(30);
        return i;
    }

    private static String day(int plusDays) {
        return BusinessTime.today().plusDays(plusDays).toString();
    }

    private static void login(Long id, String role) {
        User u = new User();
        u.setId(id);
        u.setRole(role);
        u.setRealName("用户" + id);
        u.setStatus("active");
        LoginUser p = new LoginUser(u);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    private int count(String sql, Object... args) {
        Integer v = jdbc.queryForObject(sql, Integer.class, args);
        return v == null ? 0 : v;
    }
}
