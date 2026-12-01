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
    "DB_URL=jdbc:h2:mem:submission-auth;MODE=MySQL;DB_CLOSE_DELAY=-1", "DB_USERNAME=sa", "DB_PASSWORD=",
    "CLOUD_DB_URL=jdbc:h2:mem:submission-business;MODE=MySQL;DB_CLOSE_DELAY=-1", "CLOUD_DB_USER=sa", "CLOUD_DB_PASSWORD=" })
@ActiveProfiles({"auth-mysql", "cloud-mysql"})
class AcademicSubmissionIntegrationTest {
    static final String BASE = "/api/m1/academic-submissions";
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
        String schema;
        try { schema = java.nio.file.Files.readString(java.nio.file.Path.of("database/m1/002-academic-submission.sql")); }
        catch (Exception e) { throw new RuntimeException(e); }
        // H2只执行表结构；MySQL JSON_OBJECT迁移单独在实际云库核验。
        for (String sql : schema.substring(0, schema.indexOf("INSERT INTO m1_academic_submission")).split(";"))
            if (!sql.isBlank()) db.execute(sql);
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
            return data(r).path("record").path("submissionId").asText();
        }
    }
    String input(String title) throws Exception { return input(title,"ACTIVITY"); }
    String input(String title, String category) throws Exception {
        return mapper.writeValueAsString(Map.ofEntries(Map.entry("category",category),Map.entry("title",title),
            Map.entry("occurredOn","2026-01-02"),Map.entry("summary","学术成果内容"),Map.entry("activityType","LECTURE"),
            Map.entry("participationRole","PRESENTER"),Map.entry("languageCode","EN"),Map.entry("venue","管理学术会议"),
            Map.entry("authors","小明、李华"),Map.entry("publicationStatus","PUBLISHED")));
    }
    HttpResponse<String> upload(Browser b, String id, String name, String content) throws Exception {
        String boundary="M13Boundary";
        String body="--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\""+name+"\"\r\nContent-Type: application/pdf\r\n\r\n"+content+"\r\n--"+boundary+"--\r\n";
        var req=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+BASE+"/"+id+"/materials"))
                .header("X-CSRF-TOKEN",b.csrf()).header("Content-Type","multipart/form-data; boundary="+boundary)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return b.client.send(req,HttpResponse.BodyHandlers.ofString());
    }
    String material(Browser b, String id) throws Exception {
        var r=upload(b,id,"proof.pdf","%PDF-1.4 classroom proof");
        assertEquals(200,r.statusCode(),r.body()); return b.data(r).path("materialId").asText();
    }
    String decision(boolean approve) { return "{\"approved\":"+approve+",\"opinion\":\"已核对材料\",\"recognizedActivity\":true}"; }
    String status(Browser b,String id) throws Exception { return b.data(b.send("GET",BASE+"/"+id,null,null)).path("record").path("status").asText(); }
    @Test void allThreeCategoriesCompleteTheWorkflowAndOnlyActivitiesCount() throws Exception {
        var s=new Browser().login("student-a"); var t=new Browser().login("teacher-a"); var a=new Browser().login("admin");
        for (String category:List.of("ACTIVITY","JOURNAL_PAPER","CONFERENCE_PAPER")) {
            var r=s.mutate("POST",BASE,input("三类申报",category)); assertEquals(200,r.statusCode(),r.body());
            String id=s.data(r).path("record").path("submissionId").asText();
            assertEquals(0,t.data(t.send("GET",BASE,null,null)).size() - db.queryForObject("SELECT COUNT(*) FROM m1_academic_submission WHERE status='CONFIRMED'",Integer.class));
            assertEquals(403,t.send("GET",BASE+"/"+id,null,null).statusCode());
            assertEquals(409,s.mutate("POST",BASE+"/"+id+"/submit",null).statusCode());
            String mid=material(s,id);
            assertEquals(200,s.mutate("POST",BASE+"/"+id+"/submit",null).statusCode());
            assertEquals(409,a.mutate("POST",BASE+"/"+id+"/confirm",decision(true)).statusCode());
            assertEquals(200,t.send("GET",BASE+"/"+id+"/materials/"+mid,null,null).statusCode());
            assertEquals(200,t.mutate("POST",BASE+"/"+id+"/review",decision(true)).statusCode());
            assertEquals("WAIT_ADMIN",status(s,id));
            assertEquals(200,a.mutate("POST",BASE+"/"+id+"/confirm",decision(true)).statusCode());
            var saved=s.data(s.send("GET",BASE+"/"+id,null,null));
            assertEquals("CONFIRMED",saved.path("record").path("status").asText());
            assertEquals(category.equals("ACTIVITY"),saved.path("record").path("recognizedActivity").asBoolean());
            assertEquals(3,saved.path("reviews").size());
            assertEquals("SUBMIT",saved.path("reviews").get(0).path("actionCode").asText());
        }
    }
    @Test void submittedContentAndFilesAreLockedAndReturnRequiresTeacherAgain() throws Exception {
        var s=new Browser().login("student-a"); var t=new Browser().login("teacher-a"); var a=new Browser().login("admin");
        String id=s.create(),mid=material(s,id);
        s.mutate("POST",BASE+"/"+id+"/submit",null);
        assertEquals(409,s.mutate("PUT",BASE+"/"+id,input("修改")).statusCode());
        assertEquals(409,s.mutate("DELETE",BASE+"/"+id,null).statusCode());
        assertEquals(409,upload(s,id,"other.pdf","%PDF-proof").statusCode());
        assertEquals(409,s.mutate("DELETE",BASE+"/"+id+"/materials/"+mid,null).statusCode());
        assertEquals(200,t.mutate("POST",BASE+"/"+id+"/review",decision(false)).statusCode());
        assertEquals(200,s.mutate("PUT",BASE+"/"+id,input("补充说明")).statusCode());
        assertEquals(409,s.mutate("DELETE",BASE+"/"+id,null).statusCode());
        s.mutate("POST",BASE+"/"+id+"/submit",null);t.mutate("POST",BASE+"/"+id+"/review",decision(true));
        assertEquals(200,a.mutate("POST",BASE+"/"+id+"/confirm",decision(false)).statusCode());
        assertEquals("ADMIN_RETURNED",status(s,id));
        s.mutate("POST",BASE+"/"+id+"/submit",null);
        assertEquals("WAIT_TEACHER",status(s,id));
        assertEquals(409,a.mutate("POST",BASE+"/"+id+"/confirm",decision(true)).statusCode());
    }
    @Test void ownershipGuidanceScopeAndPermissionsProtectRecordsAndDownloads() throws Exception {
        var s=new Browser().login("student-a"); String id=s.create(),mid=material(s,id);
        s.mutate("POST",BASE+"/"+id+"/submit",null);
        for(String name:List.of("student-b","teacher-b")) {
            var b=new Browser().login(name);
            assertEquals(0,b.data(b.send("GET",BASE,null,null)).size());
            assertEquals(403,b.send("GET",BASE+"/"+id,null,null).statusCode());
            assertEquals(403,b.send("GET",BASE+"/"+id+"/materials/"+mid,null,null).statusCode());
            assertEquals(403,b.mutate("POST",BASE+"/"+id+"/review",decision(true)).statusCode());
        }
        assertEquals(403,s.mutate("POST",BASE+"/"+id+"/review",decision(true)).statusCode());
        var t=new Browser().login("teacher-a");
        assertEquals(403,t.mutate("POST",BASE+"/"+id+"/confirm",decision(true)).statusCode());
        auth.update("UPDATE scaffold_auth_guidance SET active=FALSE");
        assertEquals(403,t.mutate("POST",BASE+"/"+id+"/review",decision(true)).statusCode());
        var a=new Browser().login("admin");db.update("UPDATE m1_academic_submission SET batch_id='2025' WHERE submission_id=?",id);
        assertEquals(0,a.data(a.send("GET",BASE,null,null)).size());
        assertEquals(403,a.send("GET",BASE+"/"+id+"/materials/"+mid,null,null).statusCode());
    }
    @Test void invalidPapersFilesAndMissingReviewOpinionAreRejected() throws Exception {
        var s=new Browser().login("student-a"); String id=s.create();
        assertEquals(400,s.mutate("POST",BASE,input("论文","JOURNAL_PAPER").replace("管理学术会议","")).statusCode());
        assertEquals(400,upload(s,id,"fake.pdf","not a PDF").statusCode());
        assertEquals(400,upload(s,id,"run.exe","%PDF-fake").statusCode());
        String mid=material(s,id);
        assertEquals(200,s.mutate("DELETE",BASE+"/"+id+"/materials/"+mid,null).statusCode());
        assertEquals(409,s.mutate("POST",BASE+"/"+id+"/submit",null).statusCode());
        for(int i=0;i<5;i++) material(s,id);
        assertEquals(409,upload(s,id,"sixth.pdf","%PDF-extra").statusCode());
        s.mutate("POST",BASE+"/"+id+"/submit",null);
        var t=new Browser().login("teacher-a");
        assertEquals(400,t.mutate("POST",BASE+"/"+id+"/review","{\"approved\":true,\"opinion\":\" \"}").statusCode());
        assertEquals("WAIT_TEACHER",status(s,id));
    }
    @Test void doubleReviewSerializesAndDoesNotDuplicateHistory() throws Exception {
        var s=new Browser().login("student-a"); String id=s.create(); material(s,id); s.mutate("POST",BASE+"/"+id+"/submit",null);
        var t1=new Browser().login("teacher-a"); var t2=new Browser().login("teacher-a");
        try(var pool=Executors.newFixedThreadPool(2)) {
            var f1=pool.submit(() -> t1.mutate("POST",BASE+"/"+id+"/review",decision(true)).statusCode());
            var f2=pool.submit(() -> t2.mutate("POST",BASE+"/"+id+"/review",decision(true)).statusCode());
            assertEquals(Set.of(200,409),Set.of(f1.get(),f2.get()));
        }
        assertEquals(2,s.data(s.send("GET",BASE+"/"+id,null,null)).path("reviews").size());
    }
    @Test void draftDeletionCleansOnlyItsMaterialsAndDatabaseFailureIsAccurate() throws Exception {
        var s=new Browser().login("student-a");String id=s.create();material(s,id);
        assertEquals(200,s.mutate("DELETE",BASE+"/"+id,null).statusCode());
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM m1_academic_material",Integer.class));
        db.execute("DROP TABLE m1_academic_review");
        var r=s.mutate("POST",BASE,input("存储失败"));
        assertEquals(503,r.statusCode());
        assertEquals("ACADEMIC_STORE_UNAVAILABLE",mapper.readTree(r.body()).path("code").asText());
    }
}
