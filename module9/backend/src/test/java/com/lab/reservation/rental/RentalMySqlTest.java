package com.lab.reservation.rental;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.lab.reservation.common.BusinessTime;
import com.lab.reservation.config.MyBatisMetaHandler;
import com.lab.reservation.dto.ReviewDTO;
import com.lab.reservation.dto.rental.RentalDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.CreditRecordMapper;
import com.lab.reservation.mapper.EquipmentMapper;
import com.lab.reservation.mapper.LabClosureMapper;
import com.lab.reservation.mapper.LabMapper;
import com.lab.reservation.mapper.OrderEventMapper;
import com.lab.reservation.mapper.RescheduleRequestMapper;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UsageRecordMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.rental.ExternalRentalMapper;
import com.lab.reservation.scheduler.ReservationScheduler;
import com.lab.reservation.scheduler.ReservationSchedulerHelper;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.CreditService;
import com.lab.reservation.service.OrderService;
import com.lab.reservation.service.RescheduleService;
import com.lab.reservation.service.ReservationService;
import com.lab.reservation.service.ReviewService;
import com.lab.reservation.service.RuleService;
import com.lab.reservation.service.SseService;
import com.lab.reservation.service.UsageService;
import com.lab.reservation.service.VenueService;
import com.lab.reservation.service.impl.CreditServiceImpl;
import com.lab.reservation.service.impl.NotificationProjector;
import com.lab.reservation.service.impl.OrderServiceImpl;
import com.lab.reservation.service.impl.ReservationServiceImpl;
import com.lab.reservation.service.impl.ReviewServiceImpl;
import com.lab.reservation.service.impl.UsageServiceImpl;
import com.lab.reservation.service.rental.RentalService;
import com.lab.reservation.service.rental.RentalServiceImpl;
import com.lab.reservation.vo.rental.RentalVO;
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
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * 组员3 校外租借真实 MySQL 事务回滚、多管理员轮班交接、定时任务隔离与审核联动测试。
 */
@EnabledIfSystemProperty(named = "lab.mysql.url", matches = "jdbc:mysql://127\\.0\\.0\\.1:13317/lab_rules_test.*")
class RentalMySqlTest {

    static DriverManagerDataSource ds;
    static JdbcTemplate jdbc;
    static DataSourceTransactionManager tm;

    static ExternalRentalMapper rentals;
    static ReservationMapper reservations;
    static RescheduleRequestMapper reschedules;
    static UsageRecordMapper usages;
    static CreditRecordMapper credits;
    static OrderEventMapper events;
    static UserMapper users;
    static LabMapper labs;
    static EquipmentMapper equipment;
    static LabClosureMapper closures;

    VenueService venues;
    RuleService rules;
    OrderService orders;
    ReservationService bookings;
    ReviewService reviews;
    UsageService usageService;
    RescheduleService rescheduleService;
    RentalService rentalService;
    ReservationScheduler scheduler;

