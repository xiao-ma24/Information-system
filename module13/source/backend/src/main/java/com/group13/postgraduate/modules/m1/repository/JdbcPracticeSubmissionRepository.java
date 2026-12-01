package com.group13.postgraduate.modules.m1.repository;

import java.time.*;
import java.util.*;
import java.util.function.Function;
import javax.sql.DataSource;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.model.dto.PracticeSubmissionRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcPracticeSubmissionRepository implements PracticeSubmissionRepository {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final ObjectMapper mapper;
    private final RowMapper<PracticeSubmission> row;
    public JdbcPracticeSubmissionRepository(@Qualifier("businessJdbcTemplate") JdbcTemplate jdbc,
            @Qualifier("businessDataSource") DataSource source, ObjectMapper mapper) {
        this.jdbc = jdbc; this.mapper = mapper;
        transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
        row = (r,n) -> new PracticeSubmission(r.getString("submission_id"), r.getString("student_id"),
                r.getString("unit_id"), r.getString("batch_id"), decode(r.getString("content_json")),
                r.getString("status"),
                r.getTimestamp("created_at").toLocalDateTime(), r.getTimestamp("updated_at").toLocalDateTime());
    }
    private PracticeSubmissionRequest decode(String json) {
        try { return mapper.readValue(json, PracticeSubmissionRequest.class); }
        catch (JsonProcessingException e) { throw new IllegalStateException("申报内容格式损坏", e); }
    }
    private String encode(PracticeSubmissionRequest input) {
        try { return mapper.writeValueAsString(input); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("无法保存申报内容", e); }
    }
    public List<PracticeSubmission> list(List<String> ids) {
        if (ids.isEmpty()) return List.of();
        return jdbc.query("SELECT * FROM m1_practice_submission WHERE student_id IN (" +
                String.join(",", Collections.nCopies(ids.size(), "?")) + ") ORDER BY updated_at DESC, submission_id DESC", row, ids.toArray());
    }
    public Optional<PracticeSubmission> find(String id) {
        return jdbc.query("SELECT * FROM m1_practice_submission WHERE submission_id = ?", row, id).stream().findFirst();
    }
    public PracticeSubmission create(StudentReference s, PracticeSubmissionRequest input) {
        return transaction.execute(tx -> {
            int year = LocalDate.now(ZoneId.of("Asia/Shanghai")).getYear();
            jdbc.update("INSERT INTO m1_business_sequence (business_code,business_year,current_value) VALUES ('M106',?,0) ON DUPLICATE KEY UPDATE current_value = current_value", year);
            int next = jdbc.queryForObject("SELECT current_value FROM m1_business_sequence WHERE business_code='M106' AND business_year=? FOR UPDATE", Integer.class, year) + 1;
            if (next > 999999) throw new ApiException(HttpStatus.CONFLICT,"SEQUENCE_EXHAUSTED","本年度申报编号已用完");
            jdbc.update("UPDATE m1_business_sequence SET current_value=? WHERE business_code='M106' AND business_year=?", next, year);
            String id = "M106" + year + String.format(Locale.ROOT,"%06d", next);
            jdbc.update("INSERT INTO m1_practice_submission (submission_id,student_id,unit_id,batch_id,title,content_json) VALUES (?,?,?,?,?,?)",
                    id,s.studentId(),s.unitId(),s.batchId(),input.title().strip(),encode(input));
            return find(id).orElseThrow(ApiException::notFound);
        });
    }
    // 所有写操作先锁住同一申报行：上传、提交、退回与确认不会交叉覆盖。
    public <T> T locked(String id, Function<PracticeSubmission,T> action) {
        return transaction.execute(tx -> action.apply(jdbc.query("SELECT * FROM m1_practice_submission WHERE submission_id=? FOR UPDATE",row,id)
                .stream().findFirst().orElseThrow(ApiException::notFound)));
    }
    public void update(String id, PracticeSubmissionRequest input) {
        jdbc.update("UPDATE m1_practice_submission SET title=?,content_json=?,updated_at=CURRENT_TIMESTAMP WHERE submission_id=?",
                input.title().strip(),encode(input),id);
    }
    public void transition(String id, String status) {
        jdbc.update("UPDATE m1_practice_submission SET status=?,updated_at=CURRENT_TIMESTAMP WHERE submission_id=?",status,id);
    }
    public void delete(String id) {
        jdbc.update("DELETE FROM m1_practice_review WHERE submission_id=?",id);
        jdbc.update("DELETE FROM m1_practice_material WHERE submission_id=?",id);
        jdbc.update("DELETE FROM m1_practice_submission WHERE submission_id=?",id);
    }
    public List<PracticeMaterial> materials(String id) {
        return jdbc.query("SELECT material_id,submission_id,material_kind,file_name,media_type,file_size FROM m1_practice_material WHERE submission_id=? ORDER BY created_at,material_id",
                (r,n) -> new PracticeMaterial(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getInt(6)),id);
    }
    public void addMaterial(PracticeMaterial m, byte[] bytes) {
        jdbc.update("INSERT INTO m1_practice_material (material_id,submission_id,material_kind,file_name,media_type,file_size,file_content) VALUES (?,?,?,?,?,?,?)",
                m.materialId(),m.submissionId(),m.kind(),m.fileName(),m.mediaType(),m.fileSize(),bytes);
    }
    public void removeMaterial(String id, String material) {
        if (jdbc.update("DELETE FROM m1_practice_material WHERE submission_id=? AND material_id=?",id,material) != 1) throw ApiException.notFound();
    }
    public byte[] file(String id, String material) {
        return jdbc.query("SELECT file_content FROM m1_practice_material WHERE submission_id=? AND material_id=?",
                (r,n) -> r.getBytes(1),id,material).stream().findFirst().orElseThrow(ApiException::notFound);
    }
    public List<PracticeReview> reviews(String id) {
        return jdbc.query("SELECT * FROM m1_practice_review WHERE submission_id=? ORDER BY review_order",
                (r,n) -> new PracticeReview(r.getString("review_id"),r.getString("actor_id"),r.getString("actor_role"),r.getString("action_code"),r.getString("opinion"),r.getTimestamp("created_at").toLocalDateTime()),id);
    }
    public void review(String id, String actor, String role, String action, String opinion) {
        jdbc.update("INSERT INTO m1_practice_review (review_id,submission_id,actor_id,actor_role,action_code,opinion) VALUES (?,?,?,?,?,?)",
                UUID.randomUUID().toString(),id,actor,role,action,opinion.strip());
    }
}
