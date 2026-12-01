package com.lab.reservation.integration;

import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.lab.reservation.common.*;
import com.lab.reservation.dto.ReservationDTO;
import com.lab.reservation.entity.*;
import com.lab.reservation.mapper.*;
import com.lab.reservation.service.*;
import com.lab.reservation.service.impl.*;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.interceptor.*;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Opt-in tests against a disposable local server, never the application database. */
@EnabledIfSystemProperty(named="lab.mysql.url", matches="jdbc:mysql://127\\.0\\.0\\.1:13317/lab_rules_test.*")
class MySqlRulesTest {
    static DriverManagerDataSource ds;
    static JdbcTemplate jdbc;
    static DataSourceTransactionManager tm;
    static ReservationMapper reservations;
    static UserMapper users;
    static EquipmentMapper equipment;
    static LabMapper labs;
    static CreditRecordMapper credits;
    static LabClosureMapper closures;
    static UsageRecordMapper usages;
    static RescheduleRequestMapper changeMapper;
    static EquipmentConfigMapper configMapper;
    static EquipmentStateRecordMapper stateMapper;
    static OrderEventMapper eventMapper;
    RescheduleService changes;
    EquipmentStateService stateService;
    ResourceService resources;
    OrderService realOrders;
    VenueService venues;
    RuleService rules;
    ReservationService bookings;
    CreditService credit;
    @BeforeAll static void setup() throws Exception {
        String url = System.getProperty("lab.mysql.url");
        DriverManagerDataSource server = new DriverManagerDataSource(url.replace("/lab_rules_test", "/mysql"), "root", "");
        new JdbcTemplate(server).execute("DROP DATABASE IF EXISTS lab_rules_test");
        new JdbcTemplate(server).execute("CREATE DATABASE lab_rules_test");
        ds = new DriverManagerDataSource(url, "root", "");
        jdbc = new JdbcTemplate(ds); tm = new DataSourceTransactionManager(ds);
        String schema = Files.readString(Path.of("src/main/resources/schema.sql"))
                .replace("lab_reservation", "lab_rules_test");
        try (Connection c = ds.getConnection()) {
            ScriptUtils.executeSqlScript(c, new ByteArrayResource(schema.getBytes(StandardCharsets.UTF_8)));
        }
        com.baomidou.mybatisplus.core.MybatisConfiguration config = new com.baomidou.mybatisplus.core.MybatisConfiguration();
        config.setMapUnderscoreToCamelCase(true);
        com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor pagination=new com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor();
        pagination.addInnerInterceptor(new com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor(com.baomidou.mybatisplus.annotation.DbType.MYSQL));
        config.addInterceptor(pagination);
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(ds); factory.setConfiguration(config);
        factory.setGlobalConfig(new com.baomidou.mybatisplus.core.config.GlobalConfig()
                .setDbConfig(new com.baomidou.mybatisplus.core.config.GlobalConfig.DbConfig())
                .setMetaObjectHandler(new com.lab.reservation.config.MyBatisMetaHandler()));
        SqlSessionFactory built = factory.getObject();
        for (Class<?> mapper : new Class<?>[]{ReservationMapper.class, UserMapper.class, EquipmentMapper.class, LabMapper.class, CreditRecordMapper.class, LabClosureMapper.class, UsageRecordMapper.class, RescheduleRequestMapper.class, EquipmentConfigMapper.class, EquipmentStateRecordMapper.class, OrderEventMapper.class})
            built.getConfiguration().addMapper(mapper);
        SqlSessionTemplate session = new SqlSessionTemplate(built);
        reservations=session.getMapper(ReservationMapper.class); users=session.getMapper(UserMapper.class);
        equipment=session.getMapper(EquipmentMapper.class); labs=session.getMapper(LabMapper.class);
        credits=session.getMapper(CreditRecordMapper.class);closures=session.getMapper(LabClosureMapper.class);usages=session.getMapper(UsageRecordMapper.class);
        changeMapper=session.getMapper(RescheduleRequestMapper.class);configMapper=session.getMapper(EquipmentConfigMapper.class);
        stateMapper=session.getMapper(EquipmentStateRecordMapper.class);eventMapper=session.getMapper(OrderEventMapper.class);
    }
    static <T> T transactional(T target) {
        ProxyFactory proxy = new ProxyFactory(target);
        proxy.addAdvice(new TransactionInterceptor(tm, new AnnotationTransactionAttributeSource()));
        return (T)proxy.getProxy();
    }
    @BeforeEach void seed() {
        for (String table : new String[]{"reschedule_request", "equipment_config", "equipment_state_record", "order_event", "credit_record", "lab_closure", "usage_record", "reservation", "equipment", "lab", "sys_user"}) jdbc.update("DELETE FROM " + table);
        for (long id : new long[]{1,2}) jdbc.update("INSERT INTO sys_user(id,username,password,real_name,email,phone,role,status) VALUES(?,?,'x','Test','test@example.com','1','student','active')",id,"test"+id);
        jdbc.update("INSERT INTO lab(id,name,location,building,floor,room_number,manager_id,capacity) VALUES(1,'Lab','here','A',1,'101',1,20)");
        for (long id : new long[]{1,2}) jdbc.update("INSERT INTO equipment(id,name,lab_id) VALUES(?,'Device',1)",id);
        jdbc.update("UPDATE sys_user SET grade=3,booking_permission=1");
        venues=transactional(new VenueService(labs,equipment,reservations,closures));
        rules=mock(RuleService.class);
        bookings=transactional(new ReservationServiceImpl(reservations,users,equipment,labs,rules,mock(OrderService.class),venues));
        credit=transactional(new CreditServiceImpl(credits,users));
        realOrders=new OrderServiceImpl(reservations,eventMapper,users,equipment,labs,mock(NotificationProjector.class),changeMapper);
        changes=transactional(new RescheduleService(changeMapper,reservations,users,venues,rules,realOrders));
        stateService=transactional(new EquipmentStateService(equipment,labs,reservations,stateMapper,venues));
        resources=transactional(new ResourceService(labs,equipment,configMapper,new LabServiceImpl(labs,users,equipment,reservations,closures,changeMapper,venues),stateService));
    }
    ReservationDTO.CreateRequest request(long device, String start, String end) {
        ReservationDTO.CreateRequest r = new ReservationDTO.CreateRequest();
        r.setEquipmentId(device); r.setDate(BusinessTime.today().plusDays(1).toString());
        r.setStartTime(start); r.setEndTime(end); r.setPurpose("integration test"); r.setParticipants(1);return r;
    }
    List<Integer> race(Callable<Integer> a, Callable<Integer> b) throws Exception {
        ExecutorService executor=Executors.newFixedThreadPool(2); CountDownLatch start=new CountDownLatch(1);
        try {
            Future<Integer> x=executor.submit(()->{start.await();return a.call();});
            Future<Integer> y=executor.submit(()->{start.await();return b.call();});start.countDown();
            return List.of(x.get(15,TimeUnit.SECONDS),y.get(15,TimeUnit.SECONDS));
        } finally {executor.shutdownNow();}
    }
    int book(long user, long device, String start, String end) {
        try { bookings.createReservation(user,request(device,start,end));return 200; }
        catch (BusinessException e) {return e.getCode();}
    }
    @Test void sameLabDifferentEquipmentOverlapsHaveExactlyOneWinner() throws Exception {
        List<Integer> outcomes=race(()->book(1,1,"09:00","11:00"),()->book(2,2,"10:00","12:00"));
        assertEquals(1,Collections.frequency(outcomes,200));
        assertEquals(1,Collections.frequency(outcomes,ErrorCode.TIME_SLOT_CONFLICT.getCode()));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM reservation",Integer.class));
    }
    @Test void quotaIsEnforcedAcrossDifferentDevices() throws Exception {
        ReservationRule rule=new ReservationRule();rule.setMinCreditScore(0);rule.setMaxDuration(4);
        rule.setMaxAdvanceDays(14);rule.setMaxActiveReservations(1);
        when(rules.findMatchingRule(any(),any(),any())).thenReturn(rule);
        List<Integer> outcomes=race(()->book(1,1,"09:00","10:00"),()->book(1,2,"11:00","12:00"));
        assertEquals(1,Collections.frequency(outcomes,200));
        assertEquals(1,Collections.frequency(outcomes,ErrorCode.MAX_RESERVATION_EXCEEDED.getCode()));
    }
    @Test void creditUpdatesAreAtomicAndNeverNegative() throws Exception {
        assertEquals(List.of(200,200),race(()->{for(int i=0;i<10;i++)credit.adjustCredit(1L,1,"a");return 200;},
                ()->{for(int i=0;i<10;i++)credit.adjustCredit(1L,1,"b");return 200;}));
        assertEquals(120,jdbc.queryForObject("SELECT credit_score FROM sys_user WHERE id=1",Integer.class));
        credit.adjustCredit(1L,-1000,"floor");
        assertEquals(0,jdbc.queryForObject("SELECT credit_score FROM sys_user WHERE id=1",Integer.class));
    }
    @Test void rollbackRestoresDataAndSuppressesExternalEffects() {
        AtomicInteger sent=new AtomicInteger();
        assertThrows(IllegalStateException.class,()->new TransactionTemplate(tm).execute(status->{
            credit.adjustCredit(1L,10,"rollback");AfterCommit.run(sent::incrementAndGet);throw new IllegalStateException("rollback");
        }));
        assertEquals(100,jdbc.queryForObject("SELECT credit_score FROM sys_user WHERE id=1",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM credit_record",Integer.class));
        assertEquals(0,sent.get());
        new TransactionTemplate(tm).execute(status->{AfterCommit.run(sent::incrementAndGet);return null;});
        assertEquals(1,sent.get());
    }

    @Test void venueOnlyBookingSupportsQueryOrderAndUsageLifecycle() throws Exception {
        ReservationDTO.CreateRequest r=request(1,"09:00","10:00");r.setLabId(1L);r.setEquipmentId(null);r.setAdvisor("Advisor");
        com.lab.reservation.vo.ReservationVO result=bookings.createReservation(1L,r);
        assertEquals(1L,result.getLabId());assertNull(result.getEquipmentId());assertEquals("Lab",result.getLabName());
        assertFalse(venues.availability(1L,r.getDate(),"09:00","10:00").isAvailable());
        assertTrue(venues.availability(1L,r.getDate(),"10:00","11:00").isAvailable());
    }
    @Test void qualificationAndSourceCannotBeBypassed() {
        jdbc.update("UPDATE sys_user SET grade=2 WHERE id=1");
        assertEquals(ErrorCode.GRADE_NOT_ALLOWED.getCode(),book(1,1,"09:00","10:00"));
        jdbc.update("UPDATE sys_user SET grade=3,booking_permission=0 WHERE id=1");
        assertEquals(ErrorCode.BOOKING_PERMISSION_DENIED.getCode(),book(1,1,"09:00","10:00"));
        ReservationDTO.CreateRequest r=request(1,"09:00","10:00");r.setSourceType("teaching");
        assertEquals(ErrorCode.SOURCE_TYPE_INVALID.getCode(),assertThrows(BusinessException.class,()->bookings.createReservation(1L,r)).getCode());
        jdbc.update("UPDATE sys_user SET booking_permission=1 WHERE id=1");
        jdbc.update("UPDATE lab SET lab_type='research' WHERE id=1");
        assertEquals(ErrorCode.LAB_TYPE_INVALID.getCode(),book(1,1,"09:00","10:00"));
    }
    void authenticateStudent() {
        User student=new User();student.setId(1L);student.setRole("student");
        com.lab.reservation.security.LoginUser login=new com.lab.reservation.security.LoginUser(student);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
            new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(login,null,login.getAuthorities()));
    }
    void authenticateAdmin() {
        User admin=new User();admin.setId(1L);admin.setRole("admin");
        com.lab.reservation.security.LoginUser login=new com.lab.reservation.security.LoginUser(admin);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
            new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(login,null,login.getAuthorities()));
    }
    @AfterEach void clearAuthentication(){org.springframework.security.core.context.SecurityContextHolder.clearContext();}
    @Test void closureAndBookingRaceCannotBothSucceed() throws Exception {
        authenticateAdmin();
        java.time.LocalDate day=BusinessTime.today().plusDays(1);
        List<Integer> outcomes=race(()->book(2,1,"09:00","11:00"),()->{
            authenticateAdmin();try{venues.createClosure(1L,day.atTime(10,0),day.atTime(12,0),"maintenance");return 200;}
            catch(BusinessException e){return e.getCode();}finally{clearAuthentication();}
        });
        assertEquals(1,Collections.frequency(outcomes,200));
        assertEquals(1,Collections.frequency(outcomes,ErrorCode.LAB_CLOSURE_CONFLICT.getCode()));
    }
    @Test void cancellationReleasesClosureWithoutChangingLabStatus() {
        authenticateAdmin();java.time.LocalDate day=BusinessTime.today().plusDays(1);
        LabClosure c=venues.createClosure(1L,day.atTime(9,0),day.atTime(11,0),"repair");
        assertFalse(venues.availability(1L,day.toString(),"09:30","10:00").isAvailable());
        venues.cancelClosure(c.getId());
        assertTrue(venues.availability(1L,day.toString(),"09:30","10:00").isAvailable());
        assertEquals("open",jdbc.queryForObject("SELECT status FROM lab WHERE id=1",String.class));
    }
    @Test void wrongEquipmentLabIsRejected() {
        jdbc.update("INSERT INTO lab(id,name,location,building,floor,room_number,manager_id) VALUES(2,'Other','here','B',1,'102',1)");
        ReservationDTO.CreateRequest r=request(1,"09:00","10:00");r.setLabId(2L);
        assertEquals(ErrorCode.EQUIPMENT_LAB_MISMATCH.getCode(),assertThrows(BusinessException.class,()->bookings.createReservation(1L,r)).getCode());
    }

