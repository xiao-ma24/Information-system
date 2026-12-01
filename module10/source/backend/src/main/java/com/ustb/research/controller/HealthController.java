package com.ustb.research.controller;

import com.ustb.research.auth.CurrentUserService;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService users;
    private final boolean standalone;

    public HealthController(JdbcTemplate jdbcTemplate, CurrentUserService users, Environment environment) {
        this.jdbcTemplate = jdbcTemplate;
        this.users = users;
        standalone = environment.acceptsProfiles(Profiles.of("standalone"));
    }

    @GetMapping
    public Map<String, Object> health() {
        return Map.of("ok", true, "service", "m10-backend");
    }

    @GetMapping("/db")
    public Map<String, Object> database() {
        if (!standalone && !"RESEARCH_ADMIN".equals(users.current().role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅科研院管理员可检查数据库");
        }
        Integer one = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        String version = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);
        Integer tables = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables " +
                        "WHERE table_schema = DATABASE() AND table_name LIKE 'rsr\\_%'",
                Integer.class
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", one != null && one == 1);
        result.put("database", jdbcTemplate.queryForObject("SELECT DATABASE()", String.class));
        result.put("version", version);
        result.put("tables", tables);
        return result;
    }
}
