package com.group13.postgraduate.modules.m3.repository;

import com.group13.postgraduate.modules.m3.model.entity.M3Models.*;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

import java.util.*;

import javax.sql.DataSource;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class JdbcM3Directory implements M3Directory {
    private final JdbcTemplate jdbc;

    public JdbcM3Directory(@Qualifier("accountDataSource") DataSource source) {
        jdbc = new JdbcTemplate(source);
    }

    public List<Student> students() {
        return jdbc.query(
                """
                SELECT business_id AS student_id, display_name AS student_name, unit_id, batch_id
                FROM scaffold_auth_account WHERE role='STUDENT' AND enabled=TRUE
                AND unit_id IS NOT NULL AND batch_id IS NOT NULL ORDER BY business_id
                """,
                new DataClassRowMapper<>(Student.class));
    }

    public Optional<Student> student(String id) {
        return students().stream().filter(s -> s.studentId().equals(id)).findFirst();
    }

    public List<Scope> teacherScopes(String id) {
        // 课堂账号尚无教师单位码：以已启用账号的同部门学生单位/批次作只读映射。
        // 岗位责任独立于指导关系；不能据此访问学生的其他业务材料。
        return jdbc.query(
                """
SELECT DISTINCT s.unit_id,s.batch_id FROM scaffold_auth_account s
JOIN scaffold_auth_account t ON s.department=t.department
WHERE t.business_id=? AND t.role='TEACHER' AND t.enabled=TRUE
AND s.role='STUDENT' AND s.enabled=TRUE AND s.unit_id IS NOT NULL AND s.batch_id IS NOT NULL
""",
                new DataClassRowMapper<>(Scope.class),
                id);
    }

    public List<Teacher> teachers() {
        return jdbc.query(
                "SELECT business_id AS teacher_id,display_name AS teacher_name FROM"
                    + " scaffold_auth_account WHERE role='TEACHER' AND enabled=TRUE ORDER BY"
                    + " business_id",
                new DataClassRowMapper<>(Teacher.class));
    }

    public Optional<Teacher> teacher(String id) {
        return jdbc
                .query(
                        "SELECT business_id AS teacher_id,display_name AS teacher_name FROM"
                            + " scaffold_auth_account WHERE role='TEACHER' AND enabled=TRUE AND"
                            + " business_id=?",
                        new DataClassRowMapper<>(Teacher.class),
                        id)
                .stream()
                .findFirst();
    }
}
