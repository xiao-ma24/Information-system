package com.group13.postgraduate.common.auth.account;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import com.group13.postgraduate.common.auth.*;
import org.springframework.jdbc.core.JdbcTemplate;

public class JdbcAccountStore implements AccountStore {
    private final JdbcTemplate jdbc;
    public JdbcAccountStore(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Optional<AccountRecord> findByUsername(String username) {
        return find("username", username);
    }
    public Optional<AccountRecord> findByUserId(String userId) { return find("user_id", userId); }

    private record StoredAccount(String id, String username, String passwordHash, boolean enabled,
            Role role, String businessId, AccountProfile profile) {}

    private Optional<AccountRecord> find(String column, String value) {
        // column 仅由上述两个服务端常量提供，所有输入均使用绑定参数。
        var stored = jdbc.query("SELECT * FROM scaffold_auth_account WHERE " + column + " = ?", (rs, row) -> {
            Role role = Role.valueOf(rs.getString("role"));
            String businessId = rs.getString("business_id");
            String roleName = switch (role) {
                case STUDENT -> "研究生"; case TEACHER -> "老师"; case ADMIN -> "研究生院管理员";
            };
            return new StoredAccount(rs.getString("user_id"), rs.getString("username"), rs.getString("password_hash"),
                    rs.getBoolean("enabled"), role, businessId,
                    new AccountProfile(rs.getString("display_name"), businessId, rs.getString("department"),
                            rs.getString("major"), rs.getString("phone"), roleName, rs.getString("data_source")));
        }, value).stream().findFirst();
        // 先释放账号查询的连接，再读取权限和范围；不能在RowMapper内嵌套取连接。
        return stored.map(account -> {
            Set<Permission> permissions = new HashSet<>(jdbc.query(
                    "SELECT permission FROM scaffold_auth_permission WHERE user_id = ?",
                    (p, n) -> Permission.valueOf(p.getString(1)), account.id()));
            Set<ManagementScope> scopes = new HashSet<>(jdbc.query(
                    "SELECT module, unit_id, batch_id FROM scaffold_auth_scope WHERE user_id = ?",
                    (s, n) -> new ManagementScope(BusinessModule.valueOf(s.getString(1)),
                            s.getString(2), s.getString(3)), account.id()));
            return new AccountRecord(account.username(), account.passwordHash(), account.enabled(),
                    new CurrentUser(account.id(), account.role(), account.businessId(), permissions, scopes), account.profile());
        });
    }

    public boolean isActiveSupervisor(String teacherId, String studentId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM scaffold_auth_guidance
                WHERE teacher_id = ? AND student_id = ? AND active = TRUE
                """, Integer.class, teacherId, studentId);
        return count != null && count > 0;
    }
}
