package com.campus.club.auth;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import edu.campus.authclient.CampusUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.campus.club.common.BusinessException;
import com.campus.club.common.CurrentUser;

@Service
public class UserService {

    private static final List<CurrentUser.User> LOCAL_USERS = List.of(
            new CurrentUser.User(
                    "U202641903", "许安然", "计算机学院", null, 1, "student"),
            new CurrentUser.User(
                    "U202541802", "刘欣然", "经济与管理学院", null, 1, "student"),
            new CurrentUser.User(
                    "U202441925", "罗嘉宁", "人文学院", null, 1, "student"),
            new CurrentUser.User(
                    "U202341504", "赵欣怡", "建筑与艺术学院", null, 1, "student"),
            new CurrentUser.User(
                    "E202500155", "骆允棠", "校团委", null, 3, "teacher"));

    private static final Map<String, CurrentUser.User> USERS_BY_ID =
            java.util.Collections.unmodifiableMap(LOCAL_USERS.stream()
            .collect(java.util.stream.Collectors.toMap(
                    CurrentUser.User::studentId,
                    user -> user,
                    (left, right) -> left,
                    LinkedHashMap::new)));

    private final JdbcTemplate jdbc;
    private final boolean standalone;
    private final String adminLoginName;

    public UserService(JdbcTemplate jdbc, Environment environment,
                       @Value("${campus.club.admin-login-name}") String adminLoginName) {
        this.jdbc = jdbc;
        this.standalone = environment.acceptsProfiles(Profiles.of("standalone"));
        this.adminLoginName = adminLoginName;
        if (!standalone && !supportedLoginName(adminLoginName)) {
            throw new IllegalStateException("M06_ADMIN_LOGIN_NAME 必须是 1 至 20 个字符的统一登录名");
        }
    }

    public CurrentUser.User fromCampus(CampusUser campusUser) {
        if (campusUser == null) {
            throw new BusinessException(401, "登录状态已失效，请重新登录");
        }
        String loginName = campusUser.userId();
        if (!supportedLoginName(loginName)) {
            throw new BusinessException(403, "统一登录名超出社团系统支持的范围");
        }

        int roleCode;
        if ("STUDENT".equals(campusUser.role())) {
            roleCode = 1;
        } else if ("TEACHER".equals(campusUser.role()) && adminLoginName.equals(loginName)) {
            roleCode = 3;
        } else {
            throw new BusinessException(403, "该统一账号没有社团管理模块的访问权限");
        }

        String name = campusUser.name();
        CurrentUser.User user = profile(loginName, name == null || name.isBlank() ? loginName : name, roleCode);
        if (!user.equals(storedUser(loginName))) {
            jdbc.update("""
                    INSERT INTO club_user_profile (user_id, display_name, role_code)
                    VALUES (?, ?, ?)
                    ON DUPLICATE KEY UPDATE display_name = ?, role_code = ?
                    """, loginName, user.studentName(), roleCode, user.studentName(), roleCode);
        }
        return user;
    }

    private static boolean supportedLoginName(String loginName) {
        return loginName != null && !loginName.isBlank() && loginName.equals(loginName.strip())
                && loginName.codePointCount(0, loginName.length()) <= 20;
    }

    private static CurrentUser.User profile(String userId, String name, int roleCode) {
        CurrentUser.User demo = USERS_BY_ID.get(userId);
        return new CurrentUser.User(userId, name, demo == null ? null : demo.collegeName(),
                null, roleCode, roleCode == 3 ? "teacher" : "student");
    }

    private CurrentUser.User storedUser(String userId) {
        return jdbc.query("""
                SELECT user_id, display_name, role_code FROM club_user_profile WHERE user_id = ?
                """, rs -> rs.next() ? profile(rs.getString(1), rs.getString(2), rs.getInt(3)) : null, userId);
    }

    private CurrentUser.User lookup(String userId) {
        CurrentUser.User current = CurrentUser.getOrNull();
        if (current != null && current.studentId().equals(userId)) {
            return current;
        }
        if (!standalone && userId != null) {
            CurrentUser.User stored = storedUser(userId);
            if (stored != null) {
                return stored;
            }
        }
        return USERS_BY_ID.get(userId);
    }