    @Test void venueOnlyBookingCanBeReviewedAndUsedManually() {
        ReservationDTO.CreateRequest r=request(1,"09:00","10:00");r.setLabId(1L);r.setEquipmentId(null);r.setAdvisor("Advisor");
        Long id=bookings.createReservation(1L,r).getId();
        ReviewService review=transactional(new ReviewServiceImpl(reservations,users,equipment,labs,mock(OrderService.class),rules,venues));
        com.lab.reservation.dto.ReviewDTO.ReviewRequest approval=new com.lab.reservation.dto.ReviewDTO.ReviewRequest();
        approval.setReservationId(id);approval.setAction("approve");review.submitReview(2L,approval);
        assertEquals("approved",jdbc.queryForObject("SELECT status FROM reservation WHERE id=?",String.class,id));
        jdbc.update("UPDATE reservation SET date=?,start_time='00:00',end_time='23:59' WHERE id=?",BusinessTime.today(),id);
        jdbc.update("UPDATE lab SET open_time='00:00',close_time='23:59' WHERE id=1");
        authenticateStudent();
        UsageService usage=transactional(new UsageServiceImpl(usages,reservations,equipment,users,labs,venues,credit,mock(OrderService.class),mock(SseService.class)));
        com.lab.reservation.dto.UsageDTO.ActionRequest action=new com.lab.reservation.dto.UsageDTO.ActionRequest();
        action.setReservationId(id);action.setAction("check-in");usage.submitAction(1L,action);
        assertEquals(1,jdbc.queryForObject("SELECT lab_id FROM usage_record WHERE reservation_id=?",Integer.class,id));
        assertNull(jdbc.queryForObject("SELECT equipment_id FROM usage_record WHERE reservation_id=?",Long.class,id));
        action.setAction("check-out");usage.submitAction(1L,action);
        assertEquals("completed",jdbc.queryForObject("SELECT status FROM reservation WHERE id=?",String.class,id));
        assertNotNull(jdbc.queryForObject("SELECT check_out_time FROM usage_record WHERE reservation_id=?",java.sql.Timestamp.class,id));
    }
    @Test void venueOnlyBookingWorksThroughAutomaticLifecycle() {
        ReservationDTO.CreateRequest r=request(1,"09:00","10:00");r.setLabId(1L);r.setEquipmentId(null);r.setAdvisor("Advisor");
        Long id=bookings.createReservation(1L,r).getId();
        jdbc.update("UPDATE reservation SET status='approved',date=?,start_time='00:00',end_time='23:59' WHERE id=?",BusinessTime.today(),id);
        jdbc.update("UPDATE lab SET open_time='00:00',close_time='23:59' WHERE id=1");
        com.lab.reservation.scheduler.ReservationSchedulerHelper helper=transactional(
            new com.lab.reservation.scheduler.ReservationSchedulerHelper(reservations,equipment,usages,mock(OrderService.class),venues));
        assertTrue(helper.processCheckIn(reservations.selectById(id),BusinessTime.now()));
        assertTrue(helper.processCheckOut(reservations.selectById(id),BusinessTime.now().plusHours(1)));
        assertEquals("completed",jdbc.queryForObject("SELECT status FROM reservation WHERE id=?",String.class,id));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM usage_record WHERE reservation_id=?",Integer.class,id));
    }
    @Test void ordinaryUpdateFailurePreservesOriginalPendingSlot() {
        authenticateStudent();
        Long first=bookings.createReservation(1L,request(1,"09:00","10:00")).getId();
        bookings.createReservation(2L,request(2,"11:00","12:00"));
        assertEquals(ErrorCode.TIME_SLOT_CONFLICT.getCode(),assertThrows(BusinessException.class,
            ()->bookings.updateReservation(first,request(1,"11:00","12:00"))).getCode());
        assertEquals("09:00",jdbc.queryForObject("SELECT start_time FROM reservation WHERE id=?",String.class,first));
        bookings.updateReservation(first,request(1,"13:00","14:00"));
        assertTrue(venues.availability(1L,BusinessTime.today().plusDays(1).toString(),"09:00","10:00").isAvailable());
    }
    @Test void sanitizedCalendarDoesNotExposeOwnersOrContracts() {
        bookings.createReservation(1L,request(1,"09:00","10:00"));
        java.util.Map<String,Object> row=venues.calendar(1L,BusinessTime.today().toString(),BusinessTime.today().plusDays(2).toString()).get(0);
        assertEquals(java.util.Set.of("type","sourceType","startAt","endAt"),row.keySet());
    }
    @Test void freshSchemaAndDemoDataLoadTogether() throws Exception {
        // Separate schema so this test does not affect the lifecycle fixtures.
        jdbc.execute("DROP DATABASE IF EXISTS lab_demo_test");
        jdbc.execute("CREATE DATABASE lab_demo_test");
        DriverManagerDataSource demo=new DriverManagerDataSource("jdbc:mysql://127.0.0.1:13317/lab_demo_test","root","");
        String schema=Files.readString(Path.of("src/main/resources/schema.sql")).replace("lab_reservation","lab_demo_test");
        try(Connection c=demo.getConnection()) {
            ScriptUtils.executeSqlScript(c,new ByteArrayResource(schema.getBytes(StandardCharsets.UTF_8)));
            String data=Files.readString(Path.of("src/main/resources/data.sql")).replace("lab_reservation","lab_demo_test");
            ScriptUtils.executeSqlScript(c,new ByteArrayResource(data.getBytes(StandardCharsets.UTF_8)));
        }
        assertEquals(0,new JdbcTemplate(demo).queryForObject("SELECT COUNT(*) FROM reservation WHERE lab_id IS NULL",Integer.class));
        jdbc.execute("DROP DATABASE lab_demo_test");
    }

