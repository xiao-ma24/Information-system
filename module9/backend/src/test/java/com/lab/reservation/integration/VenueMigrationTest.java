package com.lab.reservation.integration;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.core.io.ByteArrayResource;
import java.sql.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named="lab.mysql.url",matches="jdbc:mysql://127[.]0[.]0[.]1:13317/lab_rules_test.*")
class VenueMigrationTest {
    DriverManagerDataSource ds;
    JdbcTemplate jdbc;
    @BeforeEach void legacyDatabase() throws Exception {
        DriverManagerDataSource server=new DriverManagerDataSource("jdbc:mysql://127.0.0.1:13317/mysql","root","");
        JdbcTemplate admin=new JdbcTemplate(server);
        admin.execute("DROP DATABASE IF EXISTS lab_migration_test");admin.execute("CREATE DATABASE lab_migration_test");
        ds=new DriverManagerDataSource("jdbc:mysql://127.0.0.1:13317/lab_migration_test","root","");jdbc=new JdbcTemplate(ds);
        String schema=Files.readString(Path.of("src/test/resources/legacy-schema.sql")).replace("lab_reservation","lab_migration_test");
        try(Connection c=ds.getConnection()){ScriptUtils.executeSqlScript(c,new ByteArrayResource(schema.getBytes(StandardCharsets.UTF_8)));}
        jdbc.update("INSERT INTO sys_user(id,username,password,real_name,email,phone,role,status) VALUES(1,'test','x','Test','test@example.com','1','student','active')");
        jdbc.update("INSERT INTO lab(id,name,location,building,floor,room_number,manager_id) VALUES(1,'Lab','here','A',1,'101',1)");
        jdbc.update("INSERT INTO equipment(id,name,lab_id) VALUES(1,'A',1),(2,'B',1)");
    }
    void oldBooking(int id,int device,String start,String end) {
        jdbc.update("INSERT INTO reservation(id,user_id,equipment_id,date,start_time,end_time,purpose) VALUES(?,1,?,'2030-01-01',?,?,'test')",id,device,start,end);
    }
    void migrate() throws Exception {
        String sql=Files.readString(Path.of("src/main/resources/migrations/2026-11-21-venue-reservations.sql"))
                .replaceAll("(?m)^DELIMITER.*$","");
        try(Connection c=ds.getConnection();Statement statement=c.createStatement()) {
            for(String command:sql.split("\\$\\$")) if(!command.isBlank()) {
                boolean result=statement.execute(command);
                while(result||statement.getUpdateCount()!=-1) {
                    if(result)try(ResultSet rows=statement.getResultSet()){while(rows.next()) { /* consume diagnostics */ }}
                    result=statement.getMoreResults();
                }
            }
        }
    }
    int hasLabColumn() {return jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema='lab_migration_test' AND table_name='reservation' AND column_name='lab_id'",Integer.class);}
    @Test void migrationBackfillsAndCanRunTwice() throws Exception {
        oldBooking(1,1,"09:00","10:00");
        jdbc.update("INSERT INTO usage_record(reservation_id,equipment_id,user_id) VALUES(1,1,1)");
        migrate();migrate();
        String shared=Files.readString(Path.of("src/main/resources/migrations/2026-11-21-shared-business-base.sql"));
        try(Connection c=ds.getConnection()) {
            ScriptUtils.executeSqlScript(c,new ByteArrayResource(shared.getBytes(StandardCharsets.UTF_8)));
            ScriptUtils.executeSqlScript(c,new ByteArrayResource(shared.getBytes(StandardCharsets.UTF_8)));
        }
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM reschedule_request",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM equipment_config",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM equipment_state_record",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT lab_id FROM reservation WHERE id=1",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT lab_id FROM usage_record",Integer.class));
        assertEquals("student",jdbc.queryForObject("SELECT source_type FROM reservation",String.class));
        assertEquals(0,jdbc.queryForObject("SELECT booking_permission FROM sys_user WHERE id=1",Integer.class));
        jdbc.update("INSERT INTO reservation(lab_id,source_type,user_id,date,start_time,end_time,purpose) VALUES(1,'student',1,'2030-01-02','09:00','10:00','venue only')");
    }
    @Test void overlappingLegacyBookingsStopBeforePermanentDdl() throws Exception {
        oldBooking(1,1,"09:00","11:00");oldBooking(2,2,"10:00","12:00");
        SQLException failure=assertThrows(SQLException.class,this::migrate);
        assertEquals("45000",failure.getSQLState());assertEquals(0,hasLabColumn());
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM reservation",Integer.class));
    }
    @Test void missingLabStopsWithoutDeletingHistory() throws Exception {
        oldBooking(1,999,"09:00","10:00");
        assertEquals("45000",assertThrows(SQLException.class,this::migrate).getSQLState());
        assertEquals(0,hasLabColumn());assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM reservation",Integer.class));
    }
    @Test void orphanUsageStopsBeforePermanentDdl() throws Exception {
        jdbc.update("INSERT INTO usage_record(reservation_id,equipment_id,user_id) VALUES(999,1,1)");
        assertEquals("45000",assertThrows(SQLException.class,this::migrate).getSQLState());assertEquals(0,hasLabColumn());
    }

    @Test void malformedLegacyTimesStopBeforeAlteringTables() throws Exception {
        oldBooking(1,1,"9:00","10:00");
        assertEquals("45000",assertThrows(SQLException.class,this::migrate).getSQLState());assertEquals(0,hasLabColumn());
    }
}
