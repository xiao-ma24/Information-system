package com.group13.postgraduate.modules.m1.repository;

import java.time.*;
import java.util.*;
import java.util.function.Function;
import javax.sql.DataSource;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.model.dto.AssessmentSubmissionRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcAssessmentSubmissionRepository implements AssessmentSubmissionRepository {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final ObjectMapper mapper;
    private final RowMapper<AssessmentSubmission> row;
    public JdbcAssessmentSubmissionRepository(@Qualifier("businessJdbcTemplate") JdbcTemplate jdbc,
            @Qualifier("businessDataSource") DataSource source, ObjectMapper mapper) {
        this.jdbc = jdbc; this.mapper = mapper;
        transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
        row = (r,n) -> new AssessmentSubmission(r.getString("submission_id"), AssessmentStage.valueOf(r.getString("stage")), r.getString("student_id"),
                r.getString("unit_id"), r.getString("batch_id"), decode(r.getString("content_json")),
                r.getString("status"), r.getObject("assessed_on", LocalDate.class),
                r.getTimestamp("created_at").toLocalDateTime(), r.getTimestamp("updated_at").toLocalDateTime());
    }
    private AssessmentSubmissionRequest decode(String json) {
        try { return mapper.readValue(json, AssessmentSubmissionRequest.class); }
        catch (JsonProcessingException e) { throw new IllegalStateException("申报内容格式损坏", e); }
    }
    private String encode(AssessmentSubmissionRequest input) {
        try { return mapper.writeValueAsString(input); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("无法保存申报内容", e); }
    }
    public List<AssessmentSubmission> list(AssessmentStage stage, List<String> ids) {
        if (ids.isEmpty()) return List.of();
        var parameters = new ArrayList<Object>(); parameters.add(stage.name()); parameters.addAll(ids);
        return jdbc.query("SELECT * FROM m1_assessment_submission WHERE stage=? AND student_id IN (" +
                String.join(",", Collections.nCopies(ids.size(), "?")) + ") ORDER BY updated_at DESC, submission_id DESC", row, parameters.toArray());
    }
    public Optional<AssessmentSubmission> find(AssessmentStage stage, String id) {
        return jdbc.query("SELECT * FROM m1_assessment_submission WHERE stage=? AND submission_id = ?", row, stage.name(), id).stream().findFirst();
    }
    public AssessmentSubmission create(AssessmentStage stage, StudentReference s, AssessmentSubmissionRequest input) {
        return transaction.execute(tx -> {
            int year = LocalDate.now(ZoneId.of("Asia/Shanghai")).getYear();
            jdbc.update("INSERT INTO m1_business_sequence (business_code,business_year,current_value) VALUES (?,?,0) ON DUPLICATE KEY UPDATE current_value = current_value", stage.code(), year);
            int next = jdbc.queryForObject("SELECT current_value FROM m1_business_sequence WHERE business_code=? AND business_year=? FOR UPDATE", Integer.class, stage.code(), year) + 1;
            if (next > 999999) throw new ApiException(HttpStatus.CONFLICT,"SEQUENCE_EXHAUSTED","本年度申报编号已用完");
            jdbc.update("UPDATE m1_business_sequence SET current_value=? WHERE business_code=? AND business_year=?", next, stage.code(), year);
            String id = stage.code() + year + String.format(Locale.ROOT,"%06d", next);
            jdbc.update("INSERT INTO m1_assessment_submission (submission_id,stage,student_id,unit_id,batch_id,title,content_json) VALUES (?,?,?,?,?,?,?)",
                    id,stage.name(),s.studentId(),s.unitId(),s.batchId(),input.topicTitle().strip(),encode(input));
            return find(stage,id).orElseThrow(ApiException::notFound);
        });
    }
    // 所有写操作先锁住同一申报行：上传、提交、退回与确认不会交叉覆盖。
    public <T> T locked(AssessmentStage stage, String id, Function<AssessmentSubmission,T> action) {
        return transaction.execute(tx -> action.apply(jdbc.query("SELECT * FROM m1_assessment_submission WHERE stage=? AND submission_id=? FOR UPDATE",row,stage.name(),id)
                .stream().findFirst().orElseThrow(ApiException::notFound)));
    }
    public void update(String id, AssessmentSubmissionRequest input) {
        jdbc.update("UPDATE m1_assessment_submission SET title=?,content_json=?,updated_at=CURRENT_TIMESTAMP WHERE submission_id=?",
                input.topicTitle().strip(),encode(input),id);
    }
    public void transition(String id, String status, LocalDate assessedOn) {
        jdbc.update("UPDATE m1_assessment_submission SET status=?,assessed_on=?,updated_at=CURRENT_TIMESTAMP WHERE submission_id=?",status,assessedOn,id);
    }
    public void delete(String id) {
        jdbc.update("DELETE FROM m1_assessment_review WHERE submission_id=?",id);
        jdbc.update("DELETE FROM m1_assessment_material WHERE submission_id=?",id);
        jdbc.update("DELETE FROM m1_assessment_submission WHERE submission_id=?",id);
    }
    public List<AssessmentMaterial> materials(String id) {
        return jdbc.query("SELECT material_id,submission_id,material_kind,file_name,media_type,file_size FROM m1_assessment_material WHERE submission_id=? ORDER BY created_at,material_id",
                (r,n) -> new AssessmentMaterial(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getInt(6)),id);
    }
    public void addMaterial(AssessmentMaterial m, byte[] bytes) {
        jdbc.update("INSERT INTO m1_assessment_material (material_id,submission_id,material_kind,file_name,media_type,file_size,file_content) VALUES (?,?,?,?,?,?,?)",
                m.materialId(),m.submissionId(),m.kind(),m.fileName(),m.mediaType(),m.fileSize(),bytes);
    }
    public void removeMaterial(String id, String material) {
        if (jdbc.update("DELETE FROM m1_assessment_material WHERE submission_id=? AND material_id=?",id,material) != 1) throw ApiException.notFound();
    }
    public byte[] file(String id, String material) {
        return jdbc.query("SELECT file_content FROM m1_assessment_material WHERE submission_id=? AND material_id=?",
                (r,n) -> r.getBytes(1),id,material).stream().findFirst().orElseThrow(ApiException::notFound);
    }
    public List<AssessmentReview> reviews(String id) {
        return jdbc.query("SELECT * FROM m1_assessment_review WHERE submission_id=? ORDER BY review_order",
                (r,n) -> new AssessmentReview(r.getString("review_id"),r.getString("actor_id"),r.getString("actor_role"),r.getString("action_code"),r.getString("opinion"),decodeDetails(r.getString("details_json")),r.getTimestamp("created_at").toLocalDateTime()),id);
    }
    private AssessmentReviewDetails decodeDetails(String json) {
        if (json==null) return null;
        try { return mapper.readValue(json,AssessmentReviewDetails.class); }
        catch (JsonProcessingException e) { throw new IllegalStateException("审查明细格式损坏",e); }
    }
    public void review(String id, String actor, String role, String action, String opinion, AssessmentReviewDetails details) {
        String json=null;
        if (details!=null) {
            try { json=mapper.writeValueAsString(details); }
            catch (JsonProcessingException e) { throw new IllegalArgumentException("无法保存审查明细",e); }
        }
        jdbc.update("INSERT INTO m1_assessment_review (review_id,submission_id,actor_id,actor_role,action_code,opinion,details_json) VALUES (?,?,?,?,?,?,?)",
                UUID.randomUUID().toString(),id,actor,role,action,opinion.strip(),json);
    }
}
