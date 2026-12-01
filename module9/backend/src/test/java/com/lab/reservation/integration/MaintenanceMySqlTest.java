package com.lab.reservation.integration;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.config.MyBatisMetaHandler;
import com.lab.reservation.dto.maintenance.ConsumableDTO;
import com.lab.reservation.dto.maintenance.FaultDTO;
import com.lab.reservation.dto.maintenance.ScrapDTO;
import com.lab.reservation.entity.LabClosure;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.*;
import com.lab.reservation.mapper.maintenance.*;
import com.lab.reservation.security.LoginUser;
import com.lab.reservation.service.EquipmentStateService;
import com.lab.reservation.service.VenueService;
import com.lab.reservation.service.maintenance.*;
import com.lab.reservation.vo.maintenance.ConsumableStockVO;
import com.lab.reservation.vo.maintenance.FaultVO;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.*;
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
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 组员4 日常运维真实 MySQL 集成测试（默认禁用）。
 * 启用方式：独立 MySQL 监听 127.0.0.1:13317，root 空密码，
 * -Dlab.mysql.url=jdbc:mysql://127.0.0.1:13317/lab_rules_test
 */
@EnabledIfSystemProperty(named = "lab.mysql.url",
        matches = "jdbc:mysql://127\\.0\\.0\\.1:13317/lab_rules_test.*")
class MaintenanceMySqlTest {

    static DriverManagerDataSource ds;
    static JdbcTemplate jdbc;
    static DataSourceTransactionManager tm;
    static VenueService venues;
    static FaultService faults;
    static ScrapService scraps;
    static ConsumableService consumables;
    static MaterialRequestService materials;

