package com.group13.postgraduate;

import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
import java.net.http.*;
import java.util.Map;
import java.util.List;
import java.util.concurrent.*;
import javax.sql.DataSource;
import com.fasterxml.jackson.databind.*;
import com.group13.postgraduate.common.auth.account.LocalAccountSeeder;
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

/** 真实HTTP和JDBC，使用两个隔离H2库；云MySQL另行联调。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "DB_URL=jdbc:h2:mem:supervisor-auth;MODE=MySQL;DB_CLOSE_DELAY=-1", "DB_USERNAME=sa", "DB_PASSWORD=",
    "CLOUD_DB_URL=jdbc:h2:mem:supervisor-business;MODE=MySQL;DB_CLOSE_DELAY=-1", "CLOUD_DB_USER=sa", "CLOUD_DB_PASSWORD=" })
@ActiveProfiles({"auth-mysql", "cloud-mysql"})
class SupervisorIntegrationTest {
    static final String BASE = "/api/m1/supervisors";
    @LocalServerPort int port;
    @Autowired @Qualifier("accountDataSource") DataSource accounts;
    @Autowired @Qualifier("businessDataSource") DataSource business;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper mapper;
    @Autowired com.group13.postgraduate.common.auth.GuidanceRelationshipService guidance;
    JdbcTemplate db;

    @BeforeEach void prepare() throws Exception {
        new JdbcTemplate(accounts).execute("DROP ALL OBJECTS");
        db = new JdbcTemplate(business); db.execute("DROP ALL OBJECTS");
        new ResourceDatabasePopulator(new FileSystemResource("database/auth/001-account-schema.sql")).execute(accounts);
        new LocalAccountSeeder(accounts, passwords, "admin123").run(new DefaultApplicationArguments());
        // H2不支持START TRANSACTION，数据语句与MySQL脚本保持相同；真实MySQL另行执行完整脚本。
        String demo = java.nio.file.Files.readString(java.nio.file.Path.of("database/auth/005-supervisor-demo-accounts.sql"))
                .replace("START TRANSACTION;", "").replace("COMMIT;", "");
        new ResourceDatabasePopulator(new org.springframework.core.io.ByteArrayResource(demo.getBytes(java.nio.charset.StandardCharsets.UTF_8))).execute(accounts);
        new ResourceDatabasePopulator(new FileSystemResource("database/m1/003-supervisor-public-profile.sql"),
                new org.springframework.core.io.ClassPathResource("m1/supervisor-fixture.sql"),
                new FileSystemResource("database/m1/005-supervisor-selection.sql"),
                new FileSystemResource("database/m1/013-supervisor-resume.sql")).execute(business);
        db.update("""
                INSERT INTO m1_supervisor_public_profile
                (teacher_id, name, department, major, title, supervisor_type, research_directions, email, phone, office, introduction, published, source)
                VALUES ('PRIVATE', '未发布导师', '不可见学院', '不可见专业', '不可见职称', '导师', '内部研究', 'private@example.org', '', '', '未发布简介', FALSE, 'TEST')
                """);
    }
    class Browser {
        final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
        HttpResponse<String> send(String method, String path, String body, String token) throws Exception {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
            if (token != null) request.header("X-CSRF-TOKEN", token);
            if (body != null) request.header("Content-Type", "application/json");
            return client.send(request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        }
        JsonNode data(HttpResponse<String> response) throws Exception { return mapper.readTree(response.body()).path("data"); }
        String csrf() throws Exception { return data(send("GET", "/api/auth/csrf", null, null)).path("token").asText(); }
        Browser login(String username) throws Exception {
            var response = send("POST", "/api/auth/login", mapper.writeValueAsString(Map.of("username", username,
                    "password", "admin123")), csrf());
            assertEquals(200, response.statusCode(), response.body()); return this;
        }
        HttpResponse<String> get(String path) throws Exception { return send("GET", path, null, null); }
        HttpResponse<String> post(String path, Object input) throws Exception { return send("POST", path, mapper.writeValueAsString(input), csrf()); }
        HttpResponse<String> upload(String teacherId) throws Exception {
            return upload(teacherId, "resume.pdf", "%PDF-1.4\nresume\n%%EOF".getBytes(StandardCharsets.US_ASCII));
        }
        HttpResponse<String> upload(String teacherId, String fileName, byte[] bytes) throws Exception {
            String boundary = "SupervisorResumeBoundary";
            var body = new ByteArrayOutputStream();
            if (teacherId != null) body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"teacherId\"\r\n\r\n" + teacherId + "\r\n").getBytes(StandardCharsets.UTF_8));
            if (fileName != null) {
                body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"resume\"; filename=\"" + fileName + "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                body.write(bytes); body.write("\r\n".getBytes(StandardCharsets.US_ASCII));
            }
            body.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));
            return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + BASE + "/applications"))
                    .header("X-CSRF-TOKEN", csrf()).header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build(), HttpResponse.BodyHandlers.ofString());
        }
        HttpResponse<byte[]> download(String id) throws Exception {
            return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + BASE + "/applications/" + id + "/resume")).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
        }
        String apply(String teacherId) throws Exception {
            var response = upload(teacherId);
            assertEquals(200, response.statusCode(), response.body());
            return data(response).path("applicationId").asText();
        }
        HttpResponse<String> review(String id, boolean approved) throws Exception {
            return post(BASE + "/applications/" + id + "/review", Map.of("approved", approved, "opinion", approved ? "同意指导" : "研究方向不匹配"));
        }
    }
    String query(String text) { return URLEncoder.encode(text, java.nio.charset.StandardCharsets.UTF_8); }
    @Test void loginAndRoleBoundariesAreEnforcedByTheApi() throws Exception {
        var anonymous = new Browser();
        for (String path : new String[]{BASE, BASE + "/filters", BASE + "/E202600001"})
            assertEquals(401, anonymous.get(path).statusCode());
        var assigned = new Browser().login("student-a");
        assertTrue(assigned.data(assigned.get(BASE + "/mine")).path("hasSupervisor").asBoolean());
        assertEquals(200, assigned.get(BASE + "/E202600001").statusCode());
        for (String path : new String[]{BASE, BASE + "/filters", BASE + "/E202600003", BASE + "/applications", BASE + "/E202600001/students"})
            assertEquals(403, assigned.get(path).statusCode(), path);
        var teacher = new Browser().login("teacher-a");
        for (String path : new String[]{BASE, BASE + "/filters", BASE + "/E202600001", BASE + "/mine", BASE + "/E202600001/students"})
            assertEquals(403, teacher.get(path).statusCode(), path);
        assertEquals(200, teacher.get(BASE + "/applications").statusCode());
        for (String username : new String[]{"student-c", "admin"}) {
            var browser = new Browser().login(username);
            var response = browser.get(BASE);
            assertEquals(200, response.statusCode(), response.body());
            assertEquals(3, browser.data(response).path("total").asInt());
            assertEquals(404, browser.get(BASE + "/PRIVATE").statusCode());
            assertEquals(404, browser.get(BASE + "/MISSING").statusCode());
            var detail = browser.data(browser.get(BASE + "/E202600001"));
            assertEquals("李华老师", detail.path("name").asText());
            assertEquals("lihua@example.org", detail.path("email").asText());
            assertFalse(detail.has("source")); assertFalse(detail.has("published")); assertFalse(detail.has("passwordHash"));
        }
    }
    @Test void filtersKeywordAndPaginationUseTheBusinessDatabase() throws Exception {
        var browser = new Browser().login("student-c");
        var filters = browser.data(browser.get(BASE + "/filters"));
        assertEquals(mapper.readTree("[\"经济管理学院\"]"), filters.path("departments"));
        assertEquals(2, filters.path("titles").size());
        for (String keyword : new String[]{"李华", "数据驱动"}) {
            var data = browser.data(browser.get(BASE + "?keyword=" + query(keyword)));
            assertEquals(1, data.path("total").asInt());
            assertEquals("E202600001", data.path("items").get(0).path("teacherId").asText());
        }
        String condition = "?department=" + query("经济管理学院") + "&major=" + query("管理科学与工程") + "&title=" + query("教授");
        var data = browser.data(browser.get(BASE + condition + "&page=2&pageSize=1"));
        assertEquals(2, data.path("total").asInt());
        assertEquals("E202600004", data.path("items").get(0).path("teacherId").asText());
        assertFalse(data.path("items").get(0).has("email"));
        assertEquals(0, browser.data(browser.get(BASE + "?page=10")).path("items").size());
        // 禁止误用账号数据源：本地账号库没有这张业务表。
        assertThrows(org.springframework.dao.DataAccessException.class, () -> new JdbcTemplate(accounts)
                .queryForObject("SELECT COUNT(*) FROM m1_supervisor_public_profile", Integer.class));
    }
    @Test void inputIsBoundedAndSqlWildcardsAreLiteral() throws Exception {
        var browser = new Browser().login("student-c");
        for (String suffix : new String[]{"?page=0", "?page=-1", "?page=100001", "?pageSize=0", "?pageSize=51", "?page=abc", "?keyword=" + "a".repeat(81)})
            assertEquals(400, browser.get(BASE + suffix).statusCode(), suffix);
        for (String keyword : new String[]{"%", "_", "' OR 1=1 --", "!"}) {
            var response = browser.get(BASE + "?keyword=" + query(keyword));
            assertEquals(200, response.statusCode(), response.body());
            assertEquals(0, browser.data(response).path("total").asInt());
        }
    }
    @Test void unpublishedProfilesNeverLeakAndThereAreNoWriteEndpoints() throws Exception {
        var browser = new Browser().login("admin");
        db.update("UPDATE m1_supervisor_public_profile SET published = FALSE WHERE teacher_id = 'E202600001'");
        assertEquals(404, browser.get(BASE + "/E202600001").statusCode());
        assertEquals(0, browser.data(browser.get(BASE + "?keyword=" + query("李华"))).path("total").asInt());
        for (String method : new String[]{"POST", "PUT", "DELETE"})
            assertEquals(405, browser.send(method, BASE, "{}", browser.csrf()).statusCode());
    }
    @Test void missingSchemaReturnsBusinessErrorAndSeedDoesNotOverwriteProfiles() throws Exception {
        db.update("UPDATE m1_supervisor_public_profile SET introduction = '已维护简介' WHERE teacher_id = 'E202600001'");
        new ResourceDatabasePopulator(new org.springframework.core.io.ClassPathResource("m1/supervisor-fixture.sql")).execute(business);
        assertEquals("已维护简介", db.queryForObject("SELECT introduction FROM m1_supervisor_public_profile WHERE teacher_id = 'E202600001'", String.class));
        var browser = new Browser().login("student-c");
        db.execute("DROP TABLE m1_supervisor_public_profile");
        var response = browser.get(BASE);
        assertEquals(503, response.statusCode());
        assertEquals("SUPERVISOR_STORE_UNAVAILABLE", mapper.readTree(response.body()).path("code").asText());
    }
    @Test void rejectResubmitAcceptAndTheCommonGuidancePermissionStayConsistent() throws Exception {
        var student = new Browser().login("student-c"); var teacher = new Browser().login("teacher-a");
        var other = new Browser().login("teacher-b"); var admin = new Browser().login("admin");
        assertFalse(guidance.isActiveSupervisor("E202600001", "M202441095"));
        String first = student.apply("E202600001");
        assertEquals(409, student.upload("E202600003").statusCode());
        assertEquals(1, teacher.data(teacher.get(BASE + "/applications")).size());
        assertEquals(0, other.data(other.get(BASE + "/applications")).size());
        assertEquals(404, other.review(first, true).statusCode());
        assertFalse(guidance.isActiveSupervisor("E202600001", "M202441095"));
        assertEquals(400, teacher.post(BASE + "/applications/" + first + "/review", Map.of("approved", false, "opinion", " ")).statusCode());
        assertEquals(200, teacher.review(first, false).statusCode());
        assertEquals(409, teacher.review(first, false).statusCode());
        String second = student.apply("E202600001");
        assertEquals(200, teacher.review(second, true).statusCode());
        assertEquals(409, teacher.review(second, true).statusCode());
        var mine = student.data(student.get(BASE + "/mine"));
        assertTrue(mine.path("hasSupervisor").asBoolean()); assertEquals("E202600001", mine.path("teacherId").asText());
        assertEquals(2, mine.path("applications").size());
        assertTrue(guidance.isActiveSupervisor("E202600001", "M202441095"));
        assertFalse(guidance.isActiveSupervisor("E202600003", "M202441095"));
        assertEquals(403, student.get(BASE).statusCode());
        assertEquals(403, student.get(BASE + "/E202600003").statusCode());
        assertEquals(409, student.upload("E202600003").statusCode());
        var students = admin.data(admin.get(BASE + "/E202600001/students"));
        assertEquals(2, students.size()); assertEquals("张宇同学", students.get(1).path("name").asText());
        assertEquals(0, new JdbcTemplate(accounts).queryForObject("SELECT COUNT(*) FROM scaffold_auth_guidance WHERE student_id='M202441095'", Integer.class));
    }
    @Test void teachersOnlySeeTheirEffectiveStudentsIncludingNewConfirmations() throws Exception {
        var teacher = new Browser().login("teacher-a");
        var other = new Browser().login("teacher-b");
        var empty = new Browser().login("teacher-c");
        var student = new Browser().login("student-c");
        String path = BASE + "/students";
        assertEquals(401, new Browser().get(path).statusCode());
        assertEquals(403, student.get(path).statusCode());
        assertEquals(403, new Browser().login("admin").get(path).statusCode());
        var own = teacher.data(teacher.get(path));
        assertEquals(1, own.size());
        assertEquals("M202441093", own.get(0).path("studentId").asText());
        assertEquals("经济管理学院", own.get(0).path("department").asText());
        assertFalse(own.get(0).has("passwordHash"));
        assertEquals("M202441094", other.data(other.get(path)).get(0).path("studentId").asText());
        assertEquals(0, empty.data(empty.get(path)).size());
        // 客户端传入其他工号不能改变当前老师的数据范围。
        assertEquals(own, teacher.data(teacher.get(path + "?teacherId=E202600003")));
        String first = student.apply("E202600001");
        assertEquals(1, teacher.data(teacher.get(path)).size());
        assertEquals(200, teacher.review(first, false).statusCode());
        assertEquals(1, teacher.data(teacher.get(path)).size());
        String second = student.apply("E202600001");
        assertEquals(200, teacher.review(second, true).statusCode());
        assertEquals(2, teacher.data(teacher.get(path)).size());
        assertEquals(1, other.data(other.get(path)).size());
        // 新确认关系优先于旧关系；失效的旧关系不授予查阅权。
        new JdbcTemplate(accounts).update("UPDATE scaffold_auth_guidance SET active=FALSE WHERE student_id='M202441093'");
        assertEquals(1, teacher.data(teacher.get(path)).size());
        db.update("UPDATE m1_supervisor_selection SET teacher_id='E202600003' WHERE student_id='M202441095'");
        assertEquals(0, teacher.data(teacher.get(path)).size());
        assertEquals(2, other.data(other.get(path)).size());
        db.execute("DROP TABLE m1_supervisor_selection");
        assertEquals(503, other.get(path).statusCode());
    }
    @Test void existingStudentsCannotReselectAndAdminOnlySeesManagedStudents() throws Exception {
        var student = new Browser().login("student-a"); var teacher = new Browser().login("teacher-a"); var admin = new Browser().login("admin");
        assertEquals(409, student.upload("E202600003").statusCode());
        assertEquals(403, teacher.upload("E202600003").statusCode());
        assertEquals(403, admin.upload("E202600003").statusCode());
        assertEquals(1, admin.data(admin.get(BASE + "/E202600001/students")).size());
        new JdbcTemplate(accounts).update("UPDATE scaffold_auth_account SET unit_id='OTHER' WHERE business_id='M202441093'");
        assertEquals(0, admin.data(admin.get(BASE + "/E202600001/students")).size());
        new JdbcTemplate(accounts).update("DELETE FROM scaffold_auth_scope WHERE user_id='local-admin' AND module='M1'");
        assertEquals(403, admin.get(BASE).statusCode());
        assertEquals(403, admin.get(BASE + "/E202600001/students").statusCode());
    }
    @Test void invalidInputsAndUnpublishedTeachersCannotCreateApplications() throws Exception {
        var student = new Browser().login("student-c");
        for (String teacherId : new String[]{"", " ", "a".repeat(81)})
            assertEquals(400, student.upload(teacherId).statusCode());
        assertEquals(400, student.upload(null).statusCode());
        assertEquals(415, student.post(BASE + "/applications", Map.of("teacherId", "E202600001", "message", "申请")).statusCode());
        assertEquals(404, student.upload("PRIVATE").statusCode());
        new JdbcTemplate(accounts).update("UPDATE scaffold_auth_account SET enabled=FALSE WHERE username='teacher-c'");
        assertEquals(409, student.upload("E202600004").statusCode());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM m1_supervisor_application", Integer.class));
    }
    @Test void resumeIsStoredAtomicallyAndOnlyTheApplicantAndRecipientCanDownloadIt() throws Exception {
        var student = new Browser().login("student-c"); var teacher = new Browser().login("teacher-a");
        byte[] bytes = "%PDF-1.4\nstudent resume\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        var response = student.upload("E202600001", "个人简历.pdf", bytes);
        assertEquals(200, response.statusCode(), response.body());
        var record = student.data(response); String id = record.path("applicationId").asText();
        assertEquals("个人简历.pdf", record.path("resume").path("fileName").asText());
        assertEquals(bytes.length, record.path("resume").path("fileSize").asInt());
        assertEquals("", record.path("message").asText());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM m1_supervisor_resume", Integer.class));
        assertArrayEquals(bytes, db.queryForObject("SELECT file_content FROM m1_supervisor_resume WHERE application_id=?", byte[].class, id));
        assertFalse(record.path("resume").has("bytes")); assertFalse(record.path("resume").has("fileContent"));
        for (Browser allowed : List.of(student, teacher)) {
            var file = allowed.download(id);
            assertEquals(200, file.statusCode()); assertArrayEquals(bytes, file.body());
            assertEquals("application/pdf", file.headers().firstValue("Content-Type").orElseThrow());
            assertEquals("no-store", file.headers().firstValue("Cache-Control").orElseThrow());
            assertEquals("nosniff", file.headers().firstValue("X-Content-Type-Options").orElseThrow());
            assertTrue(file.headers().firstValue("Content-Disposition").orElseThrow().startsWith("attachment;"));
        }
        assertEquals(401, new Browser().download(id).statusCode());
        for (String name : List.of("student-a", "teacher-b", "admin"))
            assertEquals(403, new Browser().login(name).download(id).statusCode());
        assertEquals(200, teacher.review(id, false).statusCode());
        assertArrayEquals(bytes, teacher.download(id).body());
        String second = student.apply("E202600003");
        assertNotEquals(id, second);
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM m1_supervisor_resume", Integer.class));
        assertEquals(403, teacher.download(second).statusCode());
    }
    static byte[] docx(String documentPath, int contentSize) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<Types><Override ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry(); zip.putNextEntry(new ZipEntry(documentPath));
            zip.write("<document>resume</document>".getBytes(StandardCharsets.UTF_8));
            if (contentSize > 0) zip.write(new byte[contentSize]);
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }
    @Test void aWordResumeCanBeSubmittedAndDownloadedWithoutChangingItsContents() throws Exception {
        var student = new Browser().login("student-c");
        byte[] bytes = docx("word/document.xml", 0);
        var response = student.upload("E202600001", "resume.docx", bytes);
        assertEquals(200, response.statusCode(), response.body());
        var record = student.data(response);
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document", record.path("resume").path("mediaType").asText());
        assertArrayEquals(bytes, student.download(record.path("applicationId").asText()).body());
    }
    @Test void missingForgedOversizedAndCompressedBombResumesNeverCreateAnApplication() throws Exception {
        var student = new Browser().login("student-c");
        assertEquals(400, student.upload("E202600001", null, null).statusCode());
        assertEquals(400, student.upload("E202600001", "empty.pdf", new byte[0]).statusCode());
        for (String name : List.of("resume.pdf", "resume.docx", "resume.exe", "resume.doc"))
            assertEquals(400, student.upload("E202600001", name, "not a document".getBytes(StandardCharsets.UTF_8)).statusCode());
        assertEquals(400, student.upload("E202600001", "resume.docx", docx("other.xml", 0)).statusCode());
        assertEquals(400, student.upload("E202600001", "resume.docx", docx("word/document.xml", 21 * 1024 * 1024)).statusCode());
        assertEquals(413, student.upload("E202600001", "large.pdf", new byte[5 * 1024 * 1024 + 1]).statusCode());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM m1_supervisor_application", Integer.class));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM m1_supervisor_resume", Integer.class));
    }
    @Test void resumePersistenceFailureRollsBackTheApplicationAndStudentLockRow() throws Exception {
        db.execute("ALTER TABLE m1_supervisor_resume ADD CONSTRAINT reject_resume CHECK (file_name <> 'rollback.pdf')");
        var student = new Browser().login("student-c");
        var response = student.upload("E202600001", "rollback.pdf", "%PDF-1.4\n%%EOF".getBytes(StandardCharsets.US_ASCII));
        assertEquals(503, response.statusCode());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM m1_supervisor_application", Integer.class));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM m1_supervisor_resume", Integer.class));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM m1_supervisor_selection", Integer.class));
    }
    @Test void olderTextApplicationsRemainReadableAndReviewable() throws Exception {
        db.update("""
                INSERT INTO m1_supervisor_application
                (application_id,student_id,student_name,department,major,unit_id,batch_id,teacher_id,teacher_name,message,status)
                VALUES ('legacy','M202441095','张宇同学','经济管理学院','管理科学与工程','SEM','2024','E202600001','李华老师','原申请内容','PENDING')
                """);
        var student = new Browser().login("student-c"); var teacher = new Browser().login("teacher-a");
        var old = student.data(student.get(BASE + "/mine")).path("applications").get(0);
        assertEquals("原申请内容", old.path("message").asText()); assertTrue(old.path("resume").isNull());
        assertEquals(404, student.download("legacy").statusCode());
        assertEquals(200, teacher.review("legacy", false).statusCode());
        assertEquals("REJECTED", student.data(student.get(BASE + "/mine")).path("applications").get(0).path("status").asText());
    }
    @Test void concurrentApplicationsAndReviewsProduceOnePendingAndOneConfirmation() throws Exception {
        var student1 = new Browser().login("student-c"); var student2 = new Browser().login("student-c");
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> student1.upload("E202600001"));
            var second = pool.submit(() -> student2.upload("E202600003"));
            var codes = List.of(first.get().statusCode(), second.get().statusCode()).stream().sorted().toList();
            assertEquals(List.of(200, 409), codes);
            String teacherId = db.queryForObject("SELECT teacher_id FROM m1_supervisor_application", String.class);
            String id = db.queryForObject("SELECT application_id FROM m1_supervisor_application", String.class);
            String login = teacherId.equals("E202600001") ? "teacher-a" : "teacher-b";
            var teacher1 = new Browser().login(login); var teacher2 = new Browser().login(login);
            var approve1 = pool.submit(() -> teacher1.review(id, true)); var approve2 = pool.submit(() -> teacher2.review(id, true));
            assertEquals(List.of(200, 409), List.of(approve1.get().statusCode(), approve2.get().statusCode()).stream().sorted().toList());
            assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM m1_supervisor_selection WHERE teacher_id IS NOT NULL", Integer.class));
        }
    }
}
