package com.group13.postgraduate;

import java.net.*;
import java.net.http.*;
import java.util.*;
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

/** 真实HTTP + JDBC；两个独立H2内存库，只作为自动回归，不冒充云MySQL联调。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "DB_URL=jdbc:h2:mem:practice-auth;MODE=MySQL;DB_CLOSE_DELAY=-1", "DB_USERNAME=sa", "DB_PASSWORD=",
    "CLOUD_DB_URL=jdbc:h2:mem:practice-business;MODE=MySQL;DB_CLOSE_DELAY=-1", "CLOUD_DB_USER=sa", "CLOUD_DB_PASSWORD=" })
@ActiveProfiles({"auth-mysql", "cloud-mysql"})
class PracticeSubmissionIntegrationTest {
    static final String BASE = "/api/m1/practice-submissions";
    @LocalServerPort int port;
    @Autowired @Qualifier("accountDataSource") DataSource accounts;
    @Autowired @Qualifier("businessDataSource") DataSource business;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper mapper;
    JdbcTemplate auth;
    JdbcTemplate db;

    @BeforeEach void prepare() {
        auth = new JdbcTemplate(accounts); db = new JdbcTemplate(business);
        auth.execute("DROP ALL OBJECTS"); db.execute("DROP ALL OBJECTS"); // 仅上方明确声明的隔离H2内存库。
        new ResourceDatabasePopulator(new FileSystemResource("database/auth/001-account-schema.sql")).execute(accounts);
        new ResourceDatabasePopulator(new FileSystemResource("database/m1/006-professional-practice.sql"),
                new FileSystemResource("database/m1/005-supervisor-selection.sql")).execute(business);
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
            var r = mutate("POST", BASE, input("数字化管理专业实践"));
            assertEquals(200, r.statusCode(), r.body());
            return data(r).path("record").path("submissionId").asText();
        }
    }
    String input(String title) throws Exception {
        return mapper.writeValueAsString(Map.of("title",title,"summary","参与业务流程分析和信息系统需求整理", "segments",List.of(
            Map.of("organization","远航科技有限公司","position","信息系统助理","startDate","2026-01-01","endDate","2026-01-31","workContent","整理业务需求"),
            Map.of("organization","启明咨询有限公司","position","数据分析助理","startDate","2026-02-01","endDate","2026-02-28","workContent","分析运营数据"))));
    }
    HttpResponse<String> upload(Browser browser,String id,String kind,String name,String content) throws Exception {
        String boundary="PracticeBoundary";
        String body="--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\""+name+"\"\r\nContent-Type: application/pdf\r\n\r\n"+content+"\r\n--"+boundary+"--\r\n";
        var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+BASE+"/"+id+"/materials?kind="+kind))
            .header("X-CSRF-TOKEN",browser.csrf()).header("Content-Type","multipart/form-data; boundary="+boundary)
            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return browser.client.send(request,HttpResponse.BodyHandlers.ofString());
    }
    String material(Browser browser,String id,String kind) throws Exception {
        var result=upload(browser,id,kind,"practice.pdf","%PDF-1.4 practice material");
        assertEquals(200,result.statusCode(),result.body());return browser.data(result).path("materialId").asText();
    }
    String ready(Browser student) throws Exception {
        String id=student.create();material(student,id,"REPORT");material(student,id,"PROOF");
        assertEquals(200,student.mutate("POST",BASE+"/"+id+"/submit",null).statusCode());return id;
    }
    String decision(String action) throws Exception { return mapper.writeValueAsString(Map.of("decision",action,"opinion","已核验实践报告、证明及实际考核结论")); }
    HttpResponse<String> act(Browser browser,String id,String endpoint,String action) throws Exception {
        return browser.mutate("POST",BASE+"/"+id+"/"+endpoint,decision(action));
    }
    JsonNode detail(Browser browser,String id) throws Exception {return browser.data(browser.send("GET",BASE+"/"+id,null,null));}
    @Test void threeRolesRegisterBothAssessmentOutcomesForMultipleSegments() throws Exception {
        var student=new Browser().login("student-a");var teacher=new Browser().login("teacher-a");var admin=new Browser().login("admin");
        for(String outcome:List.of("PASSED","FAILED")) {
            String id=ready(student);
            assertTrue(id.matches("M106[0-9]{10}"));
            assertEquals(59,detail(student,id).path("totalDays").asLong());
            assertEquals(409,act(admin,id,"confirm",outcome).statusCode());
            assertEquals(200,act(teacher,id,"review","APPROVE").statusCode());
            assertEquals(200,act(admin,id,"confirm",outcome).statusCode());
            var saved=detail(student,id);assertEquals(outcome,saved.path("record").path("status").asText());
            assertEquals(2,saved.path("record").path("content").path("segments").size());
            assertEquals(3,saved.path("reviews").size());
            assertEquals(409,student.mutate("PUT",BASE+"/"+id,input("不能修改最终结论")).statusCode());
            assertEquals(409,student.mutate("DELETE",BASE+"/"+id,null).statusCode());
        }
    }
    @Test void returnsKeepHistoryAndMustGoThroughTeacherAgain() throws Exception {
        var s=new Browser().login("student-a");var t=new Browser().login("teacher-a");var a=new Browser().login("admin");
        String id=ready(s);
        assertEquals(200,act(t,id,"review","RETURN").statusCode());
        assertEquals("TEACHER_RETURNED",detail(s,id).path("record").path("status").asText());
        assertEquals(200,s.mutate("PUT",BASE+"/"+id,input("补充后的实践总结")).statusCode());
        assertEquals(409,s.mutate("DELETE",BASE+"/"+id,null).statusCode());
        s.mutate("POST",BASE+"/"+id+"/submit",null);act(t,id,"review","APPROVE");
        assertEquals(200,act(a,id,"confirm","RETURN").statusCode());
        assertEquals("ADMIN_RETURNED",detail(s,id).path("record").path("status").asText());
        assertEquals(200,s.mutate("POST",BASE+"/"+id+"/submit",null).statusCode());
        assertEquals(409,act(a,id,"confirm","PASSED").statusCode());
        act(t,id,"review","APPROVE");act(a,id,"confirm","PASSED");
        assertEquals(8,detail(s,id).path("reviews").size());
    }
    @Test void studentTeacherAndAdminScopeProtectListsRecordsAndFiles() throws Exception {
        var s=new Browser().login("student-a");var t=new Browser().login("teacher-a");var a=new Browser().login("admin");
        String draft=s.create(),mid=material(s,draft,"REPORT");
        assertEquals(0,t.data(t.send("GET",BASE,null,null)).size());
        assertEquals(403,t.send("GET",BASE+"/"+draft,null,null).statusCode());
        assertEquals(403,a.send("GET",BASE+"/"+draft+"/materials/"+mid,null,null).statusCode());
        material(s,draft,"PROOF");s.mutate("POST",BASE+"/"+draft+"/submit",null);
        for(String name:List.of("student-b","teacher-b")) {
            var other=new Browser().login(name);
            assertEquals(0,other.data(other.send("GET",BASE,null,null)).size());
            assertEquals(403,other.send("GET",BASE+"/"+draft,null,null).statusCode());
            assertEquals(403,other.send("GET",BASE+"/"+draft+"/materials/"+mid,null,null).statusCode());
            assertEquals(403,other.send("GET",BASE+"?studentId=M202441093",null,null).statusCode());
        }
        assertEquals(200,t.send("GET",BASE+"/"+draft+"/materials/"+mid,null,null).statusCode());
        auth.update("DELETE FROM scaffold_auth_scope WHERE user_id='local-admin' AND module='M1'");
        assertEquals(0,a.data(a.send("GET",BASE,null,null)).size());
        assertEquals(403,a.send("GET",BASE+"/"+draft,null,null).statusCode());
        auth.update("DELETE FROM scaffold_auth_permission WHERE user_id='local-teacher-a' AND permission='PRACTICE_READ'");
        assertEquals(403,t.send("GET",BASE,null,null).statusCode());
    }
    @Test void materialKindsDateRulesAndRoleActionsAreValidated() throws Exception {
        var s=new Browser().login("student-a");var t=new Browser().login("teacher-a");var a=new Browser().login("admin");
        for(String invalid:List.of(input(" "), input("日期倒置").replace("2026-01-31","2025-12-31"),
                input("未来日期").replace("2026-02-28","2999-02-28"),input("日期重叠").replace("2026-02-01","2026-01-30"),
                "{\"title\":\"无实践段\",\"summary\":\"总结\",\"segments\":[]}",
                input("空字段").replace("信息系统助理"," "))) {
            assertEquals(400,s.mutate("POST",BASE,invalid).statusCode(),invalid);
        }
        String id=s.create();
        assertEquals(409,s.mutate("POST",BASE+"/"+id+"/submit",null).statusCode());
        material(s,id,"REPORT");assertEquals(409,s.mutate("POST",BASE+"/"+id+"/submit",null).statusCode());
        assertEquals(400,upload(s,id,"OTHER","a.pdf","%PDF-1.4").statusCode());
        assertEquals(400,upload(s,id,"PROOF","a.pdf","not a PDF").statusCode());
        material(s,id,"PROOF");s.mutate("POST",BASE+"/"+id+"/submit",null);
        assertEquals(400,act(t,id,"review","PASSED").statusCode());
        assertEquals(403,act(s,id,"review","APPROVE").statusCode());
        assertEquals(400,t.mutate("POST",BASE+"/"+id+"/review","{\"decision\":\"APPROVE\",\"opinion\":\" \"}").statusCode());
        act(t,id,"review","APPROVE");assertEquals(400,act(a,id,"confirm","APPROVE").statusCode());
    }
    @Test void filesAndContentLockAfterSubmissionAndDraftDeletionIsIsolated() throws Exception {
        var s=new Browser().login("student-a");String id=s.create(),mid=material(s,id,"REPORT");
        for(int i=0;i<4;i++) material(s,id,"PROOF");
        assertEquals(409,upload(s,id,"PROOF","sixth.pdf","%PDF-1.4").statusCode());
        s.mutate("POST",BASE+"/"+id+"/submit",null);
        assertEquals(409,upload(s,id,"PROOF","extra.pdf","%PDF-1.4").statusCode());
        assertEquals(409,s.mutate("DELETE",BASE+"/"+id+"/materials/"+mid,null).statusCode());
        assertEquals(409,s.mutate("PUT",BASE+"/"+id,input("锁定内容")).statusCode());
        String draft=s.create();material(s,draft,"REPORT");
        assertEquals(200,s.mutate("DELETE",BASE+"/"+draft,null).statusCode());
        assertEquals(5,db.queryForObject("SELECT COUNT(*) FROM m1_practice_material",Integer.class));
        assertEquals(0,new JdbcTemplate(accounts).queryForObject("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME='M1_PRACTICE_SUBMISSION'",Integer.class));
    }
    @Test void concurrentTeacherReviewsHaveOneWinnerAndOneHistoryEntry() throws Exception {
        var s=new Browser().login("student-a");String id=ready(s);
        var t1=new Browser().login("teacher-a");var t2=new Browser().login("teacher-a");
        try(var pool=Executors.newFixedThreadPool(2)) {
            var first=pool.submit(() -> act(t1,id,"review","APPROVE").statusCode());
            var second=pool.submit(() -> act(t2,id,"review","RETURN").statusCode());
            assertEquals(List.of(200,409),List.of(first.get(),second.get()).stream().sorted().toList());
        }
        assertEquals(2,detail(s,id).path("reviews").size());
    }
    @Test void cloudConfirmedSupervisorsImmediatelyGainAndLosePracticeAccess() throws Exception {
        var s=new Browser().login("student-a");String id=ready(s);
        var previous=new Browser().login("teacher-a");var current=new Browser().login("teacher-b");
        db.update("INSERT INTO m1_supervisor_selection(student_id,teacher_id) VALUES ('M202441093','E202600003')");
        assertEquals(403,previous.send("GET",BASE+"/"+id,null,null).statusCode());
        assertEquals(200,current.send("GET",BASE+"/"+id,null,null).statusCode());
        assertEquals(200,act(current,id,"review","APPROVE").statusCode());
    }
    @Test void databaseFailureIsReportedWithoutWritingIntoAccounts() throws Exception {
        var s=new Browser().login("student-a");
        db.execute("DROP TABLE m1_practice_review");
        var response=s.mutate("POST",BASE,input("数据库故障"));
        assertEquals(503,response.statusCode());
        assertEquals("PRACTICE_STORE_UNAVAILABLE",mapper.readTree(response.body()).path("code").asText());
    }
}
