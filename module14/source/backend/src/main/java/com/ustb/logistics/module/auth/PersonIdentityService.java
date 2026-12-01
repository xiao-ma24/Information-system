package com.ustb.logistics.module.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
class PersonIdentityService {
    private final JdbcTemplate jdbc;

    PersonIdentityService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    CurrentUser findActive(String personCode) {
        return jdbc.query("""
                SELECT person_id, person_code, name, person_category, department, position
                  FROM lg_person
                 WHERE person_code = ? AND person_status = 1
                """, rs -> {
            if (!rs.next()) {
                return null;
            }
            long personId = rs.getLong("person_id");
            String department = rs.getString("department");
            String position = rs.getString("position");
            String role = deriveRole(rs.getString("person_category"), department, position);
            return new CurrentUser(Long.toString(personId), role, rs.getString("person_code"),
                    personId, rs.getString("name"), department, position);
        }, personCode);
    }

    private String deriveRole(String category, String department, String position) {
        if (AccessService.STUDENT.equals(category)) {
            return AccessService.STUDENT;
        }
        if (AccessService.TEACHER.equals(category)) {
            return AccessService.TEACHER;
        }

        String dept = department == null ? "" : department;
        String job = position == null ? "" : position;
        if (job.contains("系统管理员") || job.contains("信息技术")) {
            return AccessService.SYS_ADMIN;
        }
        if (AccessService.DEPT_ADMIN.equals(category) || dept.contains("办公室")
                || dept.contains("计划管理科") || dept.contains("财务室") || dept.contains("人力资源中心")
                || job.contains("主任") || job.contains("处长") || job.contains("科长")) {
            return AccessService.DEPT_ADMIN;
        }
        return AccessService.STAFF;
    }
}