    @Test void teacherTeachingAndExternalSourcesUseDeclaredLabTypes() {
        jdbc.update("UPDATE sys_user SET role='teacher' WHERE id=1");
        jdbc.update("UPDATE lab SET lab_type='teaching' WHERE id=1");
        assertEquals(ErrorCode.LAB_TYPE_INVALID.getCode(),book(1,1,"09:00","10:00"));
        ReservationDTO.CreateRequest lesson=request(1,"09:00","10:00");lesson.setSourceType("teaching");
        lesson.setCourseName("Physics");lesson.setCourseTeacher("Teacher");lesson.setWeekNo(1);
        assertEquals("approved",bookings.createReservation(1L,lesson).getStatus());
        ReservationDTO.CreateRequest external=request(1,"11:00","12:00");external.setSourceType("external");
        assertEquals(ErrorCode.SOURCE_TYPE_INVALID.getCode(),assertThrows(BusinessException.class,
            ()->bookings.createReservation(1L,external)).getCode());
        jdbc.update("UPDATE sys_user SET role='admin' WHERE id=1");
        assertEquals(ErrorCode.LAB_TYPE_INVALID.getCode(),assertThrows(BusinessException.class,
            ()->bookings.createReservation(1L,external)).getCode());
        jdbc.update("UPDATE lab SET lab_type='shared' WHERE id=1");
        assertEquals("external",bookings.createReservation(1L,external).getSourceType());
    }
    @Test void approvingModifiedTimesCannotOverlapAnotherDeviceInSameLab() {
        Long id=bookings.createReservation(1L,request(1,"09:00","10:00")).getId();
        bookings.createReservation(2L,request(2,"11:00","12:00"));
        ReviewService review=transactional(new ReviewServiceImpl(reservations,users,equipment,labs,mock(OrderService.class),rules,venues));
        com.lab.reservation.dto.ReviewDTO.ReviewRequest request=new com.lab.reservation.dto.ReviewDTO.ReviewRequest();
        request.setReservationId(id);request.setAction("modify");request.setModifiedStartTime("11:00");request.setModifiedEndTime("12:00");
        assertEquals(ErrorCode.TIME_SLOT_CONFLICT.getCode(),assertThrows(BusinessException.class,()->review.submitReview(2L,request)).getCode());
        assertEquals("09:00",jdbc.queryForObject("SELECT start_time FROM reservation WHERE id=?",String.class,id));
        assertEquals("pending",jdbc.queryForObject("SELECT status FROM reservation WHERE id=?",String.class,id));
    }

