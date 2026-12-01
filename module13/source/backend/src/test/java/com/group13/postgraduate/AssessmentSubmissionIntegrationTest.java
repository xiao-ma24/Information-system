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
    "DB_URL=jdbc:h2:mem:assessment-auth;MODE=MySQL;DB_CLOSE_DELAY=-1", "DB_USERNAME=sa", "DB_PASSWORD=",
    "CLOUD_DB_URL=jdbc:h2:mem:assessment-business;MODE=MySQL;DB_CLOSE_DELAY=-1", "CLOUD_DB_USER=sa", "CLOUD_DB_PASSWORD=" })
@ActiveProfiles({"auth-mysql", "cloud-mysql"})
class AssessmentSubmissionIntegrationTest {
    static final String BASE = "/api/m1/assessments";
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
        new ResourceDatabasePopulator(new FileSystemResource("database/m1/007-research-assessment.sql"),
                new FileSystemResource("database/m1/008-assessment-review-details.sql"),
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
        String create(String stage,String proposalId) throws Exception {
            var response=mutate("POST",base(stage),input(stage,proposalId));
            assertEquals(200,response.statusCode(),response.body());
            return data(response).path("record").path("submissionId").asText();
        }
    }

    String base(String stage) { return BASE+"/"+stage; }
    String path(String stage,String id) { return base(stage)+"/"+id; }
    String input(String stage,String proposalId) throws Exception {
        var fields=new HashMap<String,Object>();
        fields.put("topicTitle","企业采购流程数字化研究"); fields.put("reportDate",stage.equals("proposal") ? "2026-01-10" : "2026-08-10");
        fields.put("summary","研究业务流程、关键问题与阶段成果"); fields.put("nextPlan","完成调研、数据分析和论文撰写");
        if(proposalId!=null) fields.put("proposalId",proposalId);
        return mapper.writeValueAsString(fields);
    }
    HttpResponse<String> upload(Browser browser,String stage,String id,String kind,String name,String content) throws Exception {
        String boundary="AssessmentBoundary";
        String body="--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\""+name+"\"\r\nContent-Type: application/pdf\r\n\r\n"+content+"\r\n--"+boundary+"--\r\n";
        var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path(stage,id)+"/materials?kind="+kind))
            .header("X-CSRF-TOKEN",browser.csrf()).header("Content-Type","multipart/form-data; boundary="+boundary)
            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return browser.client.send(request,HttpResponse.BodyHandlers.ofString());
    }
    String material(Browser browser,String stage,String id,String kind) throws Exception {
        var response=upload(browser,stage,id,kind,"report.pdf","%PDF-1.4 assessment material");
        assertEquals(200,response.statusCode(),response.body());return browser.data(response).path("materialId").asText();
    }
    String ready(Browser student,String stage,String proposalId) throws Exception {
        String id=student.create(stage,proposalId);material(student,stage,id,"REPORT");
        if(stage.equals("proposal")) material(student,stage,id,"LITERATURE");
        assertEquals(200,student.mutate("POST",path(stage,id)+"/submit",null).statusCode());return id;
    }
    HttpResponse<String> act(Browser browser,String stage,String id,String endpoint,String action) throws Exception {
        return browser.mutate("POST",path(stage,id)+"/"+endpoint,mapper.writeValueAsString(decision(stage,endpoint,action)));
    }
    Map<String,Object> decision(String stage,String endpoint,String action) {
        var body=new HashMap<String,Object>();
        body.put("decision",action);body.put("opinion","核验材料并填写实际考核意见");
        body.put("assessedOn",stage.equals("proposal") ? "2026-01-20" : "2026-08-20");
        if(endpoint.equals("confirm")) body.put("committeeMembers","李华（组长）、王芳、陈晨");
        var codes=new ArrayList<>(stage.equals("proposal") ? List.of("TOPIC_VALUE","LITERATURE","RESEARCH_DESIGN","FEASIBILITY") : List.of("PROGRESS","OUTCOMES","PROBLEMS","NEXT_PLAN"));
        codes.addAll(List.of("INTEGRITY","ETHICS_SAFETY"));if(endpoint.equals("confirm")) codes.add("PROCEDURE");
        body.put("checks",codes.stream().map(code -> Map.of("code",code,"result","MEETS","comment",code+"：已结合报告逐项核验内容")).toList());
        return body;
    }
    JsonNode detail(Browser browser,String stage,String id) throws Exception {return browser.data(browser.send("GET",path(stage,id),null,null));}
    String passedProposal(Browser student) throws Exception {
        String id=ready(student,"proposal",null);
        assertEquals(200,act(new Browser().login("teacher-a"),"proposal",id,"review","APPROVE").statusCode());
        assertEquals(200,act(new Browser().login("admin"),"proposal",id,"confirm","PASSED").statusCode());return id;
    }
    @Test void openingAndMidtermAreLinkedAndKeepIndependentResults() throws Exception {
        var s=new Browser().login("student-a");String opening=passedProposal(s);
        String midterm=ready(s,"midterm",opening);
        assertTrue(opening.matches("M103[0-9]{10}"));assertTrue(midterm.matches("M104[0-9]{10}"));
        assertEquals(409,act(new Browser().login("admin"),"midterm",midterm,"confirm","PASSED").statusCode());
        act(new Browser().login("teacher-a"),"midterm",midterm,"review","APPROVE");
        assertEquals(200,act(new Browser().login("admin"),"midterm",midterm,"confirm","PASSED").statusCode());
        var result=detail(s,"midterm",midterm);
        assertEquals("PASSED",result.path("record").path("status").asText());
        assertEquals("2026-08-20",result.path("record").path("assessedOn").asText());
        assertEquals(opening,result.path("proposal").path("submissionId").asText());
        assertEquals(3,result.path("reviews").size());
        assertEquals(1,s.data(s.send("GET",base("proposal"),null,null)).size());
        assertEquals(1,s.data(s.send("GET",base("midterm"),null,null)).size());
        assertEquals(409,s.mutate("PUT",path("midterm",midterm),input("midterm",opening)).statusCode());
    }
    @Test void failedResultsAreFinalAndAllowANewApplication() throws Exception {
        var s=new Browser().login("student-a");String opening=passedProposal(s);
        for(String stage:List.of("proposal","midterm")) {
            String id=ready(s,stage,stage.equals("midterm") ? opening : null);
            act(new Browser().login("teacher-a"),stage,id,"review","APPROVE");
            assertEquals(200,act(new Browser().login("admin"),stage,id,"confirm","FAILED").statusCode());
            assertEquals("FAILED",detail(s,stage,id).path("record").path("status").asText());
            assertEquals(409,s.mutate("POST",path(stage,id)+"/submit",null).statusCode());
            assertEquals(409,s.mutate("DELETE",path(stage,id),null).statusCode());
            assertNotEquals(id,s.create(stage,stage.equals("midterm") ? opening : null));
        }
    }
    @Test void bothStagesReturnAndResubmitThroughTeacherWithFullHistory() throws Exception {
        var s=new Browser().login("student-a");var t=new Browser().login("teacher-a");var a=new Browser().login("admin");String opening=passedProposal(s);
        for(String stage:List.of("proposal","midterm")) {
            String linked=stage.equals("midterm") ? opening : null,id=ready(s,stage,linked);
            assertEquals(200,act(t,stage,id,"review","RETURN").statusCode());
            assertEquals(200,s.mutate("PUT",path(stage,id),input(stage,linked).replace("关键问题","补充后的关键问题")).statusCode());
            assertEquals(409,s.mutate("DELETE",path(stage,id),null).statusCode());
            s.mutate("POST",path(stage,id)+"/submit",null);act(t,stage,id,"review","APPROVE");
            assertEquals(200,act(a,stage,id,"confirm","RETURN").statusCode());
            s.mutate("POST",path(stage,id)+"/submit",null);
            assertEquals(409,act(a,stage,id,"confirm","PASSED").statusCode());
            act(t,stage,id,"review","APPROVE");act(a,stage,id,"confirm","PASSED");
            assertEquals(8,detail(s,stage,id).path("reviews").size());
        }
    }
    @Test void stageCannotBeChangedByUsingAnotherRoute() throws Exception {
        var s=new Browser().login("student-a");String id=s.create("proposal",null),mid=material(s,"proposal",id,"REPORT");
        assertEquals(404,s.send("GET",path("midterm",id),null,null).statusCode());
        assertEquals(404,s.mutate("PUT",path("midterm",id),input("proposal",null)).statusCode());
        assertEquals(404,s.mutate("DELETE",path("midterm",id),null).statusCode());
        assertEquals(404,s.mutate("POST",path("midterm",id)+"/submit",null).statusCode());
        assertEquals(404,upload(s,"midterm",id,"REPORT","a.pdf","%PDF-1.4").statusCode());
        assertEquals(404,s.send("GET",path("midterm",id)+"/materials/"+mid,null,null).statusCode());
        assertEquals(404,s.send("GET",base("unknown"),null,null).statusCode());
    }
    @Test void studentSupervisorAndAdminScopesCoverBothStagesAndFiles() throws Exception {
        var s=new Browser().login("student-a");var t=new Browser().login("teacher-a");var a=new Browser().login("admin");String opening=passedProposal(s);
        for(String stage:List.of("proposal","midterm")) {
            String id=s.create(stage,stage.equals("midterm") ? opening : null),mid=material(s,stage,id,"REPORT");
            assertEquals(403,t.send("GET",path(stage,id),null,null).statusCode());
            assertEquals(403,a.send("GET",path(stage,id)+"/materials/"+mid,null,null).statusCode());
            if(stage.equals("proposal")) material(s,stage,id,"LITERATURE");
            s.mutate("POST",path(stage,id)+"/submit",null);
            for(String name:List.of("student-b","teacher-b")) {
                var other=new Browser().login(name);
                assertEquals(0,other.data(other.send("GET",base(stage),null,null)).size());
                assertEquals(403,other.send("GET",path(stage,id),null,null).statusCode());
                assertEquals(403,other.send("GET",path(stage,id)+"/materials/"+mid,null,null).statusCode());
                assertEquals(403,other.send("GET",base(stage)+"?studentId=M202441093",null,null).statusCode());
            }
            assertEquals(200,t.send("GET",path(stage,id)+"/materials/"+mid,null,null).statusCode());
        }
        auth.update("UPDATE scaffold_auth_account SET unit_id='NEW' WHERE username='student-a'");
        assertEquals(0,a.data(a.send("GET",base("proposal"),null,null)).size());
        assertEquals(403,a.send("GET",path("proposal",opening),null,null).statusCode());
    }
    @Test void midtermRejectsMissingUnpassedForeignAndTooEarlyOpeningReferences() throws Exception {
        var s=new Browser().login("student-a");String draft=s.create("proposal",null);
        assertEquals(400,s.mutate("POST",base("midterm"),input("midterm",null)).statusCode());
        assertEquals(400,s.mutate("POST",base("midterm"),input("midterm","missing")).statusCode());
        assertEquals(409,s.mutate("POST",base("midterm"),input("midterm",draft)).statusCode());
        String foreign=new Browser().login("student-b").create("proposal",null);
        assertEquals(403,s.mutate("POST",base("midterm"),input("midterm",foreign)).statusCode());
        String opening=passedProposal(s);
        assertEquals(400,s.mutate("POST",base("midterm"),input("midterm",opening).replace("2026-08-10","2026-01-19")).statusCode());
        assertEquals(400,s.mutate("POST",base("proposal"),input("proposal",opening)).statusCode());
        assertEquals(400,s.mutate("POST",base("midterm"),input("midterm",opening).replace("2026-08-10","2999-01-01")).statusCode());
    }
    @Test void requiredFieldsAndActualAssessmentDateAreValidated() throws Exception {
        var s=new Browser().login("student-a");var a=new Browser().login("admin");
        for(String json:List.of("{}",input("proposal",null).replace("企业采购流程数字化研究"," "),input("proposal",null).replace("2026-01-10","2999-01-01")))
            assertEquals(400,s.mutate("POST",base("proposal"),json).statusCode());
        String id=ready(s,"proposal",null);act(new Browser().login("teacher-a"),"proposal",id,"review","APPROVE");
        for(String date:List.of("", "2026-01-01", "2999-01-01")) {
            var body=decision("proposal","confirm","PASSED");
            if(date.isEmpty()) body.remove("assessedOn");else body.put("assessedOn",date);
            assertEquals(400,a.mutate("POST",path("proposal",id)+"/confirm",mapper.writeValueAsString(body)).statusCode());
        }
        assertEquals("WAIT_ADMIN",detail(s,"proposal",id).path("record").path("status").asText());
    }
    @Test void materialsAreClassifiedValidatedAndLockedAfterSubmission() throws Exception {
        var s=new Browser().login("student-a");String id=s.create("proposal",null);
        assertEquals(409,s.mutate("POST",path("proposal",id)+"/submit",null).statusCode());
        String report=material(s,"proposal",id,"REPORT");
        assertEquals(409,s.mutate("POST",path("proposal",id)+"/submit",null).statusCode());
        assertEquals(400,upload(s,"proposal",id,"OTHER","a.pdf","%PDF-1.4").statusCode());
        assertEquals(400,upload(s,"proposal",id,"LITERATURE","a.pdf","not a PDF").statusCode());
        material(s,"proposal",id,"LITERATURE");for(int i=0;i<3;i++) material(s,"proposal",id,"SUPPORTING");
        assertEquals(409,upload(s,"proposal",id,"SUPPORTING","sixth.pdf","%PDF-1.4").statusCode());
        s.mutate("POST",path("proposal",id)+"/submit",null);
        assertEquals(409,s.mutate("DELETE",path("proposal",id)+"/materials/"+report,null).statusCode());
        assertEquals(409,upload(s,"proposal",id,"REPORT","extra.pdf","%PDF-1.4").statusCode());
        String opening=passedProposal(s),mid=s.create("midterm",opening);
        assertEquals(400,upload(s,"midterm",mid,"LITERATURE","a.pdf","%PDF-1.4").statusCode());
        material(s,"midterm",mid,"SUPPORTING");
        assertEquals(409,s.mutate("POST",path("midterm",mid)+"/submit",null).statusCode());
    }
    @Test void concurrentTeacherAndAdminActionsOnlyTransitionOnce() throws Exception {
        var s=new Browser().login("student-a");String id=ready(s,"proposal",null);
        for(String endpoint:List.of("review","confirm")) {
            var first=new Browser().login(endpoint.equals("review") ? "teacher-a" : "admin");
            var second=new Browser().login(endpoint.equals("review") ? "teacher-a" : "admin");
            try(var pool=Executors.newFixedThreadPool(2)) {
                var one=pool.submit(() -> act(first,"proposal",id,endpoint,endpoint.equals("review") ? "APPROVE" : "PASSED").statusCode());
                var two=pool.submit(() -> act(second,"proposal",id,endpoint,endpoint.equals("review") ? "APPROVE" : "FAILED").statusCode());
                assertEquals(List.of(200,409),List.of(one.get(),two.get()).stream().sorted().toList());
            }
        }
        assertEquals(3,detail(s,"proposal",id).path("reviews").size());
    }
    @Test void permissionsAndEffectiveCloudGuidanceAreEnforced() throws Exception {
        var s=new Browser().login("student-a");String id=ready(s,"proposal",null);
        assertEquals(403,act(s,"proposal",id,"review","APPROVE").statusCode());
        assertEquals(400,act(new Browser().login("teacher-a"),"proposal",id,"review","PASSED").statusCode());
        assertEquals(403,new Browser().login("teacher-a").mutate("POST",base("proposal"),input("proposal",null)).statusCode());
        db.update("INSERT INTO m1_supervisor_selection(student_id,teacher_id) VALUES ('M202441093','E202600003')");
        assertEquals(403,new Browser().login("teacher-a").send("GET",path("proposal",id),null,null).statusCode());
        assertEquals(200,act(new Browser().login("teacher-b"),"proposal",id,"review","APPROVE").statusCode());
        auth.update("DELETE FROM scaffold_auth_permission WHERE user_id='local-teacher-b' AND permission='ASSESSMENT_READ'");
        assertEquals(403,new Browser().login("teacher-b").send("GET",base("proposal"),null,null).statusCode());
    }
    @Test void draftDeletionKeepsOtherSubmissionsAndAccountDatabaseClean() throws Exception {
        var s=new Browser().login("student-a");String submitted=ready(s,"proposal",null),draft=s.create("proposal",null);
        material(s,"proposal",draft,"REPORT");
        assertEquals(200,s.mutate("DELETE",path("proposal",draft),null).statusCode());
        assertEquals(404,s.send("GET",path("proposal",draft),null,null).statusCode());
        assertEquals(2,detail(s,"proposal",submitted).path("materials").size());
        assertEquals(0,auth.queryForObject("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME='M1_ASSESSMENT_SUBMISSION'",Integer.class));
    }
    @Test void failedHistoryWriteRollsBackTransitionAndReportsServiceFailure() throws Exception {
        var s=new Browser().login("student-a");String id=ready(s,"proposal",null);
        db.execute("DROP TABLE m1_assessment_review");
        var result=act(new Browser().login("teacher-a"),"proposal",id,"review","APPROVE");
        assertEquals(503,result.statusCode());assertEquals("ASSESSMENT_STORE_UNAVAILABLE",mapper.readTree(result.body()).path("code").asText());
        assertEquals("WAIT_TEACHER",db.queryForObject("SELECT status FROM m1_assessment_submission WHERE submission_id=?",String.class,id));
    }
    @Test void criteriaDifferByStageAndRoleAndAreNotOpenToStudents() throws Exception {
        var t=new Browser().login("teacher-a");var a=new Browser().login("admin");var s=new Browser().login("student-a");
        for(String stage:List.of("proposal","midterm")) {
            var criteria=t.data(t.send("GET",base(stage)+"/review-criteria",null,null));
            assertEquals(6,criteria.size());assertEquals(stage.equals("proposal") ? "TOPIC_VALUE" : "PROGRESS",criteria.get(0).path("code").asText());
            assertEquals(7,a.data(a.send("GET",base(stage)+"/review-criteria",null,null)).size());
            assertEquals(403,s.send("GET",base(stage)+"/review-criteria",null,null).statusCode());
        }
    }
    @Test void incompleteDuplicateWrongStageAndUnsupportedReviewsCannotChangeState() throws Exception {
        var s=new Browser().login("student-a");var t=new Browser().login("teacher-a");String id=ready(s,"proposal",null);
        var valid=mapper.valueToTree(decision("proposal","review","APPROVE"));
        var cases=new ArrayList<JsonNode>();
        var missing=valid.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)missing).remove("checks");cases.add(missing);
        var shortList=valid.deepCopy();((com.fasterxml.jackson.databind.node.ArrayNode)shortList.path("checks")).remove(0);cases.add(shortList);
        var duplicate=valid.deepCopy();((com.fasterxml.jackson.databind.node.ArrayNode)duplicate.path("checks")).add(duplicate.path("checks").get(0));cases.add(duplicate);
        cases.add(mapper.valueToTree(decision("midterm","review","APPROVE")));
        cases.add(mapper.valueToTree(decision("proposal","confirm","PASSED")));
        for(String field:List.of("comment","result")) {
            var blank=valid.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)blank.path("checks").get(0)).put(field," ");cases.add(blank);
        }
        for(String result:List.of("NOT_APPLICABLE","OTHER","NEEDS_WORK")) {
            var bad=valid.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)bad.path("checks").get(0)).put("result",result);cases.add(bad);
        }
        var nullItem=valid.deepCopy();((com.fasterxml.jackson.databind.node.ArrayNode)nullItem.path("checks")).addNull();cases.add(nullItem);
        for(var body:cases) assertEquals(400,t.mutate("POST",path("proposal",id)+"/review",body.toString()).statusCode(),body.toString());
        assertEquals("WAIT_TEACHER",detail(s,"proposal",id).path("record").path("status").asText());
        assertEquals(1,detail(s,"proposal",id).path("reviews").size());
    }
    @Test void detailedReviewsPersistForBothStagesWithLegacyAndReturnHistory() throws Exception {
        var s=new Browser().login("student-a");var t=new Browser().login("teacher-a");var a=new Browser().login("admin");String opening=passedProposal(s);
        for(String stage:List.of("proposal","midterm")) {
            String id=ready(s,stage,stage.equals("midterm") ? opening : null);
            var returned=mapper.valueToTree(decision(stage,"review","RETURN"));
            ((com.fasterxml.jackson.databind.node.ObjectNode)returned.path("checks").get(0)).put("result","NEEDS_WORK").put("comment","请补充调研依据和实际进度");
            assertEquals(200,t.mutate("POST",path(stage,id)+"/review",returned.toString()).statusCode());
            var history=detail(s,stage,id).path("reviews");assertTrue(history.get(0).path("details").isNull());
            assertEquals("请补充调研依据和实际进度",history.get(1).path("details").path("checks").get(0).path("comment").asText());
            s.mutate("POST",path(stage,id)+"/submit",null);
            var approved=mapper.valueToTree(decision(stage,"review","APPROVE"));
            ((com.fasterxml.jackson.databind.node.ObjectNode)approved.path("checks").get(5)).put("result","NOT_APPLICABLE").put("comment","不涉及伦理、保密或实验安全事项");
            assertEquals(200,t.mutate("POST",path(stage,id)+"/review",approved.toString()).statusCode());
            var finalBody=mapper.valueToTree(decision(stage,"confirm","PASSED"));
            var noMembers=finalBody.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)noMembers).put("committeeMembers"," ");
            assertEquals(400,a.mutate("POST",path(stage,id)+"/confirm",noMembers.toString()).statusCode());
            var needsWork=finalBody.deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)needsWork.path("checks").get(0)).put("result","NEEDS_WORK");
            assertEquals(400,a.mutate("POST",path(stage,id)+"/confirm",needsWork.toString()).statusCode());
            assertEquals(200,a.mutate("POST",path(stage,id)+"/confirm",finalBody.toString()).statusCode());
            var details=detail(new Browser().login("student-a"),stage,id).path("reviews").get(4).path("details");
            assertEquals(7,details.path("checks").size());assertEquals("李华（组长）、王芳、陈晨",details.path("committeeMembers").asText());
            assertEquals(stage.equals("proposal") ? "选题价值与研究目标" : "开题计划执行与研究进展",details.path("checks").get(0).path("label").asText());
            // 旧记录的NULL明细仍可读取，不回填虚构评价。
            db.update("UPDATE m1_assessment_review SET details_json=NULL WHERE submission_id=?",id);
            assertTrue(detail(s,stage,id).path("reviews").get(4).path("details").isNull());
        }
    }
}
