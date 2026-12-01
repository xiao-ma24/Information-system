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

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "DB_URL=jdbc:h2:mem:progress-auth;MODE=MySQL;DB_CLOSE_DELAY=-1", "DB_USERNAME=sa", "DB_PASSWORD=",
    "CLOUD_DB_URL=jdbc:h2:mem:progress-business;MODE=MySQL;DB_CLOSE_DELAY=-1", "CLOUD_DB_USER=sa", "CLOUD_DB_PASSWORD="})
@ActiveProfiles({"auth-mysql","cloud-mysql"})
class TrainingProgressIntegrationTest {
    static final String BASE="/api/m1/progress", STUDENT="M202441093", SP=BASE+"/students/"+STUDENT;
    @LocalServerPort int port;
    @Autowired @Qualifier("accountDataSource") DataSource accounts;
    @Autowired @Qualifier("businessDataSource") DataSource business;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder passwords;
    JdbcTemplate auth,db;
    @BeforeEach void prepare() throws Exception {
        auth=new JdbcTemplate(accounts);db=new JdbcTemplate(business);
        auth.execute("DROP ALL OBJECTS");db.execute("DROP ALL OBJECTS"); // 仅本测试专用H2。
        new ResourceDatabasePopulator(new FileSystemResource("database/auth/001-account-schema.sql")).execute(accounts);
        var files=List.of("005-supervisor-selection.sql","006-professional-practice.sql","007-research-assessment.sql",
                "009-training-plans.sql","011-training-progress.sql","014-progress-degree-handoff.sql");
        for(String file:files)new ResourceDatabasePopulator(new FileSystemResource("database/m1/"+file)).execute(business);
        new ResourceDatabasePopulator(new org.springframework.core.io.ClassPathResource("m1/training-plan-fixture.sql")).execute(business);
        // 复用实际DDL；已有学术活动的MySQL专用迁移不在H2内执行。
        String academic=java.nio.file.Files.readString(java.nio.file.Path.of("database/m1/002-academic-submission.sql"));
        for(String sql:academic.substring(0,academic.indexOf("INSERT INTO m1_academic_submission")).split(";"))if(!sql.isBlank())db.execute(sql);
        new LocalAccountSeeder(accounts,passwords,"admin123").run(new DefaultApplicationArguments());
        db.update("INSERT INTO m1_personal_training_plan (plan_id,student_id,unit_id,batch_id,teacher_id,scheme_id,version_no,status,content_json) VALUES ('TESTPLAN',?,'SEM','2024','E202600001','m1-demo-sem-2024-academic-v1',1,'CONFIRMED',?)",STUDENT,
                json(Map.of("revision",0,"title","测试计划","courses",List.of(Map.of("courseCode","DEMO-P01","semester",1)),"milestones",List.of(Map.of("code","PROPOSAL","semester",2,"arrangement","测试安排"),Map.of("code","MIDTERM","semester",3,"arrangement","测试安排"),Map.of("code","ACADEMIC","semester",3,"arrangement","测试安排")),"note","测试")));
    }
    String json(Object o){try{return mapper.writeValueAsString(o);}catch(Exception e){throw new RuntimeException(e);}}
    class Browser {
        final HttpClient client=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
        HttpResponse<String> send(String method,String path,Object body,String token)throws Exception{
            var r=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path));
            if(token!=null)r.header("X-CSRF-TOKEN",token);if(body!=null)r.header("Content-Type","application/json");
            return client.send(r.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json(body))).build(),HttpResponse.BodyHandlers.ofString());
        }
        JsonNode data(HttpResponse<String> r)throws Exception{return mapper.readTree(r.body()).path("data");}
        String csrf()throws Exception{return data(send("GET","/api/auth/csrf",null,null)).path("token").asText();}
        Browser login(String name)throws Exception{assertEquals(200,post("/api/auth/login",Map.of("username",name,"password","admin123")).statusCode());return this;}
        HttpResponse<String> post(String path,Object body)throws Exception{return send("POST",path,body,csrf());}
        JsonNode get(String path)throws Exception{var r=send("GET",path,null,null);assertEquals(200,r.statusCode(),r.body());return data(r);}
        JsonNode ok(String path,Object body)throws Exception{var r=post(path,body);assertEquals(200,r.statusCode(),r.body());return data(r);}
    }
    Map<String,Object> evidence(String coverage,List<?> courses){return Map.of("source","隔离测试虚构有效成绩清单","asOf","2026-11-01","coverage",coverage,"demonstration",true,"courses",courses);}
    Map<String,Object> row(String code,String result){return Map.of("code",code,"result",result);}
    void course(Browser a)throws Exception{a.ok(SP+"/course-evidence",evidence("COMPLETE",List.of(row("DEMO-P01","PASSED"),row("DEMO-L01","PASSED"),row("DEMO-B01","PASSED"),row("DEMO-B02","PASSED"),row("DEMO-E01","PASSED"))));}
    String create(Browser a,int version)throws Exception{return a.ok(SP+"/checks",Map.of("expectedVersion",version,"reason","汇集测试资料")).path("record").path("checkId").asText();}
    JsonNode publish(Browser a,String id)throws Exception{
        var c=a.get(BASE+"/checks/"+id).path("record");var items=new ArrayList<Object>();c.path("snapshot").path("items").forEach(i->items.add(Map.of("code",i.path("code").asText(),"opinion","已核对本项来源")));
        return a.ok(BASE+"/checks/"+id+"/publish",Map.of("revision",c.path("revision").asInt(),"opinion","逐项核对完成","items",items));
    }
    JsonNode item(JsonNode snapshot,String code){for(var i:snapshot.path("items"))if(i.path("code").asText().equals(code))return i;throw new AssertionError(code);}
    void stage(String stage,String status){db.update("INSERT INTO m1_assessment_submission (submission_id,stage,student_id,unit_id,batch_id,title,content_json,status) VALUES (?,?,?,'SEM','2024','测试考核','{}',?)","TEST-"+stage,stage,STUDENT,status);}
    void activity(String id,boolean recognized,String category,String language){db.update("INSERT INTO m1_academic_submission (submission_id,student_id,unit_id,batch_id,category,title,content_json,status,recognized_activity) VALUES (?,?,'SEM','2024',?,'测试活动',?,'CONFIRMED',?)",id,STUDENT,category,json(Map.of("category",category,"title","活动","occurredOn","2026-01-01","summary","测试","languageCode",language)),recognized);}
    void ready(Browser a)throws Exception{
        course(a);a.ok(SP+"/rules",Map.of("schemeId","m1-demo-sem-2024-academic-v1","source","测试方案仅供测试","minimumActivities",2,"minimumForeignActivities",1,"demonstration",true));
        stage("PROPOSAL","PASSED");stage("MIDTERM","PASSED");activity("A1",true,"ACTIVITY","ZH");activity("A2",true,"ACTIVITY","EN");
    }
    @Test void emptyBusinessDataDoesNotInventCoursesCreditsOrActivityRequirements()throws Exception{
        db.update("DELETE FROM m1_personal_training_plan");
        db.update("DELETE FROM m1_training_scheme");
        db.update("DELETE FROM m1_plan_student_context");
        var a=new Browser().login("admin");var result=a.get(SP);var aggregate=result.path("aggregate");
        assertTrue(aggregate.path("earnedCredits").isNull());
        assertTrue(aggregate.path("earnedDegreeCredits").isNull());
        assertEquals("",aggregate.path("planId").asText());
        assertEquals(1,aggregate.path("items").size());
        assertEquals("UNKNOWN",aggregate.path("items").get(0).path("status").asText());
        assertEquals(0,result.path("rules").size());assertEquals(0,result.path("checks").size());
        assertTrue(result.path("evidence").isNull());
    }
    @Test void missingAndPartialSourcesKeepCreditsUnknown()throws Exception{
        var a=new Browser().login("admin");var aggregate=a.get(SP).path("aggregate");assertTrue(aggregate.path("earnedCredits").isNull());
        a.ok(SP+"/course-evidence",evidence("PARTIAL",List.of(row("DEMO-P01","PASSED"))));aggregate=a.get(SP).path("aggregate");
        assertTrue(aggregate.path("earnedCredits").isNull());assertEquals("SATISFIED",item(aggregate,"COURSE:DEMO-P01").path("status").asText());
        String id=create(a,0);publish(a,id);assertEquals("UNKNOWN",a.get(BASE+"/checks/"+id+"/summary").path("status").asText());
    }
    @Test void fullSourceAndHumanReviewProduceScopedSummary()throws Exception{
        var a=new Browser().login("admin");ready(a);String id=create(a,0);assertTrue(id.matches("M107[0-9]{10}"));
        var c=publish(a,id);assertEquals("COMPLETE",c.path("record").path("status").asText());
        var s=new Browser().login("student-a").get(BASE+"/checks/"+id+"/summary");assertEquals(12,s.path("earnedCredits").asDouble());assertEquals(10,s.path("earnedDegreeCredits").asDouble());assertTrue(s.path("demonstration").asBoolean());assertEquals(0,s.path("issues").size());
        assertEquals(409,a.post(BASE+"/checks/"+id+"/publish",Map.of("revision",1,"opinion","重复","items",List.of(Map.of("code","PLAN","opinion","检查")))).statusCode());
    }
    @Test void degreeHandoffPersistsOnceAndM2OnlyAdminCanReadWithoutM1Permission()throws Exception{
        var a=new Browser().login("admin");ready(a);String id=create(a,0);publish(a,id);
        String path=BASE+"/checks/"+id+"/send-degree";
        var first=a.ok(path,Map.of("revision",1));var again=a.ok(path,Map.of("revision",1));
        assertEquals(first,again);assertEquals(id,first.path("checkId").asText());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM m1_progress_degree_handoff",Integer.class));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM m1_progress_event WHERE action_code='SEND_DEGREE'",Integer.class));
        auth.update("DELETE FROM scaffold_auth_permission WHERE user_id='local-admin'");
        auth.update("DELETE FROM scaffold_auth_scope WHERE user_id='local-admin' AND module='M1'");
        var inbox=new Browser().login("admin").get("/api/m2/training-summaries");
        assertEquals(1,inbox.size());assertFalse(inbox.get(0).path("stale").asBoolean());
        assertEquals("COMPLETE",inbox.get(0).path("receipt").path("summary").path("status").asText());
        assertEquals(12,inbox.get(0).path("receipt").path("summary").path("snapshot").path("earnedCredits").asInt());
        assertTrue(inbox.get(0).path("receipt").path("summary").path("scope").asText().contains("另行审核"));
    }
    @Test void draftStaleAndOldVersionsCannotBeSentButIncompleteResultsCan()throws Exception{
        var a=new Browser().login("admin");String id=create(a,0);String path=BASE+"/checks/"+id+"/send-degree";
        assertEquals(409,a.post(path,Map.of("revision",0)).statusCode());publish(a,id);
        assertEquals(409,a.post(path,Map.of("revision",0)).statusCode());
        a.ok(path,Map.of("revision",1));assertEquals("UNKNOWN",a.get("/api/m2/training-summaries").get(0).path("receipt").path("summary").path("status").asText());
        course(a);assertEquals(409,a.post(path,Map.of("revision",1)).statusCode());
        assertTrue(a.get("/api/m2/training-summaries").get(0).path("stale").asBoolean());
        String next=create(a,1);publish(a,next);a.ok(BASE+"/checks/"+next+"/send-degree",Map.of("revision",1));
        assertEquals(2,a.get("/api/m2/training-summaries").size());assertEquals(409,a.post(path,Map.of("revision",1)).statusCode());
    }
    @Test void handoffRequiresSenderPermissionReceiverScopeAndCsrfAndAuditIsAtomic()throws Exception{
        var a=new Browser().login("admin");String id=create(a,0);publish(a,id);String path=BASE+"/checks/"+id+"/send-degree";
        for(String name:List.of("student-a","teacher-a","student-b","teacher-b")) {
            var u=new Browser().login(name);
            assertEquals(403,u.post(path,Map.of("revision",1)).statusCode());
            assertEquals(403,u.send("GET","/api/m2/training-summaries",null,null).statusCode());
        }
        assertEquals(403,a.send("POST",path,Map.of("revision",1),null).statusCode());
        db.execute("DROP TABLE m1_progress_event");
        assertEquals(503,a.post(path,Map.of("revision",1)).statusCode());
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM m1_progress_degree_handoff",Integer.class));
    }
    @Test void handoffIsHiddenFromAdminOutsideM2ScopeAndAfterStudentTransfers()throws Exception{
        var a=new Browser().login("admin");String id=create(a,0);publish(a,id);a.ok(BASE+"/checks/"+id+"/send-degree",Map.of("revision",1));
        auth.update("DELETE FROM scaffold_auth_scope WHERE user_id='local-admin' AND module='M2'");
        assertEquals(0,new Browser().login("admin").get("/api/m2/training-summaries").size());
        auth.update("INSERT INTO scaffold_auth_scope (user_id,module,unit_id,batch_id) VALUES ('local-admin','M2','SEM','2024')");
        auth.update("UPDATE scaffold_auth_account SET unit_id='OTHER' WHERE business_id=?",STUDENT);
        assertEquals(0,new Browser().login("admin").get("/api/m2/training-summaries").size());
    }
    @Test void submittedStagesAndUnrecognizedOrPublicationRecordsDoNotCount()throws Exception{
        var a=new Browser().login("admin");course(a);a.ok(SP+"/rules",Map.of("schemeId","m1-demo-sem-2024-academic-v1","source","测试要求","minimumActivities",1,"minimumForeignActivities",1,"demonstration",true));
        stage("PROPOSAL","WAIT_ADMIN");stage("MIDTERM","FAILED");activity("A1",false,"ACTIVITY","EN");activity("A2",true,"JOURNAL_PAPER","EN");
        var agg=a.get(SP).path("aggregate");assertEquals("MISSING",item(agg,"STAGE:PROPOSAL").path("status").asText());assertEquals("FAILED",item(agg,"STAGE:MIDTERM").path("status").asText());assertEquals("MISSING",item(agg,"STAGE:ACADEMIC").path("status").asText());
        String id=create(a,0);assertEquals("INCOMPLETE",publish(a,id).path("record").path("status").asText());
    }
    @Test void foreignActivityRequirementIsDistinctFromTotal()throws Exception{
        var a=new Browser().login("admin");ready(a);db.update("UPDATE m1_academic_submission SET content_json=REPLACE(content_json,'EN','ZH') WHERE submission_id='A2'");
        assertEquals("MISSING",item(a.get(SP).path("aggregate"),"STAGE:ACADEMIC").path("status").asText());
    }
    @Test void dataChangesInvalidateDraftPublicationAndExistingSummary()throws Exception{
        var a=new Browser().login("admin");ready(a);String id=create(a,0);publish(a,id);
        a.ok(SP+"/course-evidence",evidence("COMPLETE",List.of()));assertEquals("STALE",a.get(BASE+"/checks/"+id+"/summary").path("status").asText());
        String next=create(a,1);course(a);
        var c=a.get(BASE+"/checks/"+next).path("record");var items=new ArrayList<Object>();c.path("snapshot").path("items").forEach(i->items.add(Map.of("code",i.path("code").asText(),"opinion","已核对")));
        assertEquals(409,a.post(BASE+"/checks/"+next+"/publish",Map.of("revision",0,"opinion","核对","items",items)).statusCode());
    }
    @Test void latestRuleWinsAndInvalidatesOldSnapshot()throws Exception{
        var a=new Browser().login("admin");ready(a);String id=create(a,0);publish(a,id);
        a.ok(SP+"/rules",Map.of("schemeId","m1-demo-sem-2024-academic-v1","source","调整后的测试要求","minimumActivities",3,"minimumForeignActivities",1,"demonstration",true));
        assertEquals("STALE",a.get(BASE+"/checks/"+id+"/summary").path("status").asText());assertEquals("MISSING",item(a.get(SP).path("aggregate"),"STAGE:ACADEMIC").path("status").asText());
    }
    @Test void recordScopeAndRolePermissionsAreEnforced()throws Exception{
        var a=new Browser().login("admin");String id=create(a,0);
        for(String name:List.of("teacher-b","student-b")){var other=new Browser().login(name);assertEquals(403,other.send("GET",BASE+"/checks/"+id,null,null).statusCode());assertEquals(0,other.get(BASE).size());assertEquals(403,other.send("GET",SP,null,null).statusCode());}
        for(String name:List.of("teacher-a","student-a"))assertEquals(403,new Browser().login(name).post(SP+"/checks",Map.of("expectedVersion",1,"reason","越权")).statusCode());
        auth.update("DELETE FROM scaffold_auth_permission WHERE user_id='local-admin' AND permission='PROGRESS_CHECK'");assertEquals(403,new Browser().login("admin").post(SP+"/checks",Map.of("expectedVersion",1,"reason","无权限")).statusCode());
    }
    @Test void omissionsDuplicatesAndStaleRevisionsAreRejected()throws Exception{
        var a=new Browser().login("admin");String id=create(a,0);
        var incomplete=Map.of("revision",0,"opinion","未逐项核对","items",List.of(Map.of("code","PLAN","opinion","已核对")));
        assertEquals(400,a.post(BASE+"/checks/"+id+"/publish",incomplete).statusCode());
        assertEquals(409,a.post(SP+"/checks",Map.of("expectedVersion",0,"reason","重复操作")).statusCode());
        assertEquals(400,a.post(SP+"/course-evidence",evidence("COMPLETE",List.of(row("DEMO-P01","PASSED"),row("DEMO-P01","PASSED")))).statusCode());
        assertEquals(400,a.post(SP+"/course-evidence",evidence("COMPLETE",List.of(row("OTHER","PASSED")))).statusCode());
    }
    @Test void correctionGuidanceReturnResubmitAndRecheckPreserveHistory()throws Exception{
        var a=new Browser().login("admin");String id=create(a,0);publish(a,id);var s=new Browser().login("student-a");var t=new Browser().login("teacher-a");String path=BASE+"/checks/"+id;
        var body=Map.of("itemCode","COURSE_SOURCE","explanation","补交成绩来源说明");var detail=s.ok(path+"/corrections",body);String cid=detail.path("corrections").get(0).path("record").path("correctionId").asText();String cp=path+"/corrections/"+cid;
        assertEquals(409,a.post(cp+"/accept",Map.of("revision",0,"opinion","尚未提交")).statusCode());
        s.ok(cp+"/submit",Map.of("revision",0,"opinion","请核实成绩记录"));t.ok(cp+"/guide",Map.of("revision",1,"opinion","请依据教务正式成绩核实"));
        a.ok(cp+"/return",Map.of("revision",2,"opinion","请补充成绩证明编号"));s.ok(path+"/corrections",body);
        var list=s.get(path).path("corrections");String next="";for(var entry:list)if(entry.path("record").path("status").asText().equals("DRAFT"))next=entry.path("record").path("correctionId").asText();
        s.ok(path+"/corrections/"+next+"/submit",Map.of("revision",0,"opinion","补充来源编号"));a.ok(path+"/corrections/"+next+"/accept",Map.of("revision",1,"opinion","接收材料但需核实原记录"));
        assertEquals("UNKNOWN",a.get(path+"/summary").path("status").asText());String second=create(a,1);assertEquals(id,a.get(BASE+"/checks/"+second).path("record").path("previousId").asText());assertEquals(2,s.get(path).path("corrections").size());
        assertEquals(409,s.post(path+"/corrections",body).statusCode());assertEquals("STALE",a.get(path+"/summary").path("status").asText());
    }
    @Test void filesPersistAndDownloadsRespectOwnership()throws Exception{
        var a=new Browser().login("admin");String id=create(a,0);publish(a,id);var s=new Browser().login("student-a");String path=BASE+"/checks/"+id;
        String cid=s.ok(path+"/corrections",Map.of("itemCode","COURSE_SOURCE","explanation","补正证明")).path("corrections").get(0).path("record").path("correctionId").asText();
        String url=path+"/corrections/"+cid+"/materials", boundary="progress-boundary", pdf="%PDF-1.4\nproof";
        String body="--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"proof.pdf\"\r\nContent-Type: application/pdf\r\n\r\n"+pdf+"\r\n--"+boundary+"--\r\n";
        var response=s.client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+url)).header("X-CSRF-TOKEN",s.csrf()).header("Content-Type","multipart/form-data; boundary="+boundary).POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(200,response.statusCode(),response.body());String mid=s.data(response).path("materialId").asText();assertEquals(pdf,s.send("GET",url+"/"+mid,null,null).body());
        assertEquals(403,new Browser().login("student-b").send("GET",url+"/"+mid,null,null).statusCode());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM m1_progress_material",Integer.class));
    }
    @Test void concurrentCollectionHasOneWinnerAndAuditFailureRollsBack()throws Exception{
        var a=new Browser().login("admin");String token=a.csrf();var executor=Executors.newFixedThreadPool(2);var body=Map.of("expectedVersion",0,"reason","并发汇集");
        try{var futures=executor.invokeAll(List.<Callable<Integer>>of(()->a.send("POST",SP+"/checks",body,token).statusCode(),()->a.send("POST",SP+"/checks",body,token).statusCode()));assertEquals(List.of(200,409),futures.stream().map(f->{try{return f.get();}catch(Exception e){throw new RuntimeException(e);}}).sorted().toList());}finally{executor.shutdownNow();}
        db.execute("DROP TABLE m1_progress_event");assertEquals(503,a.post(SP+"/checks",Map.of("expectedVersion",1,"reason","审计保存失败")).statusCode());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM m1_progress_check",Integer.class));
    }
    @Test void uncoveredRequirementsAndChangedStudentContextCannotComplete()throws Exception{
        var a=new Browser().login("admin");ready(a);db.update("UPDATE m1_plan_student_context SET degree_type='PROFESSIONAL' WHERE student_id=?",STUDENT);
        assertEquals("UNKNOWN",item(a.get(SP).path("aggregate"),"PLAN").path("status").asText());
        db.update("UPDATE m1_training_scheme SET content_json=REPLACE(content_json,'ACADEMIC','PROFESSIONAL')");
        assertEquals("UNKNOWN",item(a.get(SP).path("aggregate"),"REQUIREMENT_COVERAGE").path("status").asText());
    }
    @Test void unavailableSourceCannotCarryGradesAndRequiresCsrf()throws Exception{
        var a=new Browser().login("admin");assertEquals(400,a.post(SP+"/course-evidence",evidence("UNAVAILABLE",List.of(row("DEMO-P01","PASSED")))).statusCode());
        assertEquals(403,a.send("POST",SP+"/checks",Map.of("expectedVersion",0,"reason","无令牌"),null).statusCode());
        db.update("DELETE FROM m1_personal_training_plan");String id=create(a,0);assertEquals("UNKNOWN",publish(a,id).path("record").path("status").asText());
    }
    @Test void professionalPracticeUsesOnlyRegisteredPass()throws Exception{
        var a=new Browser().login("admin");ready(a);
        var definition=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.readTree(db.queryForObject("SELECT content_json FROM m1_training_scheme",String.class));
        definition.put("degreeType","PROFESSIONAL");((com.fasterxml.jackson.databind.node.ArrayNode)definition.path("milestones")).add(mapper.valueToTree(Map.of("code","PRACTICE","name","专业实践","required",true)));
        db.update("UPDATE m1_training_scheme SET content_json=?",json(definition));db.update("UPDATE m1_plan_student_context SET degree_type='PROFESSIONAL' WHERE student_id=?",STUDENT);
        db.update("INSERT INTO m1_practice_submission (submission_id,student_id,unit_id,batch_id,title,content_json,status) VALUES ('PRACTICE-TEST',?,'SEM','2024','测试实践','{}','WAIT_ADMIN')",STUDENT);
        assertEquals("MISSING",item(a.get(SP).path("aggregate"),"STAGE:PRACTICE").path("status").asText());
        db.update("UPDATE m1_practice_submission SET status='PASSED'");String id=create(a,0);assertEquals("COMPLETE",publish(a,id).path("record").path("status").asText());
    }
    @Test void withdrawnCorrectionKeepsEvidenceAndAllowsNewSubmission()throws Exception{
        var a=new Browser().login("admin");String id=create(a,0);publish(a,id);var s=new Browser().login("student-a");String path=BASE+"/checks/"+id;
        var input=Map.of("itemCode","COURSE_SOURCE","explanation","误填的来源说明");String cid=s.ok(path+"/corrections",input).path("corrections").get(0).path("record").path("correctionId").asText();
        s.ok(path+"/corrections/"+cid+"/withdraw",Map.of("revision",0,"opinion","撤回后补充准确来源"));
        var c=s.ok(path+"/corrections",input);assertEquals(2,c.path("corrections").size());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM m1_progress_correction WHERE status='WITHDRAWN'",Integer.class));
    }
}