    @Test void historicalLabNameDoesNotFollowReassignedDevice() {
        Long id=bookings.createReservation(1L,request(1,"09:00","10:00")).getId();
        jdbc.update("INSERT INTO lab(id,name,location,building,floor,room_number,manager_id) VALUES(2,'Other','there','B',1,'102',1)");
        jdbc.update("UPDATE equipment SET lab_id=2 WHERE id=1");
        authenticateStudent();
        assertEquals("Lab",bookings.getReservation(id).getLabName());
    }

    Long approvedBooking() {
        Long id=bookings.createReservation(1L,request(1,"09:00","10:00")).getId();
        jdbc.update("UPDATE reservation SET status='approved' WHERE id=?",id);return id;
    }
    com.lab.reservation.dto.RescheduleDTO.Create newTime(String start,String end) {
        com.lab.reservation.dto.RescheduleDTO.Create q=new com.lab.reservation.dto.RescheduleDTO.Create();
        q.setLabId(1L);q.setDate(BusinessTime.today().plusDays(1).toString());q.setStartTime(start);q.setEndTime(end);q.setReason("change time");return q;
    }
    com.lab.reservation.dto.RescheduleDTO.Review decision(String action) {
        com.lab.reservation.dto.RescheduleDTO.Review d=new com.lab.reservation.dto.RescheduleDTO.Review();d.setAction(action);return d;
    }
    @Test void rescheduleKeepsOldSlotUntilApprovalAndThenReplacesIt() {
        Long id=approvedBooking();authenticateStudent();
        RescheduleRequest q=changes.submit(id,newTime("11:00","12:00"));
        assertFalse(venues.availability(1L,q.getDate().toString(),"09:00","10:00").isAvailable());
        assertTrue(venues.availability(1L,q.getDate().toString(),"11:00","12:00").isAvailable());
        authenticateAdmin();changes.review(q.getId(),decision("approve"));
        assertEquals("approved",changeMapper.selectById(q.getId()).getStatus());
        assertTrue(venues.availability(1L,q.getDate().toString(),"09:00","10:00").isAvailable());
        assertFalse(venues.availability(1L,q.getDate().toString(),"11:00","12:00").isAvailable());
        assertEquals("approved",reservations.selectById(id).getStatus());
    }
    @Test void approvalRechecksTargetAndFailurePreservesBothRecords() {
        Long id=approvedBooking();authenticateStudent();RescheduleRequest q=changes.submit(id,newTime("11:00","12:00"));
        bookings.createReservation(2L,request(2,"11:00","12:00"));authenticateAdmin();
        assertEquals(ErrorCode.TIME_SLOT_CONFLICT.getCode(),assertThrows(BusinessException.class,
            ()->changes.review(q.getId(),decision("approve"))).getCode());
        assertEquals("09:00",reservations.selectById(id).getStartTime());assertEquals("pending",changeMapper.selectById(q.getId()).getStatus());
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM order_event WHERE action='reschedule-request'",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM order_event WHERE action='reschedule-approve'",Integer.class));
    }
    @Test void rejectWithdrawAndDuplicateRequestKeepOriginalBooking() {
        Long id=approvedBooking();authenticateStudent();RescheduleRequest q=changes.submit(id,newTime("11:00","12:00"));
        assertEquals(ErrorCode.RESCHEDULE_PENDING.getCode(),assertThrows(BusinessException.class,()->changes.submit(id,newTime("13:00","14:00"))).getCode());
        changes.withdraw(q.getId());assertEquals("withdrawn",changeMapper.selectById(q.getId()).getStatus());
        RescheduleRequest second=changes.submit(id,newTime("13:00","14:00"));authenticateAdmin();changes.review(second.getId(),decision("reject"));
        assertEquals("09:00",reservations.selectById(id).getStartTime());assertEquals("rejected",changeMapper.selectById(second.getId()).getStatus());
    }
    @Test void twoApprovalsCannotApplySameChangeTwice() throws Exception {
        Long id=approvedBooking();authenticateStudent();RescheduleRequest q=changes.submit(id,newTime("11:00","12:00"));
        Callable<Integer> approve=()->{authenticateAdmin();try{changes.review(q.getId(),decision("approve"));return 200;}
            catch(BusinessException e){return e.getCode();}finally{clearAuthentication();}};
        List<Integer> outcomes=race(approve,approve);assertEquals(1,Collections.frequency(outcomes,200));
        assertEquals(1,Collections.frequency(outcomes,ErrorCode.RESCHEDULE_PROCESSED.getCode()));
    }
    @Test void otherStudentCannotChangeOrReviewBooking() {
        Long id=approvedBooking();authenticateStudent();RescheduleRequest q=changes.submit(id,newTime("11:00","12:00"));
        assertEquals(ErrorCode.FORBIDDEN.getCode(),assertThrows(BusinessException.class,()->changes.review(q.getId(),decision("approve"))).getCode());
        User u=new User();u.setId(2L);u.setRole("student");com.lab.reservation.security.LoginUser login=new com.lab.reservation.security.LoginUser(u);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(login,null,login.getAuthorities()));
        assertEquals(ErrorCode.FORBIDDEN.getCode(),assertThrows(BusinessException.class,()->changes.submit(id,newTime("13:00","14:00"))).getCode());
        assertEquals(ErrorCode.FORBIDDEN.getCode(),assertThrows(BusinessException.class,()->changes.withdraw(q.getId())).getCode());
    }
    @Test void originalCancellationMakesPendingChangeObsolete() {
        Long id=approvedBooking();authenticateStudent();RescheduleRequest q=changes.submit(id,newTime("11:00","12:00"));
        ReservationService actual=transactional(new ReservationServiceImpl(reservations,users,equipment,labs,rules,realOrders,venues));
        actual.cancelReservation(id,1L);assertEquals("obsolete",changeMapper.selectById(q.getId()).getStatus());
    }
    @Test void configsAreReplaceableAndSearchCombinesAllFilters() {
        authenticateAdmin();com.lab.reservation.dto.ResourceDTO.Config config=new com.lab.reservation.dto.ResourceDTO.Config();
        config.setOs("Linux");config.setSoftware("Python");resources.configure(1L,config);
        com.lab.reservation.dto.ResourceDTO.Query query=new com.lab.reservation.dto.ResourceDTO.Query();query.setConfigKeyword("Python");
        query.setLabType("shared");query.setCapacityMin(20);query.setStatus("open");
        assertEquals(1,resources.search(query).getTotal());query.setCapacityMin(21);assertEquals(0,resources.search(query).getTotal());
        config.setSoftware(null);resources.configure(1L,config);assertNull(resources.get(1L).getSoftware());
        resources.deleteConfig(1L);assertNull(resources.get(1L));
    }
    @Test void equipmentRecoveryDoesNotEraseActiveUsageAndScrapIsTerminal() {
        authenticateAdmin();stateService.transition(1L,"maintenance","fault");
        Long id=bookings.createReservation(1L,request(2,"09:00","10:00")).getId();
        jdbc.update("UPDATE reservation SET equipment_id=1,status='in-use' WHERE id=?",id);
        assertEquals("in-use",stateService.transition(1L,"available","accepted repair").getToStatus());
        stateService.transition(1L,"maintenance","repeat fault");
        assertEquals(ErrorCode.EQUIPMENT_RESERVED.getCode(),assertThrows(BusinessException.class,()->stateService.transition(1L,"scrapped","disposal")).getCode());
        jdbc.update("UPDATE reservation SET status='completed' WHERE id=?",id);
        stateService.transition(1L,"scrapped","disposal");
        assertEquals(ErrorCode.EQUIPMENT_STATE_INVALID.getCode(),assertThrows(BusinessException.class,()->stateService.transition(1L,"available","undo")).getCode());
    }
    @Test void businessRecordAndEquipmentTransitionRollbackTogether() {
        authenticateAdmin();assertThrows(IllegalStateException.class,()->new TransactionTemplate(tm).execute(tx->{
            stateService.transition(1L,"maintenance","fault");throw new IllegalStateException("business failed");}));
        assertEquals("available",equipment.selectById(1L).getStatus());assertEquals(0,stateMapper.selectCount(null));
    }
    @Test void nonManagerCannotChangeDeviceStateOrConfiguration() {
        authenticateStudent();assertEquals(ErrorCode.FORBIDDEN.getCode(),assertThrows(BusinessException.class,
            ()->stateService.transition(1L,"maintenance","fault")).getCode());
        assertEquals(ErrorCode.FORBIDDEN.getCode(),assertThrows(BusinessException.class,
            ()->resources.configure(1L,new com.lab.reservation.dto.ResourceDTO.Config())).getCode());
    }

    @Test void applicationStartsWithSharedBaseWiring() {
        try(org.springframework.context.ConfigurableApplicationContext app=
                new org.springframework.boot.builder.SpringApplicationBuilder(com.lab.reservation.LabReservationApplication.class)
                .run("--server.address=127.0.0.1","--server.port=0",
                    "--spring.datasource.url=jdbc:mysql://127.0.0.1:13317/lab_rules_test",
                    "--spring.datasource.username=root","--spring.datasource.password=",
                    "--spring.sql.init.mode=never","--spring.main.banner-mode=off",
                    "--jwt.secret=integration-test-only-secret-at-least-256-bits-long")) {
            assertNotNull(app.getBean(RescheduleService.class));assertNotNull(app.getBean(ResourceService.class));
            assertNotNull(app.getBean(EquipmentStateService.class));
        }
    }

    @Test void resourceDeletionCannotOrphanBookingOrAuditHistory() {
        authenticateAdmin();approvedBooking();
        EquipmentService devices=transactional(new EquipmentServiceImpl(equipment,labs,reservations,venues,configMapper,stateMapper,changeMapper));
        LabService labService=transactional(new LabServiceImpl(labs,users,equipment,reservations,closures,changeMapper,venues));
        assertEquals(ErrorCode.RESOURCE_REFERENCED.getCode(),assertThrows(BusinessException.class,()->devices.deleteEquipment(1L)).getCode());
        assertEquals(ErrorCode.RESOURCE_REFERENCED.getCode(),assertThrows(BusinessException.class,()->labService.deleteLab(1L)).getCode());
        stateService.transition(2L,"maintenance","audit");
        assertEquals(ErrorCode.RESOURCE_REFERENCED.getCode(),assertThrows(BusinessException.class,()->devices.deleteEquipment(2L)).getCode());
    }

    @Test void rescheduleCanMoveAcrossLabsAndClearSpecifiedDevice() {
        Long id=approvedBooking();authenticateStudent();
        jdbc.update("INSERT INTO lab(id,name,location,building,floor,room_number,manager_id) VALUES(2,'Other','there','B',1,'102',1)");
        com.lab.reservation.dto.RescheduleDTO.Create target=newTime("11:00","12:00");target.setLabId(2L);
        RescheduleRequest q=changes.submit(id,target);authenticateAdmin();changes.review(q.getId(),decision("approve"));
        Reservation changed=reservations.selectById(id);assertEquals(2L,changed.getLabId());assertNull(changed.getEquipmentId());
        assertTrue(venues.availability(1L,target.getDate(),"09:00","10:00").isAvailable());
        assertFalse(venues.availability(2L,target.getDate(),"11:00","12:00").isAvailable());
    }
    @Test void concurrentDifferentRequestsCannotApproveSameTarget() throws Exception {
        Long one=approvedBooking();Long two=bookings.createReservation(2L,request(2,"13:00","14:00")).getId();
        jdbc.update("UPDATE reservation SET status='approved' WHERE id=?",two);
        authenticateAdmin();RescheduleRequest a=changes.submit(one,newTime("11:00","12:00"));
        RescheduleRequest b=changes.submit(two,newTime("11:00","12:00"));
        java.util.function.Function<Long,Integer> approve=id->{authenticateAdmin();try{changes.review(id,decision("approve"));return 200;}
            catch(BusinessException e){return e.getCode();}finally{clearAuthentication();}};
        List<Integer> outcomes=race(()->approve.apply(a.getId()),()->approve.apply(b.getId()));
        assertEquals(1,Collections.frequency(outcomes,200));assertEquals(1,Collections.frequency(outcomes,ErrorCode.TIME_SLOT_CONFLICT.getCode()));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM reservation WHERE start_time='11:00'",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM reschedule_request WHERE status='pending'",Integer.class));
    }
    @Test void closureAddedAfterRequestBlocksApprovalWithoutReleasingOriginal() {
        Long id=approvedBooking();authenticateStudent();RescheduleRequest q=changes.submit(id,newTime("11:00","12:00"));
        authenticateAdmin();venues.createClosure(1L,q.getDate().atTime(11,0),q.getDate().atTime(12,0),"repair");
        assertEquals(ErrorCode.LAB_CLOSURE_CONFLICT.getCode(),assertThrows(BusinessException.class,
            ()->changes.review(q.getId(),decision("approve"))).getCode());
        assertEquals("09:00",reservations.selectById(id).getStartTime());assertEquals("pending",changeMapper.selectById(q.getId()).getStatus());
    }

    @Test void anotherAdminCanOperateExternalRentalUsageButNotStudentUsage() {
        jdbc.update("UPDATE sys_user SET role='admin' WHERE id IN (1,2)");
        ReservationDTO.CreateRequest request=request(1,"09:00","10:00");request.setSourceType("external");
        Long id=bookings.createReservation(1L,request).getId();
        jdbc.update("UPDATE reservation SET status='approved',date=?,start_time='00:00',end_time='23:59' WHERE id=?",BusinessTime.today(),id);
        jdbc.update("UPDATE lab SET open_time='00:00',close_time='23:59' WHERE id=1");
        User other=new User();other.setId(2L);other.setRole("admin");
        com.lab.reservation.security.LoginUser login=new com.lab.reservation.security.LoginUser(other);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(login,null,login.getAuthorities()));
        UsageService usage=transactional(new UsageServiceImpl(usages,reservations,equipment,users,labs,venues,credit,mock(OrderService.class),mock(SseService.class)));
        com.lab.reservation.dto.UsageDTO.ActionRequest action=new com.lab.reservation.dto.UsageDTO.ActionRequest();
        action.setReservationId(id);action.setAction("check-in");usage.submitAction(2L,action);
        action.setAction("check-out");usage.submitAction(2L,action);assertEquals("completed",reservations.selectById(id).getStatus());
        jdbc.update("UPDATE reservation SET source_type='student',status='approved' WHERE id=?",id);action.setAction("check-in");
        assertEquals(ErrorCode.FORBIDDEN.getCode(),assertThrows(BusinessException.class,()->usage.submitAction(2L,action)).getCode());
    }
}
