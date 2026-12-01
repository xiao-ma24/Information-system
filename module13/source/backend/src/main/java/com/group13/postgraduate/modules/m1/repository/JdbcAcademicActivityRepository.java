package com.group13.postgraduate.modules.m1.repository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.model.dto.AcademicActivityRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcAcademicActivityRepository implements AcademicActivityRepository {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private static final RowMapper<AcademicActivity> ROW = (rs, n) -> new AcademicActivity(
            rs.getString("activity_record_id"), rs.getString("student_id"), rs.getString("activity_title"),
            rs.getString("activity_type"), rs.getDate("activity_date").toLocalDate(),
            rs.getString("participation_role"), rs.getString("language_code"), rs.getString("record_text"),
            rs.getString("unit_id"), rs.getString("batch_id"), rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("updated_at").toLocalDateTime());
    public JdbcAcademicActivityRepository(@Qualifier("businessJdbcTemplate") JdbcTemplate jdbc,
            @Qualifier("businessDataSource") DataSource source) {
        this.jdbc = jdbc;
        // 明确使用业务库事务，计数和记录必须同时提交；不能用本地账号数据源。
        this.transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
    }
    public List<AcademicActivity> list(List<String> studentIds) {
        if (studentIds.isEmpty()) return List.of();
        String placeholders = String.join(",", Collections.nCopies(studentIds.size(), "?"));
        return jdbc.query("SELECT * FROM academic_activity_record WHERE student_id IN (" + placeholders
                + ") ORDER BY activity_date DESC, activity_record_id DESC", ROW, studentIds.toArray());
    }
    public Optional<AcademicActivity> find(String id) {
        return jdbc.query("SELECT * FROM academic_activity_record WHERE activity_record_id = ?", ROW, id).stream().findFirst();
    }
    public AcademicActivity create(StudentReference student, AcademicActivityRequest input) {
        return transaction.execute(status -> {
            int year = LocalDate.now(ZoneId.of("Asia/Shanghai")).getYear();
            // 重复行也取得写锁，避免MySQL中INSERT IGNORE共享锁升级造成并发取号死锁。
            jdbc.update("INSERT INTO m1_business_sequence (business_code, business_year, current_value) VALUES ('M105', ?, 0) ON DUPLICATE KEY UPDATE current_value = current_value", year);
            int next = jdbc.queryForObject("SELECT current_value FROM m1_business_sequence WHERE business_code = 'M105' AND business_year = ? FOR UPDATE", Integer.class, year) + 1;
            if (next > 999999) throw new ApiException(HttpStatus.CONFLICT, "SEQUENCE_EXHAUSTED", "本年度活动编号已用完，请联系负责人");
            jdbc.update("UPDATE m1_business_sequence SET current_value = ? WHERE business_code = 'M105' AND business_year = ?", next, year);
            String id = "M105" + year + String.format(java.util.Locale.ROOT, "%06d", next);
            jdbc.update("""
                    INSERT INTO academic_activity_record
                    (activity_record_id, student_id, activity_title, activity_type, activity_date, participation_role,
                     language_code, record_text, unit_id, batch_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, id, student.studentId(), input.activityTitle().strip(), input.activityType(), input.activityDate(),
                    input.participationRole(), input.languageCode(), input.recordText().strip(), student.unitId(), student.batchId());
            return find(id).orElseThrow(ApiException::notFound);
        });
    }
    public boolean update(String id, String studentId, AcademicActivityRequest input) {
        return jdbc.update("""
                UPDATE academic_activity_record SET activity_title = ?, activity_type = ?, activity_date = ?,
                participation_role = ?, language_code = ?, record_text = ?, updated_at = CURRENT_TIMESTAMP
                WHERE activity_record_id = ? AND student_id = ?
                """, input.activityTitle().strip(), input.activityType(), input.activityDate(), input.participationRole(),
                input.languageCode(), input.recordText().strip(), id, studentId) == 1;
    }
    public boolean delete(String id, String studentId) {
        return jdbc.update("DELETE FROM academic_activity_record WHERE activity_record_id = ? AND student_id = ?", id, studentId) == 1;
    }
}
