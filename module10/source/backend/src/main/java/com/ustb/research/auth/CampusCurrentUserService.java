package com.ustb.research.auth;

import edu.campus.authclient.CampusUserContext;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.context.annotation.RequestScope;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("!standalone")
@RequestScope
public class CampusCurrentUserService implements CurrentUserService {
    private final JdbcTemplate jdbc;
    private CurrentUser user;

    public CampusCurrentUserService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public CurrentUser current() {
        if (user != null) return user;
        var campus = CampusUserContext.getOrNull();
        if (campus == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录校园门户");
        }
        String name = campus.name() == null || campus.name().isBlank() ? campus.userId() : campus.name();
        user = jdbc.query("""
                SELECT employee_id, role_code, college, department
                FROM m10_campus_identity WHERE login_name = ? AND enabled = 1
                """, rs -> rs.next()
                ? new CurrentUser(campus.userId(), rs.getString("role_code"), rs.getString("employee_id"),
                        name, rs.getString("college"), rs.getString("department"))
                : null, campus.userId());
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "当前账号未开通科研管理");
        }
        return user;
    }
}
