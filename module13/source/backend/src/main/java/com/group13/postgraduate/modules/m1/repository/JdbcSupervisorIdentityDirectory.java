package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import javax.sql.DataSource;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.*;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorStudent;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

/** 本阶段只读课堂身份和既有指导关系，后续替换为学籍/师资权威数据。 */
@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcSupervisorIdentityDirectory implements SupervisorIdentityDirectory {
    private final JdbcTemplate jdbc;
    private static final String STUDENTS = """
            SELECT business_id, display_name, department, major, unit_id, batch_id
            FROM scaffold_auth_account WHERE role = 'STUDENT' AND enabled = TRUE
            AND unit_id IS NOT NULL AND batch_id IS NOT NULL
            """;
    private static final RowMapper<SupervisorStudent> MAPPER = (rs, n) -> new SupervisorStudent(
            rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6));
    public JdbcSupervisorIdentityDirectory(@Qualifier("accountDataSource") DataSource source) { jdbc = new JdbcTemplate(source); }
    public Optional<SupervisorStudent> student(String studentId) {
        return jdbc.query(STUDENTS + " AND business_id = ?", MAPPER, studentId).stream().findFirst();
    }
    public List<SupervisorStudent> managedStudents(CurrentUser admin) {
        return students().stream()
                .filter(s -> admin.managementScopes().contains(new ManagementScope(BusinessModule.M1, s.unitId(), s.batchId())))
                .toList();
    }
    public List<SupervisorStudent> students() {
        return jdbc.query(STUDENTS + " ORDER BY business_id", MAPPER);
    }
    public Optional<String> legacyTeacher(String studentId) {
        var ids = jdbc.query("SELECT teacher_id FROM scaffold_auth_guidance WHERE student_id = ? AND active = TRUE ORDER BY teacher_id",
                (rs, n) -> rs.getString(1), studentId);
        if (ids.size() > 1) throw new ApiException(HttpStatus.CONFLICT, "SUPERVISOR_RELATION_CONFLICT", "存在多条有效指导关系，请联系管理员核对");
        return ids.stream().findFirst();
    }
    public boolean teacherEnabled(String teacherId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM scaffold_auth_account WHERE role = 'TEACHER' AND business_id = ? AND enabled = TRUE",
                Integer.class, teacherId) > 0;
    }
}