    @BeforeAll
    static void setup() throws Exception {
        String url = System.getProperty("lab.mysql.url");
        DriverManagerDataSource server = new DriverManagerDataSource(
                url.replace("/lab_rules_test", "/mysql"), "root", "");
        JdbcTemplate admin = new JdbcTemplate(server);
        admin.execute("DROP DATABASE IF EXISTS lab_maintenance_test");
        admin.execute("CREATE DATABASE lab_maintenance_test");
        String testUrl = url.replace("/lab_rules_test", "/lab_maintenance_test");
        ds = new DriverManagerDataSource(testUrl, "root", "");
        jdbc = new JdbcTemplate(ds);
        tm = new DataSourceTransactionManager(ds);

        String schema = Files.readString(Path.of("src/main/resources/schema.sql"))
                .replace("lab_reservation", "lab_maintenance_test");
        String migration = Files.readString(
                        Path.of("src/main/resources/migrations/2026-11-24-team4-maintenance.sql"));
        try (Connection connection = ds.getConnection()) {
            ScriptUtils.executeSqlScript(connection,
                    new ByteArrayResource(schema.getBytes(StandardCharsets.UTF_8)));
        }
        // 迁移脚本必须可重复执行
        for (int i = 0; i < 2; i++) {
            try (Connection connection = ds.getConnection()) {
                ScriptUtils.executeSqlScript(connection,
                        new ByteArrayResource(migration.getBytes(StandardCharsets.UTF_8)));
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
        Class<?>[] mappers = {ReservationMapper.class, UserMapper.class, EquipmentMapper.class,
                LabMapper.class, LabClosureMapper.class, EquipmentStateRecordMapper.class,
                FaultReportMapper.class, FaultActionLogMapper.class, EquipmentScrapMapper.class,
                ConsumableStockMapper.class, ConsumableMovementMapper.class, MaterialRequestMapper.class};
        for (Class<?> mapper : mappers) built.getConfiguration().addMapper(mapper);
        SqlSessionTemplate session = new SqlSessionTemplate(built);

        ReservationMapper reservations = session.getMapper(ReservationMapper.class);
        UserMapper users = session.getMapper(UserMapper.class);
        EquipmentMapper equipment = session.getMapper(EquipmentMapper.class);
        LabMapper labs = session.getMapper(LabMapper.class);
        LabClosureMapper closures = session.getMapper(LabClosureMapper.class);
        EquipmentStateRecordMapper stateRecords = session.getMapper(EquipmentStateRecordMapper.class);

        venues = transactional(new VenueService(labs, equipment, reservations, closures));
        EquipmentStateService states = transactional(new EquipmentStateService(
                equipment, labs, reservations, stateRecords, venues));
        faults = transactional(new FaultService(session.getMapper(FaultReportMapper.class),
                session.getMapper(FaultActionLogMapper.class), equipment, labs, users, states, venues));
        scraps = transactional(new ScrapService(session.getMapper(EquipmentScrapMapper.class),
                equipment, labs, users, states));
        consumables = transactional(new ConsumableService(
                session.getMapper(ConsumableStockMapper.class),
                session.getMapper(ConsumableMovementMapper.class), users));
        materials = transactional(new MaterialRequestService(
                session.getMapper(MaterialRequestMapper.class), users));
    }

    @SuppressWarnings("unchecked")
    static <T> T transactional(T target) {
        ProxyFactory proxy = new ProxyFactory(target);
        proxy.addAdvice(new TransactionInterceptor(tm, new AnnotationTransactionAttributeSource()));
        return (T) proxy.getProxy();
    }

    @BeforeEach
    void seed() {
        for (String table : new String[]{"fault_action_log", "fault_report", "equipment_scrap",
                "consumable_movement", "consumable_stock", "material_request",
                "equipment_state_record", "lab_closure", "usage_record", "reservation",
                "equipment", "lab", "sys_user"}) {
            jdbc.update("DELETE FROM " + table);
        }
        jdbc.update("INSERT INTO sys_user(id,username,password,real_name,email,phone,role,status) "
                + "VALUES(1,'admin','x','管理员','a@x','1','admin','active'),"
                + "(2,'teacher','x','张老师','t@x','2','teacher','active'),"
                + "(3,'student','x','李同学','s@x','3','student','active'),"
                + "(4,'student2','x','王同学','s2@x','4','student','active')");
        jdbc.update("INSERT INTO lab(id,name,location,building,floor,room_number,manager_id,capacity) "
                + "VALUES(10,'电子实验室','理工楼','A',1,'101',2,20)");
        jdbc.update("INSERT INTO equipment(id,name,model,serial_number,category,lab_id,status) "
                + "VALUES(20,'示波器','M-1','S-1','电子设备',10,'available'),"
                + "(21,'旧设备','M-2','S-2','电子设备',10,'available')");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---------- helpers ----------

    private void login(long id, String role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setRealName("用户" + id);
        user.setStatus("active");
        LoginUser principal = new LoginUser(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private String equipmentStatus(long equipmentId) {
        return jdbc.queryForObject("SELECT status FROM equipment WHERE id=?", String.class, equipmentId);
    }

    private int count(String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    private FaultDTO.Submit submitDto(long equipmentId, String description) {
        FaultDTO.Submit dto = new FaultDTO.Submit();
        dto.setEquipmentId(equipmentId);
        dto.setDescription(description);
        return dto;
    }

    private FaultDTO.Triage triageDto(String severity) {
        FaultDTO.Triage dto = new FaultDTO.Triage();
        dto.setSeverity(severity);
        return dto;
    }

    private FaultDTO.Repair repairDto(String vendor) {
        FaultDTO.Repair dto = new FaultDTO.Repair();
        dto.setVendor(vendor);
        return dto;
    }

    private FaultDTO.Complete completeDto(String note) {
        FaultDTO.Complete dto = new FaultDTO.Complete();
        dto.setRepairNote(note);
        return dto;
    }

    private FaultDTO.Accept acceptDto(boolean success, String note) {
        FaultDTO.Accept dto = new FaultDTO.Accept();
        dto.setSuccess(success);
        dto.setNote(note);
        return dto;
    }

    private void driveToAwaiting(Long faultId) {
        faults.triage(faultId, triageDto("high"));
        faults.startRepair(faultId, repairDto("厂商A"));
        faults.completeRepair(faultId, completeDto("更换主板"));
    }

    // ---------- tests ----------

    @Test
    @DisplayName("重复报修只发生一次状态变更，最后一条验收后才恢复设备")
    void repeatedFaultsTransitionOnceAndRestoreAfterLastAcceptance() {
        login(1L, "admin");
        FaultVO first = faults.submit(submitDto(20L, "设备异响"));
        FaultVO second = faults.submit(submitDto(20L, "屏幕不亮"));

        assertEquals(1, count("SELECT COUNT(*) FROM equipment_state_record WHERE equipment_id=20"));
        assertEquals("maintenance", equipmentStatus(20L));

        driveToAwaiting(first.getId());
        faults.accept(first.getId(), acceptDto(true, "第一台验收通过"));
        assertEquals("maintenance", equipmentStatus(20L), "仍有未结报修时不能恢复设备");

        driveToAwaiting(second.getId());
        faults.accept(second.getId(), acceptDto(true, "第二台验收通过"));
        assertEquals("available", equipmentStatus(20L));
        assertEquals(2, count("SELECT COUNT(*) FROM fault_action_log WHERE action='closed'"));
    }

    @Test
    @DisplayName("验收失败回到维修中并保留维修记录")
    void acceptanceFailureReturnsToRepairing() {
        login(1L, "admin");
        FaultVO fault = faults.submit(submitDto(20L, "设备异响"));
        driveToAwaiting(fault.getId());

        FaultVO result = faults.accept(fault.getId(), acceptDto(false, "仍有异响"));

        assertEquals("repairing", result.getStatus());
        assertEquals("更换主板", result.getRepairNote());
        assertNull(result.getAcceptanceNote());
        assertEquals("maintenance", equipmentStatus(20L));
    }

    @Test
    @DisplayName("报废记录写入失败时设备状态与审计同步回滚")
    void scrapInsertFailureRollsBackStateAndAudit() {
        login(1L, "admin");
        ScrapDTO.Create dto = new ScrapDTO.Create();
        dto.setHandoverNo("H".repeat(150)); // 超出 handover_no VARCHAR(100)
        dto.setReason("设备老化");

        assertThrows(DataAccessException.class, () -> scraps.scrap(21L, dto));

        assertEquals("available", equipmentStatus(21L));
        assertEquals(0, count("SELECT COUNT(*) FROM equipment_state_record WHERE equipment_id=21"));
        assertEquals(0, count("SELECT COUNT(*) FROM equipment_scrap"));
    }

    @Test
    @DisplayName("有活跃预约时报废被公共规则拒绝且状态不变")
    void scrapWithActiveReservationKeepsState() {
        jdbc.update("INSERT INTO reservation(lab_id,equipment_id,source_type,user_id,date,start_time,end_time,purpose,status) "
                + "VALUES(10,21,'student',3,'2030-01-01','09:00','10:00','测试','approved')");
        login(1L, "admin");
        ScrapDTO.Create dto = new ScrapDTO.Create();
        dto.setHandoverNo("HY-100");
        dto.setReason("设备老化");

        BusinessException error = assertThrows(BusinessException.class, () -> scraps.scrap(21L, dto));

        assertEquals(ErrorCode.EQUIPMENT_RESERVED.getCode(), error.getCode());
        assertEquals("available", equipmentStatus(21L));
        assertEquals(0, count("SELECT COUNT(*) FROM equipment_scrap"));
        assertEquals(0, count("SELECT COUNT(*) FROM equipment_state_record WHERE equipment_id=21"));
    }

    @Test
    @DisplayName("报废成功后重复办理返回8005")
    void duplicateScrapAfterSuccessRejected() {
        login(1L, "admin");
        ScrapDTO.Create dto = new ScrapDTO.Create();
        dto.setHandoverNo("HY-101");
        dto.setReason("设备老化");
        scraps.scrap(21L, dto);

        BusinessException error = assertThrows(BusinessException.class, () -> scraps.scrap(21L, dto));

        assertEquals(MaintenanceErrors.SCRAP_DUPLICATE, error.getCode());
        assertEquals("scrapped", equipmentStatus(21L));
        assertEquals(1, count("SELECT COUNT(*) FROM equipment_scrap"));
    }

    @Test
    @DisplayName("两线程并发出库时库存不为负且成功流水与成功次数一致")
    void concurrentStockOutNeverNegative() throws Exception {
        login(1L, "admin");
        ConsumableDTO.Create create = new ConsumableDTO.Create();
        create.setName("丁腈手套");
        create.setUnit("盒");
        create.setQuantity(1);
        create.setWarningThreshold(1);
        ConsumableStockVO stock = consumables.create(create);

        ConsumableDTO.StockChange change = new ConsumableDTO.StockChange();
        change.setQuantity(1);
        change.setReason("并发出库");

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Integer> task = () -> {
                login(1L, "admin");
                start.await();
                try {
                    consumables.stockOut(stock.getId(), change);
                    return 200;
                } catch (BusinessException error) {
                    return error.getCode();
                }
            };
            Future<Integer> a = executor.submit(task);
            Future<Integer> b = executor.submit(task);
            start.countDown();
            List<Integer> outcomes = List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));

            assertEquals(1, outcomes.stream().filter(code -> code == 200).count());
            assertEquals(1, outcomes.stream()
                    .filter(code -> code == MaintenanceErrors.STOCK_INSUFFICIENT).count());
        } finally {
            executor.shutdownNow();
        }
        assertEquals(0, jdbc.queryForObject("SELECT quantity FROM consumable_stock WHERE id=?",
                Integer.class, stock.getId()));
        assertEquals(1, count("SELECT COUNT(*) FROM consumable_movement WHERE stock_id=? AND reason='并发出库'",
                stock.getId()));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COALESCE(SUM(change_quantity),0) FROM consumable_movement WHERE stock_id=?",
                Integer.class, stock.getId()));
    }

    @Test
    @DisplayName("封闭与预约冲突时不抢占且不丢失报修")
    void closureConflictKeepsFault() {
        jdbc.update("INSERT INTO reservation(lab_id,source_type,user_id,date,start_time,end_time,purpose,status) "
                + "VALUES(10,'student',3,'2030-03-01','09:00','10:00','测试','approved')");
        login(1L, "admin");
        FaultVO fault = faults.submit(submitDto(20L, "设备异响"));
        FaultDTO.Closure closure = new FaultDTO.Closure();
        closure.setStartAt(LocalDateTime.of(2030, 3, 1, 9, 0));
        closure.setEndAt(LocalDateTime.of(2030, 3, 1, 10, 0));
        closure.setReason("维修设备");

        BusinessException error = assertThrows(BusinessException.class,
                () -> faults.createClosure(fault.getId(), closure));

        assertEquals(ErrorCode.LAB_CLOSURE_CONFLICT.getCode(), error.getCode());
        assertEquals(1, count("SELECT COUNT(*) FROM fault_report WHERE id=?", fault.getId()));
        assertNull(jdbc.queryForObject("SELECT closure_id FROM fault_report WHERE id=?",
                Long.class, fault.getId()));
        assertEquals(0, count("SELECT COUNT(*) FROM lab_closure"));
    }

    @Test
    @DisplayName("验收只取消本报修关联的封闭，不影响其他封闭")
    void acceptanceCancelsOnlyOwnClosure() {
        login(1L, "admin");
        FaultVO fault = faults.submit(submitDto(21L, "设备异响"));
        FaultDTO.Closure own = new FaultDTO.Closure();
        own.setStartAt(LocalDateTime.of(2030, 1, 1, 0, 0));
        own.setEndAt(LocalDateTime.of(2030, 1, 1, 1, 0));
        own.setReason("维修设备");
        faults.createClosure(fault.getId(), own);
        LabClosure other = venues.createClosure(10L, LocalDateTime.of(2030, 1, 2, 0, 0),
                LocalDateTime.of(2030, 1, 2, 1, 0), "其他原因");

        driveToAwaiting(fault.getId());
        faults.accept(fault.getId(), acceptDto(true, "验收通过"));

        Long ownClosureId = jdbc.queryForObject("SELECT closure_id FROM fault_report WHERE id=?",
                Long.class, fault.getId());
        assertEquals("cancelled", jdbc.queryForObject(
                "SELECT status FROM lab_closure WHERE id=?", String.class, ownClosureId));
        assertEquals("active", jdbc.queryForObject(
                "SELECT status FROM lab_closure WHERE id=?", String.class, other.getId()));
        assertEquals("available", equipmentStatus(21L));
    }

    @Test
    @DisplayName("日常运维独立演示数据可在真实 MySQL 上重复幂等导入")
    void demoSqlLoadsIdempotently() throws Exception {
        String demoSql = Files.readString(Path.of("src/test/resources/team4/team4-demo.sql"));
        try (Connection connection = ds.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ByteArrayResource(demoSql.getBytes(StandardCharsets.UTF_8)));
            ScriptUtils.executeSqlScript(connection, new ByteArrayResource(demoSql.getBytes(StandardCharsets.UTF_8)));
        }
        assertEquals(2, count("SELECT COUNT(*) FROM fault_report WHERE id BETWEEN 9001 AND 9009"));
        assertEquals(1, count("SELECT COUNT(*) FROM equipment_scrap WHERE id BETWEEN 9001 AND 9009"));
        assertEquals(2, count("SELECT COUNT(*) FROM consumable_stock WHERE id BETWEEN 9001 AND 9009"));
        assertEquals(3, count("SELECT COUNT(*) FROM material_request WHERE id BETWEEN 9001 AND 9009"));
    }
}
