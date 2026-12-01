package com.ustb.coursegrade.common.auth;

import edu.campus.authclient.CampusUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 统一登录接入：把 DBA 认证服务返回的当前用户转换为本组的 CurrentUser。
 *
 * <p>身份映射：
 * STUDENT → 学生，学号取 business_id，学院从本组 student 表补全；
 * TEACHER → 任课教师，工号取 business_id，机构从本组 t_employee 表补全；
 * 其余身份暂不映射，返回 null，由调用方按未登录处理。</p>
 */
@Component
public class UnifiedUserBridge {

    public static final String CAMPUS_USER_ATTRIBUTE = "campusUser";

    private final JdbcTemplate jdbc;

    public UnifiedUserBridge(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public CurrentUser resolve(HttpServletRequest request) {
        if (!(request.getAttribute(CAMPUS_USER_ATTRIBUTE) instanceof CampusUser user)) {
            return null;
        }
        String businessId = user.businessId() == null ? "" : user.businessId();
        return switch (user.role()) {
            case "STUDENT" -> new CurrentUser(
                user.userId(), user.name(), RoleEnum.STUDENT,
                businessId, null, null, queryOne(
                    "SELECT college_id FROM student WHERE student_id = ?", businessId), null);
            case "TEACHER" -> new CurrentUser(
                user.userId(), user.name(), RoleEnum.TEACHER,
                null, businessId, queryOne(
                    "SELECT dict_code FROM sys_code_dict WHERE dict_group = 'teacher_map' AND dict_name = ?",
                    businessId), null, queryOne(
                    "SELECT org_id FROM t_employee WHERE emp_id = ?", businessId));
            default -> null;
        };
    }

    private String queryOne(String sql, String argument) {
        if (argument == null || argument.isBlank()) {
            return null;
        }
        try {
            var rows = jdbc.queryForList(sql, String.class, argument);
            return rows.isEmpty() ? null : rows.get(0);
        } catch (DataAccessException e) {
            return null;
        }
    }
}
