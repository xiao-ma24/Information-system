package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import java.time.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.CurrentUser;
import com.group13.postgraduate.modules.m1.model.dto.ProgressRequest;
import com.group13.postgraduate.modules.m1.model.entity.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcTrainingProgressRepository {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    public JdbcTrainingProgressRepository(@Qualifier("businessJdbcTemplate") JdbcTemplate db, ObjectMapper mapper) {
        this.db=db; this.mapper=mapper;
    }
    public String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalArgumentException("核对内容无法编码",e); }
    }
    public <T> T decode(String value,Class<T> type) {
        try { return mapper.readValue(value,type); }
        catch (Exception e) { throw new IllegalStateException("核对内容无法读取",e); }
    }
    public record Rule(String id,ProgressRequest.Rule definition) {}
    public List<Rule> rules(String scheme) {
        return db.query("SELECT rule_id,content_json FROM m1_progress_rule WHERE scheme_id=? ORDER BY rule_order DESC",
                (r,n)->new Rule(r.getString(1),decode(r.getString(2),ProgressRequest.Rule.class)),scheme);
    }
    public Rule addRule(ProgressRequest.Rule input,CurrentUser actor) {
        String id=UUID.randomUUID().toString();
        db.update("INSERT INTO m1_progress_rule (rule_id,scheme_id,content_json,created_by) VALUES (?,?,?,?)",id,input.schemeId(),json(input),actor.businessId());
        return new Rule(id,input);
    }
    public record CourseEvidence(String id,ProgressRequest.Evidence content) {}
    public CourseEvidence evidence(String student,String unit,String batch) {
        return db.query("SELECT evidence_id,content_json FROM m1_progress_course_evidence WHERE student_id=? AND unit_id=? AND batch_id=? ORDER BY evidence_order DESC LIMIT 1",
                (r,n)->new CourseEvidence(r.getString(1),decode(r.getString(2),ProgressRequest.Evidence.class)),student,unit,batch).stream().findFirst().orElse(null);
    }
    public void evidence(StudentReference s,ProgressRequest.Evidence input,CurrentUser actor) {
        db.update("INSERT INTO m1_progress_course_evidence (evidence_id,student_id,unit_id,batch_id,content_json,created_by) VALUES (?,?,?,?,?,?)",
                UUID.randomUUID().toString(),s.studentId(),s.unitId(),s.batchId(),json(input),actor.businessId());
    }
    public record Check(String checkId,String studentId,String unitId,String batchId,int version,int revision,
            String previousId,String status,String fingerprint,TrainingProgress.Snapshot snapshot,
            ProgressRequest.Review review,String createdBy,LocalDateTime createdAt) {}
    public List<Check> checks(String student) {
        return db.query("SELECT * FROM m1_progress_check WHERE student_id=? ORDER BY version_no DESC",(r,n)->new Check(
                r.getString("check_id"),r.getString("student_id"),r.getString("unit_id"),r.getString("batch_id"),r.getInt("version_no"),r.getInt("revision"),
                r.getString("previous_id"),r.getString("status"),r.getString("fingerprint"),decode(r.getString("content_json"),TrainingProgress.Snapshot.class),
                r.getString("review_json")==null?null:decode(r.getString("review_json"),ProgressRequest.Review.class),
                r.getString("created_by"),r.getTimestamp("created_at").toLocalDateTime()),student);
    }
    public Check find(String id) {
        String student=db.query("SELECT student_id FROM m1_progress_check WHERE check_id=?",(r,n)->r.getString(1),id).stream().findFirst().orElseThrow(ApiException::notFound);
        return checks(student).stream().filter(c->c.checkId().equals(id)).findFirst().orElseThrow(ApiException::notFound);
    }
    public String create(StudentReference s,TrainingProgress.Snapshot snapshot,String fingerprint,Check previous,CurrentUser actor) {
        int year=LocalDate.now(ZoneId.of("Asia/Shanghai")).getYear();
        db.update("INSERT INTO m1_business_sequence (business_code,business_year,current_value) VALUES ('M107',?,0) ON DUPLICATE KEY UPDATE current_value=current_value",year);
        int next=db.queryForObject("SELECT current_value FROM m1_business_sequence WHERE business_code='M107' AND business_year=? FOR UPDATE",Integer.class,year)+1;
        if(next>999999)throw new IllegalStateException("核对编号已用完");
        db.update("UPDATE m1_business_sequence SET current_value=? WHERE business_code='M107' AND business_year=?",next,year);
        String id="M107"+year+String.format(Locale.ROOT,"%06d",next);
        db.update("INSERT INTO m1_progress_check (check_id,student_id,unit_id,batch_id,version_no,previous_id,fingerprint,content_json,created_by) VALUES (?,?,?,?,?,?,?,?,?)",
                id,s.studentId(),s.unitId(),s.batchId(),previous==null?1:previous.version()+1,previous==null?null:previous.checkId(),fingerprint,json(snapshot),actor.businessId());
        return id;
    }
    public void review(String id,String status,ProgressRequest.Review input) {
        db.update("UPDATE m1_progress_check SET review_json=?,status=?,revision=revision+1 WHERE check_id=?",json(input),status,id);
    }
    public record Handoff(String checkId,String studentId,String unitId,String batchId,
            TrainingProgress.DegreeSummary summary,String sentBy,LocalDateTime sentAt) {}
    private final org.springframework.jdbc.core.RowMapper<Handoff> handoffRow=(r,n)->new Handoff(
            r.getString("check_id"),r.getString("student_id"),r.getString("unit_id"),r.getString("batch_id"),
            decode(r.getString("summary_json"),TrainingProgress.DegreeSummary.class),r.getString("sent_by"),r.getTimestamp("sent_at").toLocalDateTime());
    public Handoff handoff(String id) {
        return db.query("SELECT * FROM m1_progress_degree_handoff WHERE check_id=?",handoffRow,id).stream().findFirst().orElse(null);
    }
    public List<Handoff> handoffs(String unit,String batch) {
        return db.query("SELECT * FROM m1_progress_degree_handoff WHERE unit_id=? AND batch_id=? ORDER BY sent_at DESC,check_id DESC",handoffRow,unit,batch);
    }
    public Handoff send(Check c,TrainingProgress.DegreeSummary summary,CurrentUser actor) {
        db.update("INSERT INTO m1_progress_degree_handoff (check_id,student_id,unit_id,batch_id,summary_json,sent_by) VALUES (?,?,?,?,?,?)",
                c.checkId(),c.studentId(),c.unitId(),c.batchId(),json(summary),actor.businessId());
        return handoff(c.checkId());
    }
    public record Correction(String correctionId,String checkId,String itemCode,String explanation,String status,int revision,String createdBy,LocalDateTime createdAt) {}
    public List<Correction> corrections(String check) {
        return db.query("SELECT * FROM m1_progress_correction WHERE check_id=? ORDER BY created_at,correction_id",(r,n)->new Correction(r.getString("correction_id"),r.getString("check_id"),
                r.getString("item_code"),r.getString("explanation"),r.getString("status"),r.getInt("revision"),r.getString("created_by"),r.getTimestamp("created_at").toLocalDateTime()),check);
    }
    public Correction correction(String check,String id) {return corrections(check).stream().filter(c->c.correctionId().equals(id)).findFirst().orElseThrow(ApiException::notFound);}
    public String addCorrection(String check,ProgressRequest.Correction input,CurrentUser actor) {
        String id=UUID.randomUUID().toString();
        db.update("INSERT INTO m1_progress_correction (correction_id,check_id,item_code,explanation,created_by) VALUES (?,?,?,?,?)",id,check,input.itemCode(),input.explanation(),actor.businessId());
        return id;
    }
    public void transition(String id,String status) {db.update("UPDATE m1_progress_correction SET status=?,revision=revision+1 WHERE correction_id=?",status,id);}
    public void event(String check,String correction,CurrentUser actor,String action,String opinion) {
        db.update("INSERT INTO m1_progress_event (event_id,check_id,correction_id,actor_id,actor_role,action_code,opinion) VALUES (?,?,?,?,?,?,?)",
                UUID.randomUUID().toString(),check,correction,actor.businessId(),actor.role().name(),action,opinion);
    }
    public List<Map<String,Object>> events(String check) {
        return db.query("SELECT * FROM m1_progress_event WHERE check_id=? ORDER BY event_order",(r,n)->{
            var m=new LinkedHashMap<String,Object>();m.put("action",r.getString("action_code"));m.put("actor",r.getString("actor_id"));m.put("role",r.getString("actor_role"));
            m.put("opinion",r.getString("opinion"));m.put("correctionId",r.getString("correction_id"));m.put("createdAt",r.getTimestamp("created_at").toLocalDateTime());return m;
        },check);
    }
    public record Material(String materialId,String correctionId,String fileName,String mediaType,int fileSize) {}
    public List<Material> materials(String correction) {
        return db.query("SELECT material_id,correction_id,file_name,media_type,file_size FROM m1_progress_material WHERE correction_id=? ORDER BY material_id",
                (r,n)->new Material(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getInt(5)),correction);
    }
    public void material(Material m,byte[] bytes) {
        db.update("INSERT INTO m1_progress_material (material_id,correction_id,file_name,media_type,file_size,file_content) VALUES (?,?,?,?,?,?)",m.materialId(),m.correctionId(),m.fileName(),m.mediaType(),m.fileSize(),bytes);
    }
    public byte[] file(String correction,String id) {
        return db.query("SELECT file_content FROM m1_progress_material WHERE correction_id=? AND material_id=?",(r,n)->r.getBytes(1),correction,id).stream().findFirst().orElseThrow(ApiException::notFound);
    }
    /** 只读取原始环节的有效结论；不把申报、导师通过当作管理端认定。 */
    public List<Map<String,Object>> stages(String table,String student,String unit,String batch) {
        if(!Set.of("m1_assessment_submission","m1_practice_submission","m1_academic_submission").contains(table))throw new IllegalArgumentException();
        return db.query("SELECT * FROM "+table+" WHERE student_id=? AND unit_id=? AND batch_id=? ORDER BY submission_id",(r,n)->{
            var m=new LinkedHashMap<String,Object>();m.put("id",r.getString("submission_id"));m.put("status",r.getString("status"));
            m.put("content",r.getString("content_json"));m.put("updatedAt",r.getTimestamp("updated_at").toString());
            if(table.equals("m1_assessment_submission"))m.put("stage",r.getString("stage"));
            if(table.equals("m1_academic_submission"))m.put("recognized",r.getBoolean("recognized_activity"));return m;
        },student,unit,batch);
    }
}