    @BeforeAll
    static void setup() throws Exception {
        String baseUrl = System.getProperty("lab.mysql.url");
        DriverManagerDataSource server = new DriverManagerDataSource(
                baseUrl.replace("/lab_rules_test", "/mysql"), "root", "");
        JdbcTemplate admin = new JdbcTemplate(server);
        admin.execute("DROP DATABASE IF EXISTS lab_rental_test");
        admin.execute("CREATE DATABASE lab_rental_test");

        String testUrl = baseUrl.replace("/lab_rules_test", "/lab_rental_test");
        ds = new DriverManagerDataSource(testUrl, "root", "");
        jdbc = new JdbcTemplate(ds);
        tm = new DataSourceTransactionManager(ds);

        String schema = Files.readString(Path.of("src/main/resources/schema.sql"))
                .replace("lab_reservation", "lab_rental_test");
        String rentalSql = Files.readString(Path.of("src/main/resources/migrations/2026-11-23-team3-rental.sql"));
        String labResSql = Files.readString(Path.of("src/main/resources/migrations/2026-11-24-student-teacher-lab-reservation.sql"))
                .replaceAll("(?m)^DELIMITER.*$", "");
        try (Connection c = ds.getConnection()) {
            ScriptUtils.executeSqlScript(c, new ByteArrayResource(schema.getBytes(StandardCharsets.UTF_8)));
            ScriptUtils.executeSqlScript(c, new ByteArrayResource(rentalSql.getBytes(StandardCharsets.UTF_8)));
            try (java.sql.Statement st = c.createStatement()) {
                for (String cmd : labResSql.split("\\$\\$")) {
                    if (!cmd.isBlank()) st.execute(cmd);
                }
            }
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
                ExternalRentalMapper.class, ReservationMapper.class, RescheduleRequestMapper.class,
                UsageRecordMapper.class, CreditRecordMapper.class, OrderEventMapper.class,
                UserMapper.class, LabMapper.class, EquipmentMapper.class, LabClosureMapper.class}) {
            built.getConfiguration().addMapper(mapper);
        }
        SqlSessionTemplate session = new SqlSessionTemplate(built);
        rentals = session.getMapper(ExternalRentalMapper.class);
        reservations = session.getMapper(ReservationMapper.class);
        reschedules = session.getMapper(RescheduleRequestMapper.class);
        usages = session.getMapper(UsageRecordMapper.class);
        credits = session.getMapper(CreditRecordMapper.class);
        events = session.getMapper(OrderEventMapper.class);
        users = session.getMapper(UserMapper.class);
        labs = session.getMapper(LabMapper.class);
        equipment = session.getMapper(EquipmentMapper.class);
        closures = session.getMapper(LabClosureMapper.class);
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
                "external_rental", "reschedule_request", "usage_record",
                "order_event", "credit_record", "lab_closure", "reservation",
                "equipment", "lab", "sys_user"}) {
            jdbc.update("DELETE FROM " + table);
        }
        jdbc.update("INSERT INTO sys_user(id,username,password,real_name,email,phone,role,status) VALUES"
                + "(1,'admin','x','主管理员','a1@x','1','admin','active'),"
                + "(4,'admin2','x','值班管理员A','a2@x','4','admin','active'),"
                + "(5,'admin3','x','值班管理员B','a3@x','5','admin','active'),"
                + "(2,'teacher1','x','张教授','t1@x','2','teacher','active')");
        jdbc.update("INSERT INTO lab(id,name,location,building,floor,room_number,manager_id,capacity,open_time,close_time,lab_type,status) VALUES"
                + "(1,'光学共享室','理工楼301','理工楼',3,'301',2,30,'00:00','23:59','shared','open')");

        venues = transactional(new VenueService(labs, equipment, reservations, closures));
        rules = mock(RuleService.class);
        OrderServiceImpl rawOrders = new OrderServiceImpl(
                reservations, events, users, equipment, labs, mock(NotificationProjector.class), reschedules);
        ReflectionTestUtils.setField(rawOrders, "externalRentals", rentals);
        orders = transactional(rawOrders);

        CreditService creditService = transactional(new CreditServiceImpl(credits, users));
        bookings = transactional(new ReservationServiceImpl(
                reservations, users, equipment, labs, rules, orders, venues));
        reviews = transactional(new ReviewServiceImpl(
                reservations, users, equipment, labs, orders, rules, venues));
        usageService = transactional(new UsageServiceImpl(
                usages, reservations, equipment, users, labs, venues, creditService, orders, mock(SseService.class)));
        rescheduleService = transactional(new RescheduleService(
                reschedules, reservations, users, venues, rules, orders));
        rentalService = transactional(new RentalServiceImpl(
                rentals, reservations, users, labs, equipment, bookings, usageService, rescheduleService));

        ReservationSchedulerHelper helper = transactional(new ReservationSchedulerHelper(
                reservations, equipment, usages, orders, venues));
        scheduler = new ReservationScheduler(reservations, helper, mock(SseService.class), usageService);
    }

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("管理员1登记租借 -> 管理员2审批与交接 -> 定时任务不抢跑 -> 管理员3完成归还")
    void multiAdminLifecycleAndSchedulerIsolation() {
        // 管理员1 登记校外租借
        login(1L, "admin");
        RentalVO created = rentalService.create(sampleCreate("HT-2030-101"));
        assertEquals("submitted", created.getStatus());
        assertEquals("pending", created.getReservationStatus());

        // 管理员2 审核通过并登记付款
        login(4L, "admin");
        ReviewDTO.ReviewRequest approve = new ReviewDTO.ReviewRequest();
        approve.setReservationId(created.getReservationId());
        approve.setAction("approve");
        approve.setComment("审核通过");
        reviews.submitReview(4L, approve);

        // 将使用窗口移动到当天全天，验证定时任务不会把未交接 external 预约自动签入
        jdbc.update("UPDATE reservation SET date=?, start_time='00:00', end_time='23:59' WHERE id=?",
                BusinessTime.today(), created.getReservationId());
        scheduler.autoCheckIn();
        assertEquals("approved", jdbc.queryForObject(
                "SELECT status FROM reservation WHERE id=?", String.class, created.getReservationId()),
                "定时任务不得自动签入未交接的校外租借预约");

        RentalDTO.Payment pay = new RentalDTO.Payment();
        pay.setPaymentStatus("paid");
        pay.setRemark("已收款");
        rentalService.updatePayment(created.getId(), pay);

        RentalDTO.Handover handover = new RentalDTO.Handover();
        handover.setHandoverNo("JJ-2030-101");
        RentalVO handedOver = rentalService.handover(created.getId(), handover);
        assertEquals("handed_over", handedOver.getStatus());
        assertEquals("in-use", handedOver.getReservationStatus());

        // 模拟超过结束时间后，定时任务不得抢先自动签退导致无法登记归还单号
        jdbc.update("UPDATE reservation SET date=?, start_time='08:00', end_time='09:00' WHERE id=?",
                BusinessTime.today().minusDays(1), created.getReservationId());
        scheduler.autoCheckOut();
        assertEquals("in-use", jdbc.queryForObject(
                "SELECT status FROM reservation WHERE id=?", String.class, created.getReservationId()),
                "定时任务不得抢先自动签退已交接的校外租借");

        // 管理员3 轮班办理归还
        login(5L, "admin");
        RentalDTO.Return ret = new RentalDTO.Return();
        ret.setReturnNo("GH-2030-101");
        ret.setIssueNo("WT-2030-101");
        RentalVO returned = rentalService.returnRental(created.getId(), ret);
        assertEquals("returned", returned.getStatus());
        assertEquals("completed", returned.getReservationStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM usage_record WHERE reservation_id=? AND check_out_time IS NOT NULL",
                created.getReservationId()));
    }

    @Test
    @DisplayName("公共审核拒绝根预约时，关联的 submitted 校外租借自动同步为 cancelled")
    void rejectingUnderlyingReservationAutoCancelsSubmittedRental() {
        login(1L, "admin");
        RentalVO created = rentalService.create(sampleCreate("HT-2030-102"));

        login(4L, "admin");
        ReviewDTO.ReviewRequest reject = new ReviewDTO.ReviewRequest();
        reject.setReservationId(created.getReservationId());
        reject.setAction("reject");
        reject.setComment("资质材料不全");
        reviews.submitReview(4L, reject);

        RentalVO afterReject = rentalService.detail(created.getId());
        assertEquals("rejected", afterReject.getReservationStatus());
        assertEquals("cancelled", afterReject.getStatus());
    }

    @Test
    @DisplayName("交接更新租借表失败时，已写入的共享签到记录与预约状态整体回滚")
    void handoverDbFailureRollsBackSharedUsageAndReservation() {
        login(1L, "admin");
        RentalVO created = rentalService.create(sampleCreate("HT-2030-103"));
        jdbc.update("UPDATE reservation SET status='approved', date=?, start_time='00:00', end_time='23:59' WHERE id=?",
                BusinessTime.today(), created.getReservationId());
        RentalDTO.Payment pay = new RentalDTO.Payment();
        pay.setPaymentStatus("paid");
        rentalService.updatePayment(created.getId(), pay);

        // 绕过业务长度校验直接用触发器/超长字段已由 requireNumber 拦截，这里改用破坏唯一约束或列约束模拟写入异常：
        // 先插入一条占用某交接单号的记录，并在当前事务内模拟底层 SQL 失败回滚验证
        jdbc.update("ALTER TABLE external_rental ADD CONSTRAINT chk_test_block_handover CHECK (handover_no <> 'ROLLBACK-TRIGGER')");
        try {
            RentalDTO.Handover badHandover = new RentalDTO.Handover();
            badHandover.setHandoverNo("ROLLBACK-TRIGGER");
            assertThrows(DataAccessException.class, () -> rentalService.handover(created.getId(), badHandover));

            assertEquals("approved", jdbc.queryForObject(
                    "SELECT status FROM reservation WHERE id=?", String.class, created.getReservationId()));
            assertEquals(0, count("SELECT COUNT(*) FROM usage_record WHERE reservation_id=?", created.getReservationId()));
            assertEquals("submitted", rentalService.detail(created.getId()).getStatus());
        } finally {
            jdbc.execute("ALTER TABLE external_rental DROP CHECK chk_test_block_handover");
        }
    }

    private static RentalDTO.Create sampleCreate(String contractNo) {
        RentalDTO.Create dto = new RentalDTO.Create();
        dto.setExternalOrg("星辰光电科技");
        dto.setContactName("王经理");
        dto.setContactPhone("13800138000");
        dto.setContractNo(contractNo);
        dto.setAmount(new BigDecimal("2500.00"));
        dto.setLabId(1L);
        dto.setDate(BusinessTime.today().plusDays(3).toString());
        dto.setStartTime("09:00");
        dto.setEndTime("11:00");
        dto.setPurpose("光学联合测试");
        dto.setParticipants(4);
        return dto;
    }

    private static void login(Long id, String role) {
        User u = new User();
        u.setId(id);
        u.setRole(role);
        u.setRealName("管理员" + id);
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
