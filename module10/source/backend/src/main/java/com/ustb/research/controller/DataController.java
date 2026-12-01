package com.ustb.research.controller;

import com.ustb.research.auth.CurrentUser;
import com.ustb.research.auth.CurrentUserService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only data endpoints for the first integration step. They deliberately
 * return column names as stored in research_mgmt so the frontend can map them.
 */
@RestController
@Profile("standalone")
@RequestMapping("/api")
public class DataController {

    private final JdbcTemplate jdbcTemplate;
    private final CurrentUserService currentUserService;

    public DataController(JdbcTemplate jdbcTemplate, CurrentUserService currentUserService) {
        this.jdbcTemplate = jdbcTemplate;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/projects")
    public List<Map<String, Object>> projects(
            @RequestParam(defaultValue = "100") int limit
    ) {
        return queryTable("rsr_project", "project_id", limit);
    }

    @GetMapping("/achievements")
    public List<Map<String, Object>> achievements(
            @RequestParam(defaultValue = "100") int limit
    ) {
        return queryTable("rsr_achievement", "college_id", limit);
    }

    @GetMapping("/funds")
    public List<Map<String, Object>> funds(
            @RequestParam(defaultValue = "100") int limit
    ) {
        return queryTable("rsr_project_fund", "tz_id", limit);
    }

    @GetMapping("/overview")
    public Map<String, Object> overview() {
        CurrentUser user = currentUserService.current();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("user", user);
        result.put("projects", count("rsr_project"));
        result.put("achievements", count("rsr_achievement"));
        result.put("funds", count("rsr_project_fund"));
        result.put("members", count("rsr_project_member"));
        return result;
    }

    @GetMapping("/tables")
    public List<Map<String, Object>> tables() {
        return jdbcTemplate.queryForList(
                "SELECT table_name, table_rows, table_comment " +
                        "FROM information_schema.tables " +
                        "WHERE table_schema = DATABASE() AND table_name LIKE 'rsr\\_%' " +
                        "ORDER BY table_name"
        );
    }

    private List<Map<String, Object>> queryTable(String table, String orderBy, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        String sql = "SELECT * FROM `" + table + "` ORDER BY `" + orderBy + "` LIMIT ?";
        return jdbcTemplate.queryForList(sql, safeLimit);
    }

    private Integer count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM `" + table + "`", Integer.class);
    }
}
