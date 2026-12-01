package com.group13.postgraduate;

import static org.junit.jupiter.api.Assertions.*;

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

import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

import javax.sql.DataSource;

/** 真实HTTP、安全过滤器与JDBC事务；只连接两个明确隔离的H2，不访问云库。 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "DB_URL=jdbc:h2:mem:m3-auth;MODE=MySQL;DB_CLOSE_DELAY=-1", "DB_USERNAME=sa",
                    "DB_PASSWORD=",
            "CLOUD_DB_URL=jdbc:h2:mem:m3-business;MODE=MySQL;DB_CLOSE_DELAY=-1", "CLOUD_DB_USER=sa",
                    "CLOUD_DB_PASSWORD="
        })
@ActiveProfiles({"auth-mysql", "cloud-mysql"})
class M3BusinessIntegrationTest {
    @LocalServerPort int port;

    @Autowired
    @Qualifier("accountDataSource")
    DataSource accounts;

    @Autowired
    @Qualifier("businessDataSource")
    DataSource business;

    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper mapper;
    JdbcTemplate auth, db;
    Browser student, teacher, admin;
    final LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));

    @BeforeEach
    void prepare() throws Exception {
        auth = new JdbcTemplate(accounts);
        db = new JdbcTemplate(business);
        auth.execute("DROP ALL OBJECTS");
        db.execute("DROP ALL OBJECTS"); // 仅本类显式指定的隔离H2。
        new ResourceDatabasePopulator(
                        new FileSystemResource("database/auth/001-account-schema.sql"))
                .execute(accounts);
        new ResourceDatabasePopulator(
                        new FileSystemResource("database/m1/005-supervisor-selection.sql"),
                        new FileSystemResource("database/m3/001-m3-business.sql"))
                .execute(business);
        new LocalAccountSeeder(accounts, passwords, "admin123")
                .run(new DefaultApplicationArguments());
        student = new Browser().login("student-a");
        teacher = new Browser().login("teacher-a");
        admin = new Browser().login("admin");
    }

    class Browser {
        final HttpClient client =
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                        .build();

        HttpResponse<String> send(String method, String path, Object body, String csrf)
                throws Exception {
            var b =
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                            .timeout(Duration.ofSeconds(15));
            if (csrf != null) b.header("X-CSRF-TOKEN", csrf);
            if (body != null) b.header("Content-Type", "application/json");
            return client.send(
                    b.method(
                                    method,
                                    body == null
                                            ? HttpRequest.BodyPublishers.noBody()
                                            : HttpRequest.BodyPublishers.ofString(
                                                    mapper.writeValueAsString(body)))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        JsonNode data(HttpResponse<String> r) throws Exception {
            return mapper.readTree(r.body()).path("data");
        }

        String token() throws Exception {
            return data(send("GET", "/api/auth/csrf", null, null)).path("token").asText();
        }

        HttpResponse<String> request(String method, String path, Object body) throws Exception {
            return send(method, "/api/m3" + path, body, method.equals("GET") ? null : token());
        }

        JsonNode ok(String method, String path, Object body) throws Exception {
            var r = request(method, path, body);
            assertEquals(200, r.statusCode(), r.body());
            return data(r);
        }

        Browser login(String user) throws Exception {
            var r =
                    send(
                            "POST",
                            "/api/auth/login",
                            Map.of("username", user, "password", "admin123"),
                            token());
            assertEquals(200, r.statusCode(), r.body());
            return this;
        }
    }

    Map<String, Object> application(
            String category, String project, String period, String statement) {
        return Map.of(
                "category",
                category,
                "project",
                project,
                "period",
                period,
                "ruleRef",
                "TEST-RULE-2026",
                "statement",
                statement);
    }

    String draft(Browser b, String category, String project, String period) throws Exception {
        return b.ok("POST", "/applications", application(category, project, period, "虚构测试申请"))
                .path("record")
                .path("id")
                .asText();
    }

    HttpResponse<String> upload(Browser b, String id, String filename, String content)
            throws Exception {
        String boundary = "M3Boundary";
        String body =
                "--"
                        + boundary
                        + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
                        + filename
                        + "\"\r\nContent-Type: application/pdf\r\n\r\n"
                        + content
                        + "\r\n--"
                        + boundary
                        + "--\r\n";
        var req =
                HttpRequest.newBuilder(
                                URI.create(
                                        "http://127.0.0.1:"
                                                + port
                                                + "/api/m3/applications/"
                                                + id
                                                + "/materials"))
                        .header("X-CSRF-TOKEN", b.token())
                        .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
        return b.client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    String submitted(Browser b, String category, String project, String period) throws Exception {
        String id = draft(b, category, project, period);
        assertEquals(200, upload(b, id, "test.pdf", "%PDF-1.4 virtual evidence").statusCode());
        b.ok("POST", "/applications/" + id + "/submit", null);
        return id;
    }

    Map<String, Object> decision(String action) {
        return Map.of("action", action, "opinion", "虚构审核意见", "evidenceRef", "TEST-DECISION-REF");
    }

    String status(String id) throws Exception {
        return student.ok("GET", "/applications/" + id, null)
                .path("record")
                .path("status")
                .asText();
    }

    Map<String, Object> publicity(
            List<String> ids,
            LocalDate start,
            LocalDate end,
            int days,
            List<String> holidays,
            List<String> makeup) {
        return Map.of(
                "applicationIds",
                ids,
                "startsOn",
                start.toString(),
                "endsOn",
                end.toString(),
                "requiredDays",
                days,
                "calendarRef",
                "TEST-CALENDAR",
                "noticeRef",
                "TEST-NOTICE",
                "holidays",
                holidays,
                "makeupDays",
                makeup);
    }

    void publicity(String id) throws Exception {
        var p =
                admin.ok(
                        "POST",
                        "/publicities",
                        publicity(
                                List.of(id),
                                LocalDate.of(2020, 1, 6),
                                LocalDate.of(2020, 1, 10),
                                5,
                                List.of(),
                                List.of()));
        admin.ok(
                "POST",
                "/publicities/" + p.path("id").asText() + "/close",
                Map.of("evidenceRef", "TEST-CLOSURE", "objectionsResolved", true));
    }

    String confirmedScholarship() throws Exception {
        String id = submitted(student, "SCHOLARSHIP", "NATIONAL", "TEST-SCHOLARSHIP");
        teacher.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        admin.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        publicity(id);
        admin.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        publicity(id);
        admin.ok(
                "POST",
                "/applications/" + id + "/confirm",
                Map.of("resultRef", "TEST-RESULT", "opinion", "来源结果核对"));
        return id;
    }

    Map<String, Object> handover(String type, String id) {
        return Map.of(
                "resourceType",
                type,
                "resourceIds",
                List.of(id),
                "recipient",
                "虚构接收方",
                "channel",
                "TEST-CHANNEL",
                "evidenceRef",
                "TEST-HANDOVER");
    }

    Map<String, Object> grant(
            String who, String period, String eligibility, Object amount, int revision) {
        var m = new HashMap<String, Object>();
        m.put("studentId", who);
        m.put("period", period);
        m.put("startsOn", today.minusMonths(1).toString());
        m.put("endsOn", today.toString());
        m.put("eligibility", eligibility);
        m.put("amount", amount);
        m.put("expectedRevision", revision);
        m.put("evidenceRef", "TEST-GRANT-RULE");
        m.put("reason", "虚构本期资格和金额依据");
        return m;
    }

    Map<String, Object> job(String kind, int capacity) {
        return Map.of(
                "kind",
                kind,
                "title",
                "虚构岗位",
                "unitId",
                "SEM",
                "batchId",
                "2024",
                "startsOn",
                today.minusMonths(2).toString(),
                "endsOn",
                today.plusMonths(2).toString(),
                "capacity",
                capacity,
                "requirements",
                "虚构职责与条件",
                "sourceRef",
                "TEST-JOB",
                "responsibleTeacherId",
                "E202600001");
    }

    String job(Browser b, String kind, int capacity) throws Exception {
        return b.ok("POST", "/jobs", job(kind, capacity)).path("id").asText();
    }

    String apply(Browser b, String job) throws Exception {
        return b.ok("POST", "/jobs/" + job + "/apply", Map.of("statement", "虚构本人岗位申请"))
                .path("record")
                .path("id")
                .asText();
    }

    Map<String, Object> assessment(boolean pass, LocalDate start, LocalDate end, String period) {
        return Map.of(
                "period",
                period,
                "startsOn",
                start.toString(),
                "endsOn",
                end.toString(),
                "passed",
                pass,
                "opinion",
                "虚构履职考评",
                "evidenceRef",
                "TEST-ASSESSMENT");
    }

    Map<String, Object> payment(String type, String id, String receipt, int amount) {
        return Map.of(
                "resourceType",
                type,
                "resourceId",
                id,
                "receiptRef",
                receipt,
                "amount",
                amount,
                "paidOn",
                today.toString(),
                "sourceRef",
                "TEST-SOURCE-RECEIPT");
    }

    @Test
    void scholarshipRequiresEveryStageAndPreservesBothPublicitiesAndAdoptedReviews()
            throws Exception {
        String id = submitted(student, "SCHOLARSHIP", "NATIONAL", "TEST-PERIOD");
        assertEquals("WAIT_TEACHER", status(id));
        assertEquals(
                403,
                admin.request("POST", "/applications/" + id + "/decision", decision("APPROVE"))
                        .statusCode());
        assertEquals(
                409,
                admin.request(
                                "POST",
                                "/applications/" + id + "/confirm",
                                Map.of("resultRef", "x", "opinion", "x"))
                        .statusCode());
        teacher.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        admin.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        publicity(id);
        assertEquals("WAIT_SCHOOL", status(id));
        admin.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        publicity(id);
        assertEquals("WAIT_CONFIRM", status(id));
        admin.ok(
                "POST",
                "/applications/" + id + "/confirm",
                Map.of("resultRef", "TEST-SOURCE-RESULT", "opinion", "登记来源结论"));
        var detail = student.ok("GET", "/applications/" + id, null);
        assertEquals(2, detail.path("publicities").size());
        assertEquals(7, detail.path("reviews").size());
        assertEquals(
                2,
                db.queryForObject(
                        "SELECT COUNT(*) FROM m3_publicity_member WHERE application_id=?",
                        Integer.class,
                        id));
        admin.ok("POST", "/handovers", handover("APPLICATION", id));
        assertEquals(
                409, admin.request("POST", "/handovers", handover("APPLICATION", id)).statusCode());
        assertEquals(
                0, student.ok("GET", "/resources/APPLICATION/" + id, null).path("payments").size());
    }

    @Test
    void threeHonorsHaveIndependentApplicationsAndNoTeacherAccess() throws Exception {
        for (String project : List.of("EXCELLENT", "MERIT", "CADRE")) {
            String id = submitted(student, "HONOR", project, "TEST-HONORS");
            assertEquals("WAIT_UNIT", status(id));
            assertEquals(403, teacher.request("GET", "/applications/" + id, null).statusCode());
            admin.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
            publicity(id);
            admin.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
            assertEquals("WAIT_CONFIRM", status(id));
            admin.ok(
                    "POST",
                    "/applications/" + id + "/confirm",
                    Map.of("resultRef", "TEST-" + project, "opinion", "虚构表彰来源"));
        }
        assertEquals(3, student.ok("GET", "/applications?category=HONOR", null).size());
        assertEquals(
                403, teacher.request("GET", "/applications?category=HONOR", null).statusCode());
    }

    @Test
    void ownershipAttachmentsReturnAndResubmitCannotSkipTeacherAndSnapshotsRemain()
            throws Exception {
        String id = submitted(student, "SCHOLARSHIP", "NATIONAL", "RETURN-TEST");
        String material =
                student.ok("GET", "/applications/" + id, null)
                        .path("materials")
                        .get(0)
                        .path("id")
                        .asText();
        for (String username : List.of("student-b", "teacher-b")) {
            var b = new Browser().login(username);
            assertEquals(0, b.ok("GET", "/applications?category=SCHOLARSHIP", null).size());
            assertEquals(403, b.request("GET", "/applications/" + id, null).statusCode());
            assertEquals(
                    403,
                    b.request("GET", "/applications/" + id + "/materials/" + material, null)
                            .statusCode());
        }
        assertEquals(
                409,
                student.request(
                                "PUT",
                                "/applications/" + id,
                                application("SCHOLARSHIP", "NATIONAL", "RETURN-TEST", "改动"))
                        .statusCode());
        assertEquals(409, student.request("DELETE", "/applications/" + id, null).statusCode());
        assertEquals(409, upload(student, id, "x.pdf", "%PDF-lock").statusCode());
        teacher.ok("POST", "/applications/" + id + "/decision", decision("RETURN"));
        student.ok(
                "PUT",
                "/applications/" + id,
                application("SCHOLARSHIP", "NATIONAL", "RETURN-TEST", "补充后的说明"));
        student.ok("POST", "/applications/" + id + "/submit", null);
        var detail = student.ok("GET", "/applications/" + id, null);
        assertTrue(detail.path("reviews").get(0).path("snapshotJson").asText().contains("虚构测试申请"));
        assertEquals("WAIT_TEACHER", status(id));
        assertEquals(409, student.request("DELETE", "/applications/" + id, null).statusCode());
        teacher.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        admin.ok("POST", "/applications/" + id + "/decision", decision("RETURN"));
        student.ok("POST", "/applications/" + id + "/submit", null);
        assertEquals("WAIT_TEACHER", status(id));
    }

    @Test
    void studentSubmissionReachesOnlyTheirSupervisorAndLeavesPendingAfterReview() throws Exception {
        var otherTeacher = new Browser().login("teacher-b");
        String id = draft(student, "SCHOLARSHIP", "NATIONAL", "INBOX-ROUTING");
        assertEquals(0, teacher.ok("GET", "/applications?category=SCHOLARSHIP", null).size());
        assertEquals(200, upload(student, id, "request.pdf", "%PDF-1.4 inbox proof").statusCode());
        student.ok("POST", "/applications/" + id + "/submit", null);
        var received = teacher.ok("GET", "/applications?category=SCHOLARSHIP", null);
        assertEquals(1, received.size());
        assertEquals(id, received.get(0).path("id").asText());
        assertEquals("WAIT_TEACHER", received.get(0).path("status").asText());
        assertEquals(0, otherTeacher.ok("GET", "/applications?category=SCHOLARSHIP", null).size());
        assertEquals(
                403,
                otherTeacher
                        .request("POST", "/applications/" + id + "/decision", decision("APPROVE"))
                        .statusCode());
        teacher.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        assertEquals(
                "WAIT_UNIT",
                teacher.ok("GET", "/applications?category=SCHOLARSHIP", null)
                        .get(0)
                        .path("status")
                        .asText());
    }

    @Test
    void confirmedSupervisorReceivesRequestsInsteadOfOldClassroomRelationship() throws Exception {
        db.update(
                "INSERT INTO m1_supervisor_selection (student_id,teacher_id) VALUES (?,?)",
                "M202441093",
                "E202600003");
        var currentTeacher = new Browser().login("teacher-b");
        String id = submitted(student, "SCHOLARSHIP", "NATIONAL", "CONFIRMED-SUPERVISOR");
        assertEquals(0, teacher.ok("GET", "/applications?category=SCHOLARSHIP", null).size());
        var received = currentTeacher.ok("GET", "/applications?category=SCHOLARSHIP", null);
        assertEquals(id, received.get(0).path("id").asText());
        assertEquals(403, teacher.request("GET", "/applications/" + id, null).statusCode());
        assertEquals(
                403,
                teacher.request("POST", "/applications/" + id + "/decision", decision("APPROVE"))
                        .statusCode());
        currentTeacher.ok("POST", "/applications/" + id + "/decision", decision("RETURN"));
        assertEquals("RETURNED", status(id));
        student.ok("POST", "/applications/" + id + "/submit", null);
        assertEquals(
                "WAIT_TEACHER",
                currentTeacher
                        .ok("GET", "/applications?category=SCHOLARSHIP", null)
                        .get(0)
                        .path("status")
                        .asText());
    }

    @Test
    void invalidFilesAndSubmissionWithoutMaterialAreRejectedAndDraftsStayPrivate()
            throws Exception {
        String id = draft(student, "SCHOLARSHIP", "NATIONAL", "FILES");
        assertEquals(
                409, student.request("POST", "/applications/" + id + "/submit", null).statusCode());
        assertEquals(400, upload(student, id, "fake.pdf", "not-a-pdf").statusCode());
        assertEquals(400, upload(student, id, "evil.exe", "%PDF-valid").statusCode());
        for (int n = 0; n < 5; n++)
            assertEquals(200, upload(student, id, "proof.pdf", "%PDF-valid").statusCode());
        assertEquals(409, upload(student, id, "sixth.pdf", "%PDF-valid").statusCode());
        assertEquals(403, teacher.request("GET", "/applications/" + id, null).statusCode());
        assertEquals(403, admin.request("GET", "/applications/" + id, null).statusCode());
        student.ok("DELETE", "/applications/" + id, null);
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM m3_material", Integer.class));
    }

    @Test
    void publicitiesValidateWorkdaysHolidaysElapsedTimeAndUnresolvedObjections() throws Exception {
        String id = submitted(student, "SCHOLARSHIP", "NATIONAL", "PUBLICITY");
        teacher.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        admin.ok("POST", "/applications/" + id + "/decision", decision("APPROVE"));
        var mon = LocalDate.of(2020, 1, 6);
        var fri = LocalDate.of(2020, 1, 10);
        assertEquals(
                400,
                admin.request(
                                "POST",
                                "/publicities",
                                publicity(
                                        List.of(id), mon, fri, 5, List.of("2020-01-08"), List.of()))
                        .statusCode());
        assertEquals(
                400,
                admin.request(
                                "POST",
                                "/publicities",
                                publicity(List.of(id), mon, fri, 4, List.of(), List.of()))
                        .statusCode());
        String p =
                admin.ok(
                                "POST",
                                "/publicities",
                                publicity(
                                        List.of(id),
                                        today,
                                        today.plusDays(14),
                                        5,
                                        List.of(),
                                        List.of()))
                        .path("id")
                        .asText();
        assertEquals(
                409,
                admin.request(
                                "POST",
                                "/publicities/" + p + "/close",
                                Map.of("evidenceRef", "test", "objectionsResolved", true))
                        .statusCode());
        assertEquals(
                409,
                admin.request(
                                "POST",
                                "/publicities",
                                publicity(List.of(id), mon, fri, 5, List.of(), List.of()))
                        .statusCode());
        db.update("UPDATE m3_publicity SET starts_on=?,ends_on=? WHERE id=?", mon, fri, p);
        assertEquals(
                409,
                admin.request(
                                "POST",
                                "/publicities/" + p + "/close",
                                Map.of("evidenceRef", "test", "objectionsResolved", false))
                        .statusCode());
        assertEquals("UNIT_PUBLICITY", status(id));
        admin.ok(
                "POST",
                "/publicities/" + p + "/close",
                Map.of("evidenceRef", "test", "objectionsResolved", true));
        assertEquals("WAIT_SCHOOL", status(id));
    }

    @Test
    void adminMustHaveM3ScopeAndScopeLossImmediatelyProtectsKnownIds() throws Exception {
        String id = submitted(student, "HONOR", "MERIT", "SCOPE");
        auth.update("DELETE FROM scaffold_auth_scope WHERE user_id='local-admin' AND module='M3'");
        assertEquals(0, admin.ok("GET", "/applications?category=HONOR", null).size());
        assertEquals(403, admin.request("GET", "/applications/" + id, null).statusCode());
        assertEquals(
                403,
                admin.request("POST", "/applications/" + id + "/decision", decision("APPROVE"))
                        .statusCode());
        assertEquals(403, admin.request("POST", "/jobs", job("TEACHING", 1)).statusCode());
    }

    @Test
    void grantChangesPreserveVersionsAndOldReceiptsDoNotBecomeNewVersionPayments()
            throws Exception {
        String id =
                admin.ok("POST", "/grants", grant("M202441093", "TEST-GRANT", "ELIGIBLE", 500, 1))
                        .path("id")
                        .asText();
        assertEquals(0, student.ok("GET", "/grants", null).size());
        assertEquals(403, teacher.request("GET", "/grants", null).statusCode());
        admin.ok("POST", "/grants/" + id + "/confirm", null);
        admin.ok("POST", "/handovers", handover("GRANT", id));
        admin.ok("POST", "/payments", payment("GRANT", id, "TEST-RECEIPT-1", 300));
        assertEquals(
                400,
                admin.request("POST", "/payments", payment("GRANT", id, "TEST-TOO-MUCH", 201))
                        .statusCode());
        assertEquals(1, student.ok("GET", "/resources/GRANT/" + id, null).path("payments").size());
        assertTrue(student.ok("GET", "/resources/GRANT/" + id, null).path("handed").asBoolean());
        admin.ok("PUT", "/grants/" + id, grant("M202441093", "TEST-GRANT", "ELIGIBLE", 600, 1));
        assertEquals(
                409,
                admin.request(
                                "PUT",
                                "/grants/" + id,
                                grant("M202441093", "TEST-GRANT", "ELIGIBLE", 700, 1))
                        .statusCode());
        assertEquals(0, student.ok("GET", "/grants", null).size());
        admin.ok("POST", "/grants/" + id + "/confirm", null);
        assertEquals(0, student.ok("GET", "/resources/GRANT/" + id, null).path("payments").size());
        var revised = student.ok("GET", "/resources/GRANT/" + id, null);
        assertFalse(revised.path("handed").asBoolean());
        assertEquals(1, revised.path("handovers").size());
        var detail = admin.ok("GET", "/grants/" + id, null);
        assertEquals(1, detail.path("changes").size());
        assertEquals(
                500,
                mapper.readTree(detail.path("changes").get(0).path("snapshot").asText())
                        .path("amount")
                        .asInt());
        admin.ok("POST", "/handovers", handover("GRANT", id));
        assertEquals(
                2,
                db.queryForObject(
                        "SELECT COUNT(*) FROM m3_handover_member WHERE resource_id=?",
                        Integer.class,
                        id));
        assertEquals(409, admin.request("POST", "/handovers", handover("GRANT", id)).statusCode());
        assertEquals(0, new Browser().login("student-b").ok("GET", "/grants", null).size());
    }

    @Test
    void grantUnknownAmountsPendingAndNegativeAmountsCannotBecomeValidLists() throws Exception {
        assertEquals(
                400,
                admin.request("POST", "/grants", grant("M202441093", "BAD", "ELIGIBLE", null, 1))
                        .statusCode());
        assertEquals(
                400,
                admin.request("POST", "/grants", grant("M202441093", "NEGATIVE", "ELIGIBLE", -1, 1))
                        .statusCode());
        String pending =
                admin.ok("POST", "/grants", grant("M202441093", "PENDING", "PENDING", null, 1))
                        .path("id")
                        .asText();
        assertEquals(
                409, admin.request("POST", "/grants/" + pending + "/confirm", null).statusCode());
        String suspended =
                admin.ok("POST", "/grants", grant("M202441093", "SUSPEND", "SUSPENDED", null, 1))
                        .path("id")
                        .asText();
        admin.ok("POST", "/grants/" + suspended + "/confirm", null);
        assertEquals(
                409,
                admin.request("POST", "/handovers", handover("GRANT", suspended)).statusCode());
        assertEquals(
                403,
                student.request(
                                "POST",
                                "/grants",
                                grant("M202441093", "FORGED", "ELIGIBLE", 500, 1))
                        .statusCode());
    }

    @Test
    void researchJobsUseOwnerNotSupervisionAndOtherTeachersCannotSeeApplicants() throws Exception {
        var otherStudent = new Browser().login("student-b");
        var otherTeacher = new Browser().login("teacher-b");
        String job = job(teacher, "RESEARCH", 2);
        String id = apply(otherStudent, job);
        var list = teacher.ok("GET", "/appointments", null);
        assertEquals(1, list.size());
        assertEquals("M202441094", list.get(0).path("record").path("studentId").asText());
        assertEquals(0, otherTeacher.ok("GET", "/appointments", null).size());
        assertEquals(
                403,
                otherTeacher
                        .request("POST", "/appointments/" + id + "/decision", decision("APPROVE"))
                        .statusCode());
        assertEquals(
                403,
                admin.request("POST", "/appointments/" + id + "/decision", decision("APPROVE"))
                        .statusCode());
        teacher.ok("POST", "/appointments/" + id + "/decision", decision("APPROVE"));
        assertEquals(
                403,
                otherTeacher
                        .request("PUT", "/jobs/" + job + "/state", Map.of("open", false))
                        .statusCode());
        assertEquals(0, teacher.ok("GET", "/applications?category=SCHOLARSHIP", null).size());
        assertEquals(400, teacher.request("POST", "/jobs", job("TEACHING", 1)).statusCode());
        assertEquals(400, admin.request("POST", "/jobs", job("RESEARCH", 1)).statusCode());
    }

    @Test
    void allThreeJobKindsShowResponsibleTeacherAndRouteOnlyToThatTeacher() throws Exception {
        var applicant = new Browser().login("student-b");
        var supervisor = new Browser().login("teacher-b");
        for (String kind : List.of("TEACHING", "ADMIN", "RESEARCH")) {
            String job = job(kind.equals("RESEARCH") ? teacher : admin, kind, 1);
            JsonNode visible = null;
            for (var item : applicant.ok("GET", "/jobs", null)) {
                if (item.path("id").asText().equals(job)) visible = item;
            }
            assertNotNull(visible);
            assertTrue(visible.path("teacherAssigned").asBoolean());
            assertEquals("E202600001", visible.path("ownerId").asText());
            assertEquals("李华老师", visible.path("responsibleTeacherName").asText());
            String id = apply(applicant, job);
            var inbox = teacher.ok("GET", "/appointments", null);
            boolean found = false;
            for (var item : inbox) {
                if (item.path("record").path("id").asText().equals(id)) {
                    assertTrue(item.path("canApprove").asBoolean());
                    found = true;
                }
            }
            assertTrue(found);
            assertEquals(0, supervisor.ok("GET", "/appointments", null).size());
            for (var item : admin.ok("GET", "/appointments", null)) {
                assertFalse(item.path("canApprove").asBoolean());
            }
            assertFalse(
                    applicant
                            .ok("GET", "/appointments", null)
                            .get(0)
                            .path("canApprove")
                            .asBoolean());
            for (var forbidden : List.of(applicant, supervisor, admin)) {
                assertEquals(
                        403,
                        forbidden
                                .request(
                                        "POST",
                                        "/appointments/" + id + "/decision",
                                        decision("APPROVE"))
                                .statusCode());
            }
            teacher.ok("POST", "/appointments/" + id + "/decision", decision("APPROVE"));
            assertEquals(
                    "E202600001",
                    db.queryForObject(
                            "SELECT decision_actor FROM m3_appointment WHERE id=?",
                            String.class,
                            id));
        }
    }

    @Test
    void designatedTeacherMustBeEnabledTeacherWithinJobScope() throws Exception {
        var input = new HashMap<>(job("TEACHING", 1));
        input.remove("responsibleTeacherId");
        assertEquals(400, admin.request("POST", "/jobs", input).statusCode());
        for (String id : List.of("E202600002", "M202441093", "missing")) {
            input.put("responsibleTeacherId", id);
            assertEquals(400, admin.request("POST", "/jobs", input).statusCode());
        }
        input.put("responsibleTeacherId", "E202600003");
        auth.update(
                "UPDATE scaffold_auth_account SET department='OTHER' WHERE"
                        + " business_id='E202600003'");
        assertEquals(400, admin.request("POST", "/jobs", input).statusCode());
        auth.update(
                "UPDATE scaffold_auth_account SET enabled=FALSE WHERE business_id='E202600001'");
        input.put("responsibleTeacherId", "E202600001");
        assertEquals(400, admin.request("POST", "/jobs", input).statusCode());
    }

    @Test
    void legacyAdminOwnedJobsNeedExplicitTeacherAndPendingRequestsFollowReassignment()
            throws Exception {
        String job = job(admin, "ADMIN", 2);
        db.update("UPDATE m3_job SET owner_id='E202600002' WHERE id=?", job);
        var legacy = student.ok("GET", "/jobs", null).get(0);
        assertFalse(legacy.path("teacherAssigned").asBoolean());
        assertEquals(
                409,
                student.request("POST", "/jobs/" + job + "/apply", Map.of("statement", "申请"))
                        .statusCode());
        var assign = Map.of("responsibleTeacherId", "E202600001");
        assertEquals(403, teacher.request("PUT", "/jobs/" + job + "/teacher", assign).statusCode());
        assertEquals(403, student.request("PUT", "/jobs/" + job + "/teacher", assign).statusCode());
        admin.ok("PUT", "/jobs/" + job + "/teacher", assign);
        String id = apply(student, job);
        assertEquals(1, teacher.ok("GET", "/appointments", null).size());
        var replacement = new Browser().login("teacher-b");
        admin.ok("PUT", "/jobs/" + job + "/teacher", Map.of("responsibleTeacherId", "E202600003"));
        assertEquals(0, teacher.ok("GET", "/appointments", null).size());
        assertTrue(
                replacement.ok("GET", "/appointments", null).get(0).path("canApprove").asBoolean());
        assertEquals(
                "王芳老师",
                student.ok("GET", "/appointments", null)
                        .get(0)
                        .path("job")
                        .path("responsibleTeacherName")
                        .asText());
        assertEquals(
                403,
                teacher.request("POST", "/appointments/" + id + "/decision", decision("APPROVE"))
                        .statusCode());
        replacement.ok("POST", "/appointments/" + id + "/decision", decision("APPROVE"));
        assertEquals(409, admin.request("PUT", "/jobs/" + job + "/teacher", assign).statusCode());
        String research = job(teacher, "RESEARCH", 1);
        assertEquals(
                400, admin.request("PUT", "/jobs/" + research + "/teacher", assign).statusCode());
    }

    @Test
    void concurrentHiringCannotExceedCapacityAndRepeatedApplicationsAreRejected() throws Exception {
        String job = job(teacher, "RESEARCH", 1);
        String a = apply(student, job);
        var sb = new Browser().login("student-b");
        String b = apply(sb, job);
        assertEquals(
                409,
                student.request("POST", "/jobs/" + job + "/apply", Map.of("statement", "重复"))
                        .statusCode());
        var t2 = new Browser().login("teacher-a");
        var gate = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var f1 =
                    pool.submit(
                            () -> {
                                gate.await();
                                return teacher.request(
                                                "POST",
                                                "/appointments/" + a + "/decision",
                                                decision("APPROVE"))
                                        .statusCode();
                            });
            var f2 =
                    pool.submit(
                            () -> {
                                gate.await();
                                return t2.request(
                                                "POST",
                                                "/appointments/" + b + "/decision",
                                                decision("APPROVE"))
                                        .statusCode();
                            });
            gate.countDown();
            var results = new ArrayList<>(List.of(f1.get(), f2.get()));
            Collections.sort(results);
            assertEquals(List.of(200, 409), results);
        }
        assertEquals(
                1,
                db.queryForObject(
                        "SELECT COUNT(*) FROM m3_appointment WHERE status='HIRED'", Integer.class));
        teacher.ok("PUT", "/jobs/" + job + "/state", Map.of("open", false));
    }

    @Test
    void rejectedAndWithdrawnApplicationsCanBeRepeatedWithSeparateHistoryForAllJobKinds()
            throws Exception {
        var otherStudent = new Browser().login("student-b");
        for (String kind : List.of("TEACHING", "ADMIN", "RESEARCH")) {
            String job = job(kind.equals("RESEARCH") ? teacher : admin, kind, 1);
            String first = apply(student, job);
            teacher.ok("POST", "/appointments/" + first + "/decision", decision("REJECT"));
            String second = apply(student, job);
            assertNotEquals(first, second);
            assertEquals(
                    2,
                    db.queryForObject(
                            "SELECT attempt_no FROM m3_appointment WHERE id=?",
                            Integer.class,
                            second));
            assertEquals(
                    "REJECTED",
                    db.queryForObject(
                            "SELECT status FROM m3_appointment WHERE id=?", String.class, first));
            assertEquals(
                    "TEST-DECISION-REF",
                    db.queryForObject(
                            "SELECT decision_ref FROM m3_appointment WHERE id=?",
                            String.class,
                            first));
            assertEquals(
                    409,
                    teacher.request(
                                    "POST",
                                    "/appointments/" + first + "/decision",
                                    decision("APPROVE"))
                            .statusCode());
            for (var forbidden : List.of(otherStudent, teacher, admin)) {
                assertEquals(
                        403,
                        forbidden
                                .request("POST", "/appointments/" + second + "/withdraw", null)
                                .statusCode());
            }
            var withdrawn = student.ok("POST", "/appointments/" + second + "/withdraw", null);
            assertEquals("WITHDRAWN", withdrawn.path("record").path("status").asText());
            assertFalse(withdrawn.path("canApprove").asBoolean());
            assertEquals(
                    409,
                    student.request("POST", "/appointments/" + second + "/withdraw", null)
                            .statusCode());
            assertEquals(
                    409,
                    teacher.request(
                                    "POST",
                                    "/appointments/" + second + "/decision",
                                    decision("APPROVE"))
                            .statusCode());
            String third = apply(student, job);
            assertEquals(
                    3,
                    db.queryForObject(
                            "SELECT attempt_no FROM m3_appointment WHERE id=?",
                            Integer.class,
                            third));
            assertEquals(
                    409,
                    student.request("POST", "/jobs/" + job + "/apply", Map.of("statement", "重复待审批"))
                            .statusCode());
            teacher.ok("POST", "/appointments/" + third + "/decision", decision("APPROVE"));
            assertEquals(
                    409,
                    student.request("POST", "/appointments/" + third + "/withdraw", null)
                            .statusCode());
            assertEquals(
                    409,
                    student.request("POST", "/jobs/" + job + "/apply", Map.of("statement", "重复聘任"))
                            .statusCode());
            assertEquals(
                    3,
                    db.queryForObject(
                            "SELECT COUNT(*) FROM m3_appointment WHERE job_id=?",
                            Integer.class,
                            job));
        }
        assertEquals(9, student.ok("GET", "/appointments", null).size());
        assertEquals(0, otherStudent.ok("GET", "/appointments", null).size());
    }

    @Test
    void closedJobsAllowWithdrawalButCannotBeReappliedToUntilOpenAndValid() throws Exception {
        String job = job(teacher, "RESEARCH", 1);
        String first = apply(student, job);
        teacher.ok("PUT", "/jobs/" + job + "/state", Map.of("open", false));
        student.ok("POST", "/appointments/" + first + "/withdraw", null);
        assertEquals(
                409,
                student.request("POST", "/jobs/" + job + "/apply", Map.of("statement", "已关闭"))
                        .statusCode());
        teacher.ok("PUT", "/jobs/" + job + "/state", Map.of("open", true));
        db.update("UPDATE m3_job SET ends_on=? WHERE id=?", today.minusDays(1), job);
        assertEquals(
                409,
                student.request("POST", "/jobs/" + job + "/apply", Map.of("statement", "已到期"))
                        .statusCode());
    }

    @Test
    void concurrentReapplicationsOnlyCreateOnePendingAttempt() throws Exception {
        String job = job(teacher, "RESEARCH", 1);
        String first = apply(student, job);
        teacher.ok("POST", "/appointments/" + first + "/decision", decision("REJECT"));
        var anotherSession = new Browser().login("student-a");
        var gate = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a =
                    pool.submit(
                            () -> {
                                gate.await();
                                return student.request(
                                                "POST",
                                                "/jobs/" + job + "/apply",
                                                Map.of("statement", "重申一"))
                                        .statusCode();
                            });
            var b =
                    pool.submit(
                            () -> {
                                gate.await();
                                return anotherSession
                                        .request(
                                                "POST",
                                                "/jobs/" + job + "/apply",
                                                Map.of("statement", "重申二"))
                                        .statusCode();
                            });
            gate.countDown();
            var results = new ArrayList<>(List.of(a.get(), b.get()));
            Collections.sort(results);
            assertEquals(List.of(200, 409), results);
        }
        assertEquals(
                2,
                db.queryForObject(
                        "SELECT COUNT(*) FROM m3_appointment WHERE job_id=?", Integer.class, job));
        assertEquals(
                1,
                db.queryForObject(
                        "SELECT COUNT(*) FROM m3_appointment WHERE job_id=? AND status='APPLIED'",
                        Integer.class,
                        job));
    }

    @Test
    void withdrawalAndTeacherApprovalCannotBothSucceed() throws Exception {
        String job = job(teacher, "RESEARCH", 1);
        String id = apply(student, job);
        var gate = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var withdrawal =
                    pool.submit(
                            () -> {
                                gate.await();
                                return student.request(
                                                "POST", "/appointments/" + id + "/withdraw", null)
                                        .statusCode();
                            });
            var approval =
                    pool.submit(
                            () -> {
                                gate.await();
                                return teacher.request(
                                                "POST",
                                                "/appointments/" + id + "/decision",
                                                decision("APPROVE"))
                                        .statusCode();
                            });
            gate.countDown();
            int withdrawn = withdrawal.get(), approved = approval.get();
            assertTrue(withdrawn == 200 && approved == 409 || withdrawn == 409 && approved == 200);
            assertEquals(
                    withdrawn == 200 ? "WITHDRAWN" : "HIRED",
                    db.queryForObject(
                            "SELECT status FROM m3_appointment WHERE id=?", String.class, id));
        }
    }

    @Test
    void assessmentsRequireEmploymentDatesAndPassedEvidenceBeforeAllowanceAndReceipt()
            throws Exception {
        String job = job(admin, "TEACHING", 1);
        String a = apply(student, job);
        assertEquals(
                403,
                admin.request("POST", "/appointments/" + a + "/decision", decision("APPROVE"))
                        .statusCode());
        teacher.ok("POST", "/appointments/" + a + "/decision", decision("APPROVE"));
        assertEquals(
                400,
                admin.request(
                                "POST",
                                "/appointments/" + a + "/assessments",
                                assessment(true, today.minusMonths(3), today, "OUTSIDE"))
                        .statusCode());
        assertEquals(
                400,
                admin.request(
                                "POST",
                                "/appointments/" + a + "/assessments",
                                assessment(true, today, today.plusDays(1), "FUTURE"))
                        .statusCode());
        String failed =
                admin.ok(
                                "POST",
                                "/appointments/" + a + "/assessments",
                                assessment(
                                        false,
                                        today.minusMonths(2),
                                        today.minusMonths(1),
                                        "FAILED"))
                        .path("id")
                        .asText();
        assertEquals(
                409,
                admin.request(
                                "POST",
                                "/assessments/" + failed + "/allowance",
                                Map.of("amount", 300, "evidenceRef", "TEST"))
                        .statusCode());
        String passed =
                admin.ok(
                                "POST",
                                "/appointments/" + a + "/assessments",
                                assessment(true, today.minusDays(20), today, "PASSED"))
                        .path("id")
                        .asText();
        assertEquals(
                409,
                admin.request(
                                "POST",
                                "/appointments/" + a + "/assessments",
                                assessment(true, today.minusDays(5), today, "OVERLAP"))
                        .statusCode());
        String allowance =
                admin.ok(
                                "POST",
                                "/assessments/" + passed + "/allowance",
                                Map.of("amount", 300, "evidenceRef", "TEST-AMOUNT"))
                        .path("id")
                        .asText();
        assertEquals(
                409,
                admin.request(
                                "POST",
                                "/assessments/" + passed + "/allowance",
                                Map.of("amount", 300, "evidenceRef", "TEST"))
                        .statusCode());
        assertEquals(
                409,
                admin.request("POST", "/payments", payment("ALLOWANCE", allowance, "EARLY", 300))
                        .statusCode());
        admin.ok("POST", "/handovers", handover("ALLOWANCE", allowance));
        admin.ok("POST", "/payments", payment("ALLOWANCE", allowance, "TEST-PAID", 300));
        assertEquals(
                1,
                student.ok("GET", "/resources/ALLOWANCE/" + allowance, null)
                        .path("payments")
                        .size());
        assertEquals(
                403,
                new Browser()
                        .login("student-b")
                        .request("GET", "/resources/ALLOWANCE/" + allowance, null)
                        .statusCode());
    }

    @Test
    void otherAwardsAreSourceQueriesAndResultsNeverLeakToOtherStudentsOrTeachers()
            throws Exception {
        String id =
                admin.ok(
                                "POST",
                                "/other/programs",
                                Map.of(
                                        "title",
                                        "测试专项",
                                        "unitId",
                                        "SEM",
                                        "batchId",
                                        "2024",
                                        "period",
                                        "TEST",
                                        "requirements",
                                        "通知规定",
                                        "missingRules",
                                        "奖金标准待核实",
                                        "sourceRef",
                                        "TEST-NOTICE"))
                        .path("id")
                        .asText();
        admin.ok(
                "POST",
                "/other/programs/" + id + "/results",
                Map.of(
                        "studentId",
                        "M202441093",
                        "result",
                        "虚构来源已有结果",
                        "sourceRef",
                        "TEST-RESULT"));
        assertEquals(1, student.ok("GET", "/other", null).path("results").size());
        var other = new Browser().login("student-b");
        assertEquals(1, other.ok("GET", "/other", null).path("programs").size());
        assertEquals(0, other.ok("GET", "/other", null).path("results").size());
        assertEquals(403, teacher.request("GET", "/other", null).statusCode());
        assertEquals(
                403,
                student.request(
                                "POST",
                                "/other/programs/" + id + "/results",
                                Map.of("studentId", "M202441093", "result", "伪造", "sourceRef", "x"))
                        .statusCode());
    }

    @Test
    void businessFailureRollsBackSubmissionAndReportsBusinessStorageRatherThanAccountFailure()
            throws Exception {
        String id = draft(student, "SCHOLARSHIP", "NATIONAL", "ROLLBACK");
        assertEquals(200, upload(student, id, "test.pdf", "%PDF-virtual").statusCode());
        db.execute("DROP TABLE m3_publicity_member");
        db.execute("DROP TABLE m3_review");
        var response = student.request("POST", "/applications/" + id + "/submit", null);
        assertEquals(503, response.statusCode());
        assertEquals(
                "M3_STORE_UNAVAILABLE", mapper.readTree(response.body()).path("code").asText());
        assertEquals(
                "DRAFT",
                db.queryForObject(
                        "SELECT status FROM m3_application WHERE id=?", String.class, id));
    }

    @Test
    void validationAuthenticationCsrfAndUniqueProjectBatchRemainEnforced() throws Exception {
        assertEquals(401, new Browser().request("GET", "/context", null).statusCode());
        assertEquals(
                403,
                student.send(
                                "POST",
                                "/api/m3/applications",
                                application("SCHOLARSHIP", "NATIONAL", "CSRF", "虚构"),
                                null)
                        .statusCode());
        assertEquals(
                400,
                student.request(
                                "POST",
                                "/applications",
                                application("HONOR", "NATIONAL", "MISMATCH", "虚构"))
                        .statusCode());
        draft(student, "HONOR", "MERIT", "UNIQUE");
        assertEquals(
                409,
                student.request(
                                "POST",
                                "/applications",
                                application("HONOR", "MERIT", "UNIQUE", "重复"))
                        .statusCode());
        assertEquals(
                400, teacher.request("POST", "/jobs", Map.of("kind", "RESEARCH")).statusCode());
    }

    @Test
    void fixtureScriptCanRepeatWithoutOverwritingAndTestReceiptsStayMarked() throws Exception {
        var seed =
                new ResourceDatabasePopulator(
                        new FileSystemResource("database/m3/002-m3-test-data.sql"));
        seed.execute(business);
        db.update("UPDATE m3_application SET statement='保留人工编辑' WHERE id='M3-TEST-NATIONAL-A'");
        seed.execute(business);
        assertEquals(5, db.queryForObject("SELECT COUNT(*) FROM m3_application", Integer.class));
        assertEquals(3, db.queryForObject("SELECT COUNT(*) FROM m3_job", Integer.class));
        assertEquals(
                "保留人工编辑",
                db.queryForObject(
                        "SELECT statement FROM m3_application WHERE id='M3-TEST-NATIONAL-A'",
                        String.class));
        assertEquals(1, teacher.ok("GET", "/appointments", null).size());
        admin.ok("POST", "/handovers", handover("GRANT", "M3-TEST-GRANT-A"));
        var receipt =
                admin.ok(
                        "POST",
                        "/payments",
                        payment("GRANT", "M3-TEST-GRANT-A", "TEST-FIXTURE-RECEIPT", 500));
        assertTrue(receipt.path("testData").asBoolean());
        var other = student.ok("GET", "/other", null);
        assertTrue(other.path("programs").get(0).path("testData").asBoolean());
        // 已确认的不符合资格记录可查看原因，不因没有可交接金额而返回错误。
        String gid =
                admin.ok(
                                "POST",
                                "/grants",
                                grant("M202441093", "TEST-INELIGIBLE", "INELIGIBLE", null, 1))
                        .path("id")
                        .asText();
        admin.ok("POST", "/grants/" + gid + "/confirm", null);
        student.ok("GET", "/grants/" + gid, null);
    }

    @Test
    void mixedPeriodHandoversRollbackWithoutCreatingPartialLists() throws Exception {
        String a =
                admin.ok("POST", "/grants", grant("M202441093", "PERIOD-A", "ELIGIBLE", 500, 1))
                        .path("id")
                        .asText();
        String b =
                admin.ok("POST", "/grants", grant("M202441094", "PERIOD-B", "ELIGIBLE", 600, 1))
                        .path("id")
                        .asText();
        admin.ok("POST", "/grants/" + a + "/confirm", null);
        admin.ok("POST", "/grants/" + b + "/confirm", null);
        var input = new HashMap<>(handover("GRANT", a));
        input.put("resourceIds", List.of(a, b));
        assertEquals(409, admin.request("POST", "/handovers", input).statusCode());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM m3_handover", Integer.class));
        assertEquals(
                2,
                db.queryForObject(
                        "SELECT COUNT(*) FROM m3_grant WHERE status='CONFIRMED'", Integer.class));
    }

    @Test
    void returnedMaterialVersionsRemainDownloadableButRemovedUnsubmittedFilesStayPrivate()
            throws Exception {
        String id = submitted(student, "SCHOLARSHIP", "NATIONAL", "MATERIAL-VERSIONS");
        String old =
                student.ok("GET", "/applications/" + id, null)
                        .path("materials")
                        .get(0)
                        .path("id")
                        .asText();
        teacher.ok("POST", "/applications/" + id + "/decision", decision("RETURN"));
        student.ok("DELETE", "/applications/" + id + "/materials/" + old, null);
        assertEquals(0, student.ok("GET", "/applications/" + id, null).path("materials").size());
        assertEquals(
                200,
                teacher.request("GET", "/applications/" + id + "/materials/" + old, null)
                        .statusCode());
        String neverSubmitted =
                student.data(upload(student, id, "private.pdf", "%PDF-unsubmitted"))
                        .path("id")
                        .asText();
        student.ok("DELETE", "/applications/" + id + "/materials/" + neverSubmitted, null);
        assertEquals(
                404,
                teacher.request("GET", "/applications/" + id + "/materials/" + neverSubmitted, null)
                        .statusCode());
        assertEquals(
                409, student.request("POST", "/applications/" + id + "/submit", null).statusCode());
    }
}
