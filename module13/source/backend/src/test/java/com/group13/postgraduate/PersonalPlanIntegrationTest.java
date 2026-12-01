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

/** 两个隔离H2库的HTTP/JDBC回归；云MySQL与浏览器另行实测。 */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "DB_URL=jdbc:h2:mem:plan-auth;MODE=MySQL;DB_CLOSE_DELAY=-1", "DB_USERNAME=sa", "DB_PASSWORD=",
    "CLOUD_DB_URL=jdbc:h2:mem:plan-business;MODE=MySQL;DB_CLOSE_DELAY=-1", "CLOUD_DB_USER=sa", "CLOUD_DB_PASSWORD="})
@ActiveProfiles({"auth-mysql","cloud-mysql"})
class PersonalPlanIntegrationTest {
    static final String BASE="/api/m1/training-plans", STUDENT="M202441093";
    @LocalServerPort int port;
    @Autowired @Qualifier("accountDataSource") DataSource accounts;
    @Autowired @Qualifier("businessDataSource") DataSource business;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder passwords;
    JdbcTemplate auth,db;
    @BeforeEach void prepare() {
        auth=new JdbcTemplate(accounts);db=new JdbcTemplate(business);
        auth.execute("DROP ALL OBJECTS");db.execute("DROP ALL OBJECTS"); // 仅本类上方声明的隔离H2库。
        new ResourceDatabasePopulator(new FileSystemResource("database/auth/001-account-schema.sql")).execute(accounts);
        new ResourceDatabasePopulator(new FileSystemResource("database/m1/005-supervisor-selection.sql"),
                new FileSystemResource("database/m1/009-training-plans.sql")).execute(business);
        new LocalAccountSeeder(accounts,passwords,"admin123").run(new DefaultApplicationArguments());
    }
    class Browser {
        final HttpClient client=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
        HttpResponse<String> send(String method,String path,Object body,String token) throws Exception {
            var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path));
            if(token!=null)request.header("X-CSRF-TOKEN",token);
            if(body!=null)request.header("Content-Type","application/json");
            return client.send(request.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofString());
        }
        JsonNode data(HttpResponse<String> response) throws Exception {return mapper.readTree(response.body()).path("data");}
        String csrf() throws Exception {return data(send("GET","/api/auth/csrf",null,null)).path("token").asText();}
        HttpResponse<String> change(String method,String path,Object body) throws Exception {return send(method,path,body,csrf());}
        Browser login(String name) throws Exception {assertEquals(200,change("POST","/api/auth/login",Map.of("username",name,"password","admin123")).statusCode());return this;}
        JsonNode get(String path) throws Exception {var r=send("GET",path,null,null);assertEquals(200,r.statusCode(),r.body());return data(r);}
    }
    Map<String,Object> definition(String version,String major,String level,String type) {
        return Map.ofEntries(Map.entry("title","培养计划测试方案"),Map.entry("unitId","SEM"),Map.entry("batchId","2024"),Map.entry("major",major),
                Map.entry("degreeLevel",level),Map.entry("degreeType",type),Map.entry("versionLabel",version),Map.entry("source","隔离测试虚构方案"),Map.entry("demonstration",true),
                Map.entry("minimumCredits",5.5),Map.entry("minimumDegreeCredits",3.5),Map.entry("maxSemester",6),
                Map.entry("courses",List.of(Map.of("code","REQ","name","必修测试课程","category","基础课","credits",3.5,"required",true,"degreeCourse",true),
                        Map.of("code","OPT","name","选修测试课程","category","专业课","credits",2,"required",false,"degreeCourse",false))),
                Map.entry("milestones",List.of(Map.of("code","PROPOSAL","name","开题","required",true))));
    }
    String scheme(Browser admin) throws Exception {
        var context=admin.change("PUT",BASE+"/students/"+STUDENT+"/context",Map.of("degreeLevel","MASTER","degreeType","ACADEMIC"));assertEquals(200,context.statusCode(),context.body());
        var r=admin.change("POST",BASE+"/schemes",definition("v1","管理科学与工程","MASTER","ACADEMIC"));assertEquals(200,r.statusCode(),r.body());return admin.data(r).path("schemeId").asText();
    }
    String create(Browser admin,String scheme) throws Exception {
        var r=admin.change("POST",BASE,Map.of("studentId",STUDENT,"schemeId",scheme,"reason","首次制定或变更计划"));assertEquals(200,r.statusCode(),r.body());return admin.data(r).path("record").path("planId").asText();
    }
    Map<String,Object> content(int revision,boolean complete) {
        return Map.of("revision",revision,"title","个人培养计划","note","虚构的测试课程安排", "courses",complete?List.of(Map.of("courseCode","REQ","semester",1),Map.of("courseCode","OPT","semester",2)):List.of(),
                "milestones",complete?List.of(Map.of("code","PROPOSAL","semester",3,"arrangement","完成文献综述与开题报告")):List.of());
    }
    int revision(Browser browser,String id) throws Exception {return browser.get(BASE+"/"+id).path("record").path("revision").asInt();}
    void save(Browser admin,String id) throws Exception {var r=admin.change("PUT",BASE+"/"+id,content(revision(admin,id),true));assertEquals(200,r.statusCode(),r.body());}
    HttpResponse<String> act(Browser browser,String id,String action) throws Exception {return browser.change("POST",BASE+"/"+id+"/"+action,Map.of("revision",revision(browser,id),"opinion","核对课程与环节安排"));}
    void ok(Browser browser,String id,String action) throws Exception {var r=act(browser,id,action);assertEquals(200,r.statusCode(),r.body());}
    String ready(Browser admin,String scheme) throws Exception {String id=create(admin,scheme);save(admin,id);ok(admin,id,"submit");return id;}
    @Test void schemeCanBeRegisteredWithoutImplementationReferences() throws Exception {
        var a=new Browser().login("admin");
        var input=new HashMap<>(definition("v1","管理科学与工程","MASTER","ACADEMIC"));
        input.remove("source");input.remove("demonstration");
        var result=a.change("POST",BASE+"/schemes",input);
        assertEquals(200,result.statusCode(),result.body());
        assertFalse(a.data(result).path("definition").path("demonstration").asBoolean());
    }
    @Test void fullWorkflowKeepsSnapshotsAndStudentsCannotWrite() throws Exception {
        var a=new Browser().login("admin");var t=new Browser().login("teacher-a");var s=new Browser().login("student-a");
        String id=ready(a,scheme(a));assertTrue(id.matches("M102[0-9]{10}"));
        assertEquals(409,act(a,id,"confirm").statusCode());ok(t,id,"approve");ok(a,id,"confirm");
        var result=s.get(BASE+"/"+id);assertEquals("CONFIRMED",result.path("record").path("status").asText());
        assertEquals(5.5,result.path("totalCredits").asDouble());assertEquals(3.5,result.path("degreeCredits").asDouble());
        assertEquals(5,result.path("history").size());assertEquals(2,result.path("history").get(1).path("content").path("courses").size());
        assertEquals(403,s.change("PUT",BASE+"/"+id,content(0,true)).statusCode());
        assertEquals(409,a.change("PUT",BASE+"/"+id,content(revision(a,id),true)).statusCode());
    }
    @Test void bothReturnsRequireTeacherConfirmationAgain() throws Exception {
        var a=new Browser().login("admin");var t=new Browser().login("teacher-a");String id=ready(a,scheme(a));
        ok(t,id,"teacher-return");save(a,id);ok(a,id,"submit");ok(t,id,"approve");ok(a,id,"admin-return");
        ok(a,id,"submit");assertEquals(409,act(a,id,"confirm").statusCode());ok(t,id,"approve");ok(a,id,"confirm");
        assertEquals(11,a.get(BASE+"/"+id).path("history").size());
    }
    @Test void newVersionReplacesOldOnlyAfterFiling() throws Exception {
        var a=new Browser().login("admin");var t=new Browser().login("teacher-a");String scheme=scheme(a),old=ready(a,scheme);
        ok(t,old,"approve");ok(a,old,"confirm");String next=create(a,scheme);
        assertEquals(2,a.get(BASE+"/"+next).path("record").path("content").path("courses").size());
        assertEquals("CONFIRMED",a.get(BASE+"/"+old).path("record").path("status").asText());
        ok(a,next,"submit");ok(t,next,"approve");ok(a,next,"confirm");
        assertEquals("SUPERSEDED",a.get(BASE+"/"+old).path("record").path("status").asText());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM m1_personal_training_plan WHERE status='CONFIRMED'",Integer.class));
    }
    @Test void ownershipGuidanceAndManagementScopeAreChecked() throws Exception {
        var a=new Browser().login("admin");String id=ready(a,scheme(a));
        for(String name:List.of("student-b","teacher-b")) {
            var other=new Browser().login(name);assertEquals(0,other.get(BASE).size());
            assertEquals(403,other.send("GET",BASE+"/"+id,null,null).statusCode());
        }
        auth.update("DELETE FROM scaffold_auth_scope WHERE user_id='local-admin' AND module='M1'");
        var noScope=new Browser().login("admin");assertEquals(403,noScope.send("GET",BASE+"/"+id,null,null).statusCode());
        assertEquals(403,noScope.change("POST",BASE+"/schemes",definition("x","管理科学与工程","MASTER","ACADEMIC")).statusCode());
    }
    @Test void emptyDraftCannotSubmitAndMissingRequirementsCannotPass() throws Exception {
        var a=new Browser().login("admin");String id=create(a,scheme(a));assertEquals(400,act(a,id,"submit").statusCode());
        var incomplete=new HashMap<>(content(0,true));incomplete.put("courses",List.of(Map.of("courseCode","OPT","semester",1)));
        assertEquals(200,a.change("PUT",BASE+"/"+id,incomplete).statusCode());assertEquals(400,act(a,id,"submit").statusCode());
        assertEquals("DRAFT",a.get(BASE+"/"+id).path("record").path("status").asText());
    }
    @Test void unknownRepeatedAndOutOfRangeCoursesAreRejected() throws Exception {
        var a=new Browser().login("admin");String id=create(a,scheme(a));
        for(var courses:List.of(List.of(Map.of("courseCode","FOREIGN","semester",1)),List.of(Map.of("courseCode","REQ","semester",1),Map.of("courseCode","REQ","semester",2)),List.of(Map.of("courseCode","REQ","semester",7)))) {
            var input=new HashMap<>(content(0,true));input.put("courses",courses);assertEquals(400,a.change("PUT",BASE+"/"+id,input).statusCode());
        }
        var bad=new HashMap<>(content(0,true));bad.put("courses",List.of(Map.of("courseCode","REQ","semester",0)));assertEquals(400,a.change("PUT",BASE+"/"+id,bad).statusCode());
    }
    @Test void schemeMatchingUsesAllProgramDimensions() throws Exception {
        var a=new Browser().login("admin");scheme(a);
        for(var d:List.of(definition("wrong-major","工商管理","MASTER","ACADEMIC"),definition("wrong-level","管理科学与工程","DOCTOR","ACADEMIC"),definition("wrong-type","管理科学与工程","MASTER","PROFESSIONAL"))) {
            var registered=a.change("POST",BASE+"/schemes",d);assertEquals(200,registered.statusCode());
            assertEquals(400,a.change("POST",BASE,Map.of("studentId",STUDENT,"schemeId",a.data(registered).path("schemeId").asText(),"reason","不能匹配的方案")).statusCode());
        }
        assertEquals(1,a.get(BASE+"/schemes?studentId="+STUDENT).size());
    }
    @Test void missingContextAndUnconfirmedSupervisorBlockCreation() throws Exception {
        var a=new Browser().login("admin");String scheme=scheme(a);
        db.update("UPDATE m1_plan_student_context SET degree_level=NULL WHERE student_id=?",STUDENT);
        assertEquals(400,a.change("POST",BASE,Map.of("studentId",STUDENT,"schemeId",scheme,"reason","未核对培养信息")).statusCode());
        a.change("PUT",BASE+"/students/"+STUDENT+"/context",Map.of("degreeLevel","MASTER","degreeType","ACADEMIC"));
        auth.update("UPDATE scaffold_auth_guidance SET active=FALSE WHERE student_id=?",STUDENT);
        assertEquals(409,a.change("POST",BASE,Map.of("studentId",STUDENT,"schemeId",scheme,"reason","未确认导师")).statusCode());
    }
    @Test void optimisticRevisionAndDuplicatePendingGuardAgainstLostUpdates() throws Exception {
        var a=new Browser().login("admin");String scheme=scheme(a),id=create(a,scheme);save(a,id);
        assertEquals(409,a.change("PUT",BASE+"/"+id,content(0,true)).statusCode());
        assertEquals(409,a.change("POST",BASE,Map.of("studentId",STUDENT,"schemeId",scheme,"reason","重复待办")).statusCode());
        assertEquals(409,a.change("PUT",BASE+"/students/"+STUDENT+"/context",Map.of("degreeLevel","DOCTOR","degreeType","ACADEMIC")).statusCode());
    }
    @Test void concurrentCreationAndReviewHaveOneWinner() throws Exception {
        var a=new Browser().login("admin");String scheme=scheme(a),token=a.csrf();
        var body=Map.of("studentId",STUDENT,"schemeId",scheme,"reason","并发建版");
        var executor=Executors.newFixedThreadPool(2);
        try {
            var futures=executor.invokeAll(List.<Callable<Integer>>of(()->a.send("POST",BASE,body,token).statusCode(),()->a.send("POST",BASE,body,token).statusCode()));
            assertEquals(List.of(200,409),futures.stream().map(f->{try{return f.get();}catch(Exception e){throw new RuntimeException(e);}}).sorted().toList());
            String id=a.get(BASE).get(0).path("record").path("planId").asText();save(a,id);ok(a,id,"submit");
            var t=new Browser().login("teacher-a");String csrf=t.csrf();var decision=Map.of("revision",revision(t,id),"opinion","并发确认");
            var reviews=executor.invokeAll(List.<Callable<Integer>>of(()->t.send("POST",BASE+"/"+id+"/approve",decision,csrf).statusCode(),()->t.send("POST",BASE+"/"+id+"/approve",decision,csrf).statusCode()));
            assertEquals(List.of(200,409),reviews.stream().map(f->{try{return f.get();}catch(Exception e){throw new RuntimeException(e);}}).sorted().toList());
        } finally {executor.shutdownNow();}
    }
    @Test void historyFailureRollsBackPlanUpdate() throws Exception {
        var a=new Browser().login("admin");String id=create(a,scheme(a));db.execute("DROP TABLE m1_plan_history");
        assertEquals(503,a.change("PUT",BASE+"/"+id,content(0,true)).statusCode());
        assertEquals(0,db.queryForObject("SELECT revision FROM m1_personal_training_plan WHERE plan_id=?",Integer.class,id));
    }
    @Test void changedGuidanceBlocksReviewButAdminCanCancelPending() throws Exception {
        var a=new Browser().login("admin");String id=ready(a,scheme(a));
        db.update("INSERT INTO m1_supervisor_selection (student_id,teacher_id) VALUES (?,?)",STUDENT,"E202600003");
        var t=new Browser().login("teacher-b");assertEquals(403,act(t,id,"approve").statusCode());
        ok(a,id,"cancel");assertEquals("CANCELLED",a.get(BASE+"/"+id).path("record").path("status").asText());
    }
    @Test void schemeValidationAndNonAdminRegistrationAreEnforced() throws Exception {
        var a=new Browser().login("admin");scheme(a);
        assertEquals(409,a.change("POST",BASE+"/schemes",definition("v1","管理科学与工程","MASTER","ACADEMIC")).statusCode());
        var d=new HashMap<>(definition("bad","管理科学与工程","MASTER","ACADEMIC"));d.put("minimumCredits",99);
        assertEquals(400,a.change("POST",BASE+"/schemes",d).statusCode());
        for(String name:List.of("student-a","teacher-a"))assertEquals(403,new Browser().login(name).change("POST",BASE+"/schemes",d).statusCode());
    }
}
