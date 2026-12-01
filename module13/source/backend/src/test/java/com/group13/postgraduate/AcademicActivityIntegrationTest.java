package com.group13.postgraduate;

import java.net.*;
import java.net.http.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import javax.sql.DataSource;
import com.fasterxml.jackson.databind.*;
import com.group13.postgraduate.common.auth.account.LocalAccountSeeder;
import com.group13.postgraduate.modules.m1.model.dto.AcademicActivityRequest;
import com.group13.postgraduate.modules.m1.model.entity.StudentReference;
import com.group13.postgraduate.modules.m1.repository.AcademicActivityRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

/** 真实HTTP + JDBC；两个独立H2内存库，只作为自动回归，不冒充云MySQL联调。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "DB_URL=jdbc:h2:mem:activity-auth;MODE=MySQL;DB_CLOSE_DELAY=-1", "DB_USERNAME=sa", "DB_PASSWORD=",
    "CLOUD_DB_URL=jdbc:h2:mem:activity-business;MODE=MySQL;DB_CLOSE_DELAY=-1", "CLOUD_DB_USER=sa", "CLOUD_DB_PASSWORD=" })
@ActiveProfiles({"auth-mysql", "cloud-mysql"})
class AcademicActivityIntegrationTest {
    static final String BASE = "/api/m1/academic-activities";
    @LocalServerPort int port;
    @Autowired @Qualifier("accountDataSource") DataSource accounts;
    @Autowired @Qualifier("businessDataSource") DataSource business;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper mapper;
    @Autowired AcademicActivityRepository repository;
    JdbcTemplate auth;
    JdbcTemplate db;

    @BeforeEach void prepare() {
        auth = new JdbcTemplate(accounts); db = new JdbcTemplate(business);
        auth.execute("DROP ALL OBJECTS"); db.execute("DROP ALL OBJECTS"); // 仅上方明确声明的隔离H2内存库。
        new ResourceDatabasePopulator(new FileSystemResource("database/auth/001-account-schema.sql")).execute(accounts);
        new ResourceDatabasePopulator(new FileSystemResource("database/m1/001-academic-activity.sql")).execute(business);
        new ResourceDatabasePopulator(new FileSystemResource("database/m1/005-supervisor-selection.sql")).execute(business);
        new LocalAccountSeeder(accounts, passwords, "admin123").run(new DefaultApplicationArguments());
    }
    class Browser {
        final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
        HttpResponse<String> send(String method, String path, String body, String token) throws Exception {
            var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
            if (token != null) b.header("X-CSRF-TOKEN", token);
            if (body != null) b.header("Content-Type", "application/json");
            return client.send(b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        }
        JsonNode data(HttpResponse<String> r) throws Exception { return mapper.readTree(r.body()).path("data"); }
        String csrf() throws Exception { return data(send("GET", "/api/auth/csrf", null, null)).path("token").asText(); }
        HttpResponse<String> mutate(String method, String path, String body) throws Exception { return send(method, path, body, csrf()); }
        Browser login(String name) throws Exception {
            assertEquals(200, mutate("POST", "/api/auth/login", mapper.writeValueAsString(Map.of("username", name, "password", "admin123"))).statusCode());
            return this;
        }
        String create() throws Exception {
            var r = mutate("POST", BASE, input("管理科学前沿讲座"));
            assertEquals(200, r.statusCode(), r.body());
            return data(r).path("activityRecordId").asText();
        }
    }
    String input(String title) throws Exception {
        return mapper.writeValueAsString(Map.of("activityTitle", title, "activityType", "LECTURE",
            "activityDate", "2026-01-02", "participationRole", "ATTENDEE", "languageCode", "ZH", "recordText", "学习了管理科学的研究方法。"));
    }

    @Test void studentCrudPersistsAndOwnershipComesFromServer() throws Exception {
        var s = new Browser().login("student-a");
        var forged = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.readTree(input("管理科学前沿讲座"));
        forged.put("studentId", "M202441094"); forged.put("unitId", "OTHER"); forged.put("role", "ADMIN");
        var created = s.mutate("POST", BASE, forged.toString());
        assertEquals(200, created.statusCode());
        String id = s.data(created).path("activityRecordId").asText();
        assertTrue(id.matches("M105\\d{10}"));
        assertEquals("M202441093", s.data(created).path("studentId").asText());
        assertEquals("SEM", db.queryForObject("SELECT unit_id FROM academic_activity_record WHERE activity_record_id = ?", String.class, id));
        // 换一个浏览器会话仍从JDBC查回，不依赖页面或业务内存。
        var second = new Browser().login("student-a");
        assertEquals(1, second.data(second.send("GET", BASE, null, null)).size());
        assertEquals(200, second.mutate("PUT", BASE + "/" + id, input("修改后的讲座名称")).statusCode());
        assertEquals("修改后的讲座名称", second.data(second.send("GET", BASE + "/" + id, null, null)).path("activityTitle").asText());
        assertEquals(200, second.mutate("DELETE", BASE + "/" + id, null).statusCode());
        assertEquals(404, second.send("GET", BASE + "/" + id, null, null).statusCode());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM academic_activity_record", Integer.class));
        assertEquals(0, auth.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_name = 'ACADEMIC_ACTIVITY_RECORD'", Integer.class));
    }
    @Test void otherStudentCannotReadUpdateDeleteOrFilterToAnotherOwner() throws Exception {
        var a = new Browser().login("student-a"); String id = a.create();
        var b = new Browser().login("student-b");
        assertEquals(0, b.data(b.send("GET", BASE, null, null)).size());
        assertEquals(403, b.send("GET", BASE + "?studentId=M202441093", null, null).statusCode());
        assertEquals(403, b.send("GET", BASE + "/" + id, null, null).statusCode());
        assertEquals(403, b.mutate("PUT", BASE + "/" + id, input("越权修改")).statusCode());
        assertEquals(403, b.mutate("DELETE", BASE + "/" + id, null).statusCode());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM academic_activity_record", Integer.class));
    }
    @Test void teachersOnlyReadCurrentlySupervisedStudentsAndCannotWrite() throws Exception {
        String id = new Browser().login("student-a").create();
        var teacher = new Browser().login("teacher-a");
        assertEquals(1, teacher.data(teacher.send("GET", BASE + "/students", null, null)).size());
        assertEquals(1, teacher.data(teacher.send("GET", BASE, null, null)).size());
        assertEquals(200, teacher.send("GET", BASE + "/" + id, null, null).statusCode());
        var unrelated = new Browser().login("teacher-b");
        assertEquals(0, unrelated.data(unrelated.send("GET", BASE, null, null)).size());
        assertEquals(403, unrelated.send("GET", BASE + "/" + id, null, null).statusCode());
        for (String method : List.of("POST", "PUT", "DELETE"))
            assertEquals(403, teacher.mutate(method, method.equals("POST") ? BASE : BASE + "/" + id, method.equals("DELETE") ? null : input("老师写入")).statusCode());
        auth.update("UPDATE scaffold_auth_guidance SET active = FALSE WHERE teacher_id = 'E202600001'");
        assertEquals(0, teacher.data(teacher.send("GET", BASE, null, null)).size());
        assertEquals(403, teacher.send("GET", BASE + "/" + id, null, null).statusCode());
    }
    @Test void adminNeedsBothModuleScopeAndMatchingRecordSnapshotAndRemainsReadOnly() throws Exception {
        String id = new Browser().login("student-a").create();
        new Browser().login("student-b").create();
        var admin = new Browser().login("admin");
        assertEquals(2, admin.data(admin.send("GET", BASE, null, null)).size());
        assertEquals(1, admin.data(admin.send("GET", BASE + "?studentId=M202441093", null, null)).size());
        assertEquals(403, admin.mutate("POST", BASE, input("管理员登记")).statusCode());
        assertEquals(403, admin.mutate("DELETE", BASE + "/" + id, null).statusCode());
        db.update("UPDATE academic_activity_record SET batch_id = '2025' WHERE activity_record_id = ?", id);
        assertEquals(1, admin.data(admin.send("GET", BASE, null, null)).size());
        assertEquals(403, admin.send("GET", BASE + "/" + id, null, null).statusCode());
        auth.update("DELETE FROM scaffold_auth_scope WHERE user_id = 'local-admin' AND module = 'M1'");
        assertEquals(0, admin.data(admin.send("GET", BASE, null, null)).size());
        assertEquals(403, admin.send("GET", BASE + "?studentId=M202441093", null, null).statusCode());
    }
    @Test void invalidContentMissingCsrfAndRevokedPermissionNeverWrite() throws Exception {
        assertEquals(401, new Browser().send("GET", BASE, null, null).statusCode());
        var s = new Browser().login("student-a");
        assertEquals(403, s.send("POST", BASE, input("无CSRF"), null).statusCode());
        for (String invalid : List.of("{}", input(" "), input("a".repeat(301)),
                input("未来活动").replace("2026-01-02", "2999-01-01"),
                input("错误类型").replace("LECTURE", "UNKNOWN"), input("错误日期").replace("2026-01-02", "2026-02-30"))) {
            assertEquals(400, s.mutate("POST", BASE, invalid).statusCode());
        }
        auth.update("DELETE FROM scaffold_auth_permission WHERE user_id = 'local-student-a' AND permission = 'ACADEMIC_ACTIVITY_WRITE'");
        assertEquals(403, s.mutate("POST", BASE, input("撤销授权")).statusCode());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM academic_activity_record", Integer.class));
        auth.update("DELETE FROM scaffold_auth_permission WHERE user_id = 'local-student-a' AND permission = 'ACADEMIC_ACTIVITY_READ'");
        assertEquals(403, s.send("GET", BASE, null, null).statusCode());
    }
    @Test void databaseFailureReturnsUsefulErrorAndDoesNotPretendToSave() throws Exception {
        var s = new Browser().login("student-a");
        db.execute("DROP TABLE academic_activity_record");
        var r = s.mutate("POST", BASE, input("无法保存"));
        assertEquals(503, r.statusCode());
        assertEquals("ACTIVITY_STORE_UNAVAILABLE", mapper.readTree(r.body()).path("code").asText());
        assertFalse(r.body().contains("INSERT"));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM m1_business_sequence", Integer.class));
    }
    @Test void numberingIsUniqueDuringConcurrentSavesAndRollsBackWithFailedInsert() throws Exception {
        var student = new StudentReference("M202441093", "小明同学", "SEM", "2024");
        var valid = new AcademicActivityRequest("讲座", "LECTURE", LocalDate.of(2026,1,2), "ATTENDEE", "ZH", "活动收获");
        try (var executor = Executors.newFixedThreadPool(4)) {
            var work = new ArrayList<Future<String>>();
            for (int i = 0; i < 12; i++) work.add(executor.submit(() -> repository.create(student, valid).activityRecordId()));
            var ids = new HashSet<String>();
            for (var f : work) assertTrue(ids.add(f.get(15, TimeUnit.SECONDS)));
            assertEquals(12, ids.size());
        }
        assertThrows(org.springframework.dao.DataAccessException.class, () -> repository.create(student,
                new AcademicActivityRequest("x".repeat(301), "LECTURE", LocalDate.of(2026,1,2), "ATTENDEE", "ZH", "收获")));
        assertEquals(12, db.queryForObject("SELECT current_value FROM m1_business_sequence", Integer.class));
        assertEquals(12, db.queryForObject("SELECT COUNT(*) FROM academic_activity_record", Integer.class));
    }
}
