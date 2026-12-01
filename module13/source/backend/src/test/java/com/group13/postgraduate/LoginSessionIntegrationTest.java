package com.group13.postgraduate;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sql.DataSource;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.common.auth.account.LocalAccountSeeder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

/** 隔离的H2/MySQL兼容测试库；通过随机端口真实HTTP登录，不注入已认证身份。不是本地MySQL联调。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "DB_URL=jdbc:h2:mem:login-session;MODE=MySQL;DB_CLOSE_DELAY=-1", "DB_USERNAME=sa", "DB_PASSWORD=",
        "scaffold.auth.demo-switch=true" })
@ActiveProfiles({"auth-mysql", "scaffold-example"})
class LoginSessionIntegrationTest {
    private static final String PASSWORD = "admin123";
    private static final String PLAN = "/api/scaffold/m1/plans/example-plan-a";
    @LocalServerPort int port;
    @Autowired DataSource source;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper mapper;
    JdbcTemplate jdbc;

    @BeforeEach
    void prepareIsolatedDatabase() {
        jdbc = new JdbcTemplate(source);
        jdbc.execute("DROP ALL OBJECTS"); // 仅注解中明确的H2内存测试库。
        new ResourceDatabasePopulator(new FileSystemResource("database/auth/001-account-schema.sql")).execute(source);
        new LocalAccountSeeder(source, passwords, PASSWORD).run(new DefaultApplicationArguments());
    }

    private Browser browser() {
        return new Browser(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
    }
    private class Browser {
        final CookieManager cookies;
        final HttpClient http;
        Browser(CookieManager cookies) { this.cookies = cookies; http = HttpClient.newBuilder().cookieHandler(cookies).build(); }
        HttpResponse<String> send(String method, String path, String body, String token) throws Exception {
            var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
            if (token != null) builder.header("X-CSRF-TOKEN", token);
            if (body != null) builder.header("Content-Type", "application/json");
            builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
            return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        }
        JsonNode data(HttpResponse<String> response) throws Exception { return mapper.readTree(response.body()).path("data"); }
        String csrf() throws Exception {
            var response = send("GET", "/api/auth/csrf", null, null);
            assertEquals(200, response.statusCode());
            return data(response).path("token").asText();
        }
        HttpResponse<String> login(String name, String password) throws Exception {
            return send("POST", "/api/auth/login", mapper.writeValueAsString(java.util.Map.of("username", name, "password", password)), csrf());
        }
        void login(String name) throws Exception { assertEquals(200, login(name, PASSWORD).statusCode()); }
        String cookieId() { return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue(); }
    }

    @Test
    void realLoginRestoresIdentityAndNeverReturnsPasswordHash() throws Exception {
        var b = browser();
        var login = b.login("student-a", PASSWORD);
        assertEquals(200, login.statusCode());
        assertFalse(login.body().contains("password"));
        assertEquals("LOCAL_TEST", b.data(login).path("profile").path("source").asText());
        assertEquals("小明同学", b.data(login).path("profile").path("name").asText());
        assertEquals("经济管理学院", b.data(login).path("profile").path("department").asText());
        assertEquals("管理科学与工程", b.data(login).path("profile").path("major").asText());
        assertEquals("010-5550-1001", b.data(login).path("profile").path("phone").asText());
        var me = b.send("GET", "/api/auth/me", null, null);
        assertEquals(200, me.statusCode());
        assertEquals("M202441093", b.data(me).path("businessId").asText());
    }

    @Test
    void loginPayloadCannotSelectRoleOrBusinessIdentity() throws Exception {
        var b = browser();
        var response = b.send("POST", "/api/auth/login", "{\"username\":\"student-a\",\"password\":\""
                + PASSWORD + "\",\"role\":\"ADMIN\",\"businessId\":\"M202441094\"}", b.csrf());
        assertEquals(200, response.statusCode());
        assertEquals("STUDENT", b.data(response).path("role").asText());
        assertEquals("M202441093", b.data(response).path("businessId").asText());
    }

    @Test
    void loginRotatesSessionAndOldCsrfCannotModifyAuthenticatedSession() throws Exception {
        var b = browser();
        String oldToken = b.csrf();
        String oldId = b.cookieId();
        var login = b.send("POST", "/api/auth/login", "{\"username\":\"admin\",\"password\":\"" + PASSWORD + "\"}", oldToken);
        assertEquals(200, login.statusCode());
        assertNotEquals(oldId, b.cookieId());
        assertEquals(403, b.send("POST", "/api/auth/logout", "{}", oldToken).statusCode());
        assertEquals(200, b.send("POST", "/api/auth/logout", "{}", b.csrf()).statusCode());
    }

    @Test
    void loginRequiresCsrfAndValidInput() throws Exception {
        var b = browser();
        assertEquals(403, b.send("POST", "/api/auth/login", "{}", null).statusCode());
        var invalid = b.send("POST", "/api/auth/login", "{\"username\":\"\",\"password\":\"\"}", b.csrf());
        assertEquals(400, invalid.statusCode());
        assertTrue(mapper.readTree(invalid.body()).path("errors").has("username"));
    }

    @Test
    void wrongUnknownAndDisabledAccountsUseSameLoginError() throws Exception {
        var b = browser();
        var wrong = b.login("student-a", "incorrect");
        var missing = b.login("missing", "incorrect");
        jdbc.update("UPDATE scaffold_auth_account SET enabled = FALSE WHERE username = 'student-a'");
        var disabled = b.login("student-a", PASSWORD);
        assertEquals(401, wrong.statusCode());
        assertEquals(wrong.body(), missing.body());
        assertEquals(wrong.body(), disabled.body());
    }

    @Test
    void studentsOnlyReadTheirOwnRecordAndCannotForgeStoredOwnership() throws Exception {
        var a = browser(); a.login("student-a");
        var b = browser(); b.login("student-b");
        assertEquals(200, a.send("GET", PLAN, null, null).statusCode());
        assertEquals(403, b.send("GET", PLAN + "?role=ADMIN&studentId=M202441094", null, null).statusCode());
        assertEquals(200, b.send("GET", "/api/scaffold/m1/plans/example-plan-b", null, null).statusCode());
        assertEquals(403, a.send("POST", "/api/scaffold/m1/plans/preview", preview(), a.csrf()).statusCode());
    }

    @Test
    void teachersNeedAnActiveGuidanceRelationshipReadFromDatabase() throws Exception {
        var a = browser(); a.login("teacher-a");
        var b = browser(); b.login("teacher-b");
        assertEquals(200, a.send("GET", PLAN, null, null).statusCode());
        assertEquals(403, b.send("GET", PLAN, null, null).statusCode());
        jdbc.update("UPDATE scaffold_auth_guidance SET active = FALSE WHERE teacher_id = 'E202600001'");
        assertEquals(403, a.send("GET", PLAN, null, null).statusCode());
    }

    @Test
    void administratorScopeAndPermissionChangesAffectExistingSession() throws Exception {
        var a = browser(); a.login("admin");
        assertEquals(200, a.send("GET", PLAN, null, null).statusCode());
        assertEquals(200, a.send("GET", "/api/scaffold/m1/plans/example-plan-b", null, null).statusCode());
        jdbc.update("UPDATE scaffold_auth_scope SET batch_id = '2025' WHERE user_id = 'local-admin'");
        assertEquals(403, a.send("GET", PLAN, null, null).statusCode());
        jdbc.update("UPDATE scaffold_auth_scope SET batch_id = '2024' WHERE user_id = 'local-admin'");
        jdbc.update("DELETE FROM scaffold_auth_permission WHERE user_id = 'local-admin' AND permission = 'TRAINING_PLAN_READ'");
        assertEquals(403, a.send("GET", PLAN, null, null).statusCode());
    }

    @Test
    void disabledAccountLosesExistingSessionImmediately() throws Exception {
        var b = browser(); b.login("student-a");
        jdbc.update("UPDATE scaffold_auth_account SET enabled = FALSE WHERE username = 'student-a'");
        assertEquals(401, b.send("GET", "/api/auth/me", null, null).statusCode());
        assertEquals(401, b.send("GET", PLAN, null, null).statusCode());
    }

    @Test
    void logoutInvalidatesOldCookieAndRequiresCsrf() throws Exception {
        var b = browser(); b.login("student-a");
        String oldCookie = b.cookieId();
        assertEquals(403, b.send("POST", "/api/auth/logout", "{}", null).statusCode());
        assertEquals(200, b.send("POST", "/api/auth/logout", "{}", b.csrf()).statusCode());
        assertEquals(401, b.send("GET", "/api/auth/me", null, null).statusCode());
        var replay = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + PLAN))
                .header("Cookie", "JSESSIONID=" + oldCookie).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, replay.statusCode());
    }

    @Test
    void menusRespectTeacherResponsibilitiesAndAdministratorModules() throws Exception {
        var teacher = browser();
        var t = teacher.data(teacher.login("teacher-a", PASSWORD)).path("menus").toString();
        assertTrue(t.contains("scholarship"));
        assertTrue(t.contains("assistantships"));
        assertFalse(t.contains("honors"));
        assertFalse(t.contains("admission"));
        var b = browser();
        var data = b.data(b.login("admin", PASSWORD));
        assertEquals("研究生院管理员", data.path("profile").path("roleName").asText());
        assertEquals(5, data.path("menus").size());
        for (String name : List.of("training", "degree", "awards", "admission"))
            assertTrue(data.path("menus").toString().contains(name));
    }

    @Test
    void administratorPreviewRemainsExplicitlyUnpersisted() throws Exception {
        var b = browser(); b.login("admin");
        var response = b.send("POST", "/api/scaffold/m1/plans/preview", preview(), b.csrf());
        assertEquals(200, response.statusCode());
        assertFalse(b.data(response).path("persisted").asBoolean());
        assertEquals("SCAFFOLD_EXAMPLE", b.data(response).path("source").asText());
    }

    @Test
    void seederRefusesToOverwriteExistingAccountsAndPasswordsAreHashed() {
        String hash = jdbc.queryForObject("SELECT password_hash FROM scaffold_auth_account WHERE username = 'student-a'", String.class);
        assertNotEquals(PASSWORD, hash);
        assertTrue(passwords.matches(PASSWORD, hash));
        assertThrows(IllegalStateException.class,
                () -> new LocalAccountSeeder(source, passwords, PASSWORD).run(new DefaultApplicationArguments()));
        assertEquals(5, jdbc.queryForObject("SELECT COUNT(*) FROM scaffold_auth_account", Integer.class));
    }

    @Test
    void switchingAccountsReplacesServerIdentityAndPermissions() throws Exception {
        var b = browser(); b.login("student-a");
        String studentCookie = b.cookieId();
        var admin = b.data(b.login("admin", PASSWORD));
        assertEquals("ADMIN", admin.path("role").asText());
        assertTrue(admin.path("demoSwitchEnabled").asBoolean());
        assertNotEquals(studentCookie, b.cookieId());
        assertEquals(200, b.send("POST", "/api/scaffold/m1/plans/preview", preview(), b.csrf()).statusCode());
        b.login("teacher-a");
        assertEquals("TEACHER", b.data(b.send("GET", "/api/auth/me", null, null)).path("role").asText());
        assertEquals(403, b.send("POST", "/api/scaffold/m1/plans/preview", preview(), b.csrf()).statusCode());
        b.login("student-a");
        assertEquals("STUDENT", b.data(b.send("GET", "/api/auth/me", null, null)).path("role").asText());
        assertFalse(b.data(b.send("GET", "/api/auth/me", null, null)).path("menus").toString().contains("admission"));
    }

    private String preview() {
        return """
                {"studentId":"M202441093","unitId":"SEM","batchId":"2024","title":"测试预览","requiredCredits":30}
                """;
    }

    @Test
    void sqlAndJavaInitializationKeepTheSameProfilesAndRelationships() throws Exception {
        var profiles = jdbc.queryForList("""
                SELECT user_id, username, role, business_id, display_name, department, major, phone, data_source, unit_id, batch_id
                FROM scaffold_auth_account ORDER BY user_id
                """);
        var guidance = jdbc.queryForList("SELECT * FROM scaffold_auth_guidance ORDER BY teacher_id, student_id");
        var scopes = jdbc.queryForList("SELECT * FROM scaffold_auth_scope ORDER BY user_id, module, unit_id, batch_id");
        var permissions = jdbc.queryForList("SELECT * FROM scaffold_auth_permission ORDER BY user_id, permission");
        // H2不识别MySQL的START TRANSACTION；这里只转换事务语法，数据语句保持原样。
        var script = Files.readString(Path.of("database/auth/002-classroom-accounts.sql"))
                .replace("START TRANSACTION;", "SET AUTOCOMMIT FALSE;");
        var sql = new ResourceDatabasePopulator(new ByteArrayResource(script.getBytes(StandardCharsets.UTF_8)));
        sql.execute(source);
        sql.execute(source);
        assertEquals(profiles, jdbc.queryForList("""
                SELECT user_id, username, role, business_id, display_name, department, major, phone, data_source, unit_id, batch_id
                FROM scaffold_auth_account ORDER BY user_id
                """));
        assertEquals(guidance, jdbc.queryForList("SELECT * FROM scaffold_auth_guidance ORDER BY teacher_id, student_id"));
        assertEquals(scopes, jdbc.queryForList("SELECT * FROM scaffold_auth_scope ORDER BY user_id, module, unit_id, batch_id"));
        assertEquals(permissions, jdbc.queryForList("SELECT * FROM scaffold_auth_permission ORDER BY user_id, permission"));
        for (String hash : jdbc.queryForList("SELECT password_hash FROM scaffold_auth_account", String.class))
            assertTrue(passwords.matches(PASSWORD, hash));
    }
}
