package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import javax.sql.DataSource;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.modules.m1.model.entity.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcSupervisorSelectionRepository implements SupervisorSelectionRepository {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private static final String APPLICATIONS = """
            SELECT a.*, r.file_name, r.media_type, r.file_size
            FROM m1_supervisor_application a
            LEFT JOIN m1_supervisor_resume r ON r.application_id = a.application_id
            """;
    private static final RowMapper<SupervisorApplication> MAPPER = (rs, n) -> new SupervisorApplication(
            rs.getString("application_id"), rs.getString("student_id"), rs.getString("student_name"),
            rs.getString("department"), rs.getString("major"), rs.getString("unit_id"), rs.getString("batch_id"),
            rs.getString("teacher_id"), rs.getString("teacher_name"), rs.getString("message"), rs.getString("status"),
            rs.getString("opinion"), rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("reviewed_at") == null ? null : rs.getTimestamp("reviewed_at").toLocalDateTime(),
            rs.getString("file_name") == null ? null : new SupervisorResume(
                    rs.getString("file_name"), rs.getString("media_type"), rs.getInt("file_size")));
    public JdbcSupervisorSelectionRepository(@Qualifier("businessJdbcTemplate") JdbcTemplate jdbc,
            @Qualifier("businessDataSource") DataSource source) {
        this.jdbc = jdbc; tx = new TransactionTemplate(new DataSourceTransactionManager(source));
    }
    public Optional<String> findForStudent(String studentId) {
        try {
            return jdbc.query("SELECT teacher_id FROM m1_supervisor_selection WHERE student_id = ? AND teacher_id IS NOT NULL",
                    (rs, n) -> rs.getString(1), studentId).stream().findFirst();
        } catch (DataAccessException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SUPERVISOR_STORE_UNAVAILABLE", "指导关系暂时无法读取，请稍后重试");
        }
    }
    public List<SupervisorApplication> studentApplications(String studentId) {
        return jdbc.query(APPLICATIONS + " WHERE a.student_id = ? ORDER BY a.created_at DESC, a.application_id", MAPPER, studentId);
    }
    public List<SupervisorApplication> teacherApplications(String teacherId) {
        return jdbc.query(APPLICATIONS + " WHERE a.teacher_id = ? ORDER BY a.created_at DESC, a.application_id", MAPPER, teacherId);
    }
    private String lockStudent(String studentId) {
        jdbc.update("INSERT IGNORE INTO m1_supervisor_selection (student_id) VALUES (?)", studentId);
        return jdbc.queryForObject("SELECT teacher_id FROM m1_supervisor_selection WHERE student_id = ? FOR UPDATE",
                (rs, n) -> rs.getString(1), studentId);
    }
    public SupervisorApplication apply(SupervisorStudent student, SupervisorProfile teacher, SupervisorResume resume, byte[] bytes) {
        return tx.execute(status -> {
            if (lockStudent(student.studentId()) != null) throw conflict("已确认导师，不能重复选择");
            int pending = jdbc.queryForObject("SELECT COUNT(*) FROM m1_supervisor_application WHERE student_id = ? AND status = 'PENDING'", Integer.class, student.studentId());
            if (pending > 0) throw conflict("已有待处理申请，请等待导师处理");
            String id = UUID.randomUUID().toString().replace("-", "");
            jdbc.update("""
                    INSERT INTO m1_supervisor_application
                    (application_id, student_id, student_name, department, major, unit_id, batch_id, teacher_id, teacher_name, message, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING')
                    """, id, student.studentId(), student.name(), student.department(), student.major(), student.unitId(), student.batchId(),
                    teacher.teacherId(), teacher.name(), "");
            jdbc.update("""
                    INSERT INTO m1_supervisor_resume (application_id,file_name,media_type,file_size,file_content)
                    VALUES (?,?,?,?,?)
                    """, id, resume.fileName(), resume.mediaType(), resume.fileSize(), bytes);
            return find(id);
        });
    }
    public SupervisorApplication find(String id) {
        return jdbc.query(APPLICATIONS + " WHERE a.application_id = ?", MAPPER, id)
                .stream().findFirst().orElseThrow(ApiException::notFound);
    }
    public byte[] resume(String id) {
        return jdbc.query("SELECT file_content FROM m1_supervisor_resume WHERE application_id = ?",
                (rs, n) -> rs.getBytes(1), id).stream().findFirst().orElseThrow(ApiException::notFound);
    }
    public SupervisorApplication review(String applicationId, String teacherId, boolean approved, String opinion) {
        return tx.execute(status -> {
            var initial = find(applicationId);
            if (!initial.teacherId().equals(teacherId)) throw ApiException.forbidden();
            // 所有提交和处理都先锁同一学生行，避免并发产生重复待处理申请或双导师。
            String confirmed = lockStudent(initial.studentId());
            jdbc.queryForObject("SELECT application_id FROM m1_supervisor_application WHERE application_id = ? FOR UPDATE",
                    String.class, applicationId);
            var application = find(applicationId);
            if (!application.status().equals("PENDING")) throw conflict("该申请已处理，请刷新列表");
            if (confirmed != null) throw conflict("该学生已有导师，请联系管理员核对");
            if (approved) jdbc.update("UPDATE m1_supervisor_selection SET teacher_id = ?, confirmed_at = CURRENT_TIMESTAMP WHERE student_id = ?",
                    teacherId, application.studentId());
            jdbc.update("UPDATE m1_supervisor_application SET status = ?, opinion = ?, reviewed_at = CURRENT_TIMESTAMP WHERE application_id = ?",
                    approved ? "ACCEPTED" : "REJECTED", opinion, applicationId);
            return find(applicationId);
        });
    }
    private ApiException conflict(String message) { return new ApiException(HttpStatus.CONFLICT, "SUPERVISOR_APPLICATION_CONFLICT", message); }
}
