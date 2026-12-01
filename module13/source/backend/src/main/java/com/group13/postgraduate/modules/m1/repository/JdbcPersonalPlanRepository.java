package com.group13.postgraduate.modules.m1.repository;

import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import javax.sql.DataSource;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.CurrentUser;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcPersonalPlanRepository implements PersonalPlanRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final TransactionTemplate tx;
    private final RowMapper<PersonalTrainingPlan> row;
    public JdbcPersonalPlanRepository(@Qualifier("businessJdbcTemplate") JdbcTemplate jdbc,
            @Qualifier("businessDataSource") DataSource source, ObjectMapper mapper) {
        this.jdbc=jdbc; this.mapper=mapper; tx=new TransactionTemplate(new DataSourceTransactionManager(source));
        row=(r,n)->new PersonalTrainingPlan(r.getString("plan_id"),r.getString("student_id"),r.getString("unit_id"),
                r.getString("batch_id"),r.getString("teacher_id"),r.getString("scheme_id"),r.getInt("version_no"),
                r.getInt("revision"),r.getString("status"),decode(r.getString("content_json"),PersonalPlanRequest.class),
                r.getTimestamp("updated_at").toLocalDateTime());
    }
    private String encode(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch(JsonProcessingException e) { throw new IllegalArgumentException("无法保存计划内容",e); }
    }
    private <T> T decode(String json,Class<T> type) {
        try { return mapper.readValue(json,type); }
        catch(JsonProcessingException e) { throw new IllegalStateException("计划内容格式损坏",e); }
    }
    public List<RegisteredTrainingScheme> schemes() {
        return jdbc.query("SELECT scheme_id,content_json FROM m1_training_scheme ORDER BY created_at DESC,scheme_id",
                (r,n)->new RegisteredTrainingScheme(r.getString(1),decode(r.getString(2),SchemeDefinition.class)));
    }
    public RegisteredTrainingScheme scheme(String id) {
        return schemes().stream().filter(s->s.schemeId().equals(id)).findFirst().orElseThrow(ApiException::notFound);
    }
    public RegisteredTrainingScheme register(SchemeDefinition d,String actor) {
        String id=UUID.randomUUID().toString().replace("-","");
        jdbc.update("INSERT INTO m1_training_scheme (scheme_id,unit_id,batch_id,major,degree_level,degree_type,version_label,content_json,created_by) VALUES (?,?,?,?,?,?,?,?,?)",
                id,d.unitId(),d.batchId(),d.major(),d.degreeLevel(),d.degreeType(),d.versionLabel(),encode(d),actor);
        return new RegisteredTrainingScheme(id,d);
    }
    public PersonalPlanRequest.Context context(String student) {
        return jdbc.query("SELECT degree_level,degree_type FROM m1_plan_student_context WHERE student_id=? AND degree_level IS NOT NULL",
                (r,n)->new PersonalPlanRequest.Context(r.getString(1),r.getString(2)),student).stream().findFirst().orElse(null);
    }
    public void context(String student,PersonalPlanRequest.Context c,String actor) {
        jdbc.update("UPDATE m1_plan_student_context SET degree_level=?,degree_type=?,verified_by=?,verified_at=CURRENT_TIMESTAMP WHERE student_id=?",
                c.degreeLevel(),c.degreeType(),actor,student);
    }
    // 同一学生的建版、编辑、提交及审核共用一把行锁，防止双待办、双生效及丢失更新。
    public <T> T withStudentLock(String student,Supplier<T> work) {
        return tx.execute(status->{
            jdbc.update("INSERT IGNORE INTO m1_plan_student_context (student_id) VALUES (?)",student);
            jdbc.queryForObject("SELECT student_id FROM m1_plan_student_context WHERE student_id=? FOR UPDATE",String.class,student);
            return work.get();
        });
    }
    public List<PersonalTrainingPlan> plans(String student) {
        return jdbc.query("SELECT * FROM m1_personal_training_plan WHERE student_id=? ORDER BY version_no DESC",row,student);
    }
    public PersonalTrainingPlan find(String id) {
        return jdbc.query("SELECT * FROM m1_personal_training_plan WHERE plan_id=?",row,id).stream().findFirst().orElseThrow(ApiException::notFound);
    }
    public PersonalTrainingPlan create(StudentReference s,String teacher,String scheme,int version) {
        int year=LocalDate.now(ZoneId.of("Asia/Shanghai")).getYear();
        jdbc.update("INSERT INTO m1_business_sequence (business_code,business_year,current_value) VALUES ('M102',?,0) ON DUPLICATE KEY UPDATE current_value=current_value",year);
        int next=jdbc.queryForObject("SELECT current_value FROM m1_business_sequence WHERE business_code='M102' AND business_year=? FOR UPDATE",Integer.class,year)+1;
        if(next>999999) throw new IllegalStateException("本年度计划编号已用完");
        jdbc.update("UPDATE m1_business_sequence SET current_value=? WHERE business_code='M102' AND business_year=?",next,year);
        String id="M102"+year+String.format(Locale.ROOT,"%06d",next);
        var content=new PersonalPlanRequest(0,"个人培养计划",List.of(),List.of(),"");
        jdbc.update("INSERT INTO m1_personal_training_plan (plan_id,student_id,unit_id,batch_id,teacher_id,scheme_id,version_no,content_json) VALUES (?,?,?,?,?,?,?,?)",
                id,s.studentId(),s.unitId(),s.batchId(),teacher,scheme,version,encode(content));
        return find(id);
    }
    public void save(String id,PersonalPlanRequest content) {
        jdbc.update("UPDATE m1_personal_training_plan SET content_json=?,revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE plan_id=?",encode(content),id);
    }
    public void transition(String id,String status) {
        jdbc.update("UPDATE m1_personal_training_plan SET status=?,revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE plan_id=?",status,id);
    }
    public void history(String id,CurrentUser actor,String action,String opinion) {
        var p=find(id);
        jdbc.update("INSERT INTO m1_plan_history (history_id,plan_id,actor_id,actor_role,action_code,opinion,content_json,revision) VALUES (?,?,?,?,?,?,?,?)",
                UUID.randomUUID().toString(),id,actor.businessId(),actor.role().name(),action,opinion,encode(p.content()),p.revision());
    }
    public List<Map<String,Object>> history(String id) {
        return jdbc.query("SELECT * FROM m1_plan_history WHERE plan_id=? ORDER BY history_order",(r,n)->Map.<String,Object>of(
                "historyId",r.getString("history_id"),"actorId",r.getString("actor_id"),"actorRole",r.getString("actor_role"),
                "action",r.getString("action_code"),"opinion",r.getString("opinion"),"revision",r.getInt("revision"),
                "content",decode(r.getString("content_json"),PersonalPlanRequest.class),"createdAt",r.getTimestamp("created_at").toLocalDateTime()),id);
    }
}