    public Map<String, Object> select(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new BusinessException(400, "请选择进入身份");
        }
        return findPublicUser(userId.trim());
    }

    public CurrentUser.User findUser(String userId) {
        CurrentUser.User user = lookup(userId);
        if (user == null) {
            throw new BusinessException(401, "主系统尚未提供当前用户信息");
        }
        return user;
    }

    public Map<String, Object> findPublicUser(String userId) {
        CurrentUser.User user = findUser(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("student_id", user.studentId());
        result.put("user_id", user.studentId());
        result.put("student_name", user.studentName());
        result.put("college_name", user.collegeName());
        result.put("phone", user.phone());
        result.put("role_code", user.roleCode());
        result.put("identity_type", user.identityType());

        Integer managedClubCount = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM club c
                WHERE c.leader_id = ?
                  AND NOT EXISTS (
                      SELECT 1 FROM audit_record cancel_audit
                      WHERE cancel_audit.biz_type = 2
                        AND cancel_audit.biz_id = c.club_id
                        AND cancel_audit.audit_result = 1
                  )
                  AND COALESCE((
                      SELECT register_audit.audit_result
                      FROM audit_record register_audit
                      WHERE register_audit.biz_type = 1
                        AND register_audit.biz_id = c.club_id
                        AND register_audit.audit_opinion NOT LIKE '[社团资料变更]%'
                      ORDER BY register_audit.audit_id DESC
                      LIMIT 1
                  ), 1) = 1
                """, Integer.class, user.studentId());
        result.put("managed_club_count", managedClubCount == null ? 0 : managedClubCount);

        List<String> hobbyTags = user.roleCode() == 3
                ? List.of()
                : jdbc.queryForList("""
                        SELECT tag_code FROM user_hobby_tag
                        WHERE user_id = ?
                        ORDER BY sort_no, tag_code
                        """, String.class, user.studentId());
        result.put("hobby_tags", hobbyTags);
        result.put("hobby_profile_complete", user.roleCode() == 3 || !hobbyTags.isEmpty());
        return result;
    }

    public List<CurrentUser.User> students() {
        if (!standalone) {
            return jdbc.query("""
                    SELECT user_id, display_name, role_code
                    FROM club_user_profile WHERE role_code = 1 ORDER BY user_id
                    """, (rs, row) -> profile(rs.getString(1), rs.getString(2), rs.getInt(3)));
        }
        return LOCAL_USERS.stream()
                .filter(user -> user.roleCode() == 1)
                .toList();
    }

    public String firstAdminId() {
        if (!standalone) {
            return adminLoginName;
        }
        return LOCAL_USERS.stream()
                .filter(user -> user.roleCode() == 3)
                .map(CurrentUser.User::studentId)
                .findFirst()
                .orElseThrow(() -> new BusinessException(500, "系统缺少团委管理员教师账号"));
    }

    public Map<String, Object> profileMap(String userId) {
        CurrentUser.User user = findUser(userId);
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("student_id", user.studentId());
        profile.put("user_id", user.studentId());
        profile.put("student_name", user.studentName());
        profile.put("college_name", user.collegeName());
        profile.put("phone", user.phone());
        profile.put("role_code", user.roleCode());
        profile.put("identity_type", user.identityType());
        profile.put("hobby_tags", user.roleCode() == 3
                ? List.of()
                : jdbc.queryForList("""
                        SELECT tag_code FROM user_hobby_tag
                        WHERE user_id = ?
                        ORDER BY sort_no, tag_code
                        """, String.class, user.studentId()));
        return profile;
    }

    public boolean isStudent(String userId) {
        CurrentUser.User user = lookup(userId);
        return user != null && user.roleCode() == 1;
    }

    public String displayName(String userId) {
        CurrentUser.User user = lookup(userId);
        return user == null ? String.valueOf(userId) : user.studentName();
    }

    public String collegeName(String userId) {
        CurrentUser.User user = lookup(userId);
        return user == null ? "外部身份" : user.collegeName();
    }

    public String phone(String userId) {
        CurrentUser.User user = lookup(userId);
        return user == null ? null : user.phone();
    }

    public void enrich(
            Map<String, Object> row,
            String idField,
            String nameField,
            String collegeField,
            String phoneField) {
        String userId = String.valueOf(row.get(idField));
        CurrentUser.User user = lookup(userId);
        row.put(nameField, user == null ? userId : user.studentName());
        row.put(collegeField, user == null ? "外部身份" : user.collegeName());
        if (phoneField != null) {
            row.put(phoneField, user == null ? null : user.phone());
        }
    }
}
