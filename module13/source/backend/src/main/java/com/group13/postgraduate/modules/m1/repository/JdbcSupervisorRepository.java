package com.group13.postgraduate.modules.m1.repository;

import java.util.*;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorProfile;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
@Profile("cloud-mysql")
public class JdbcSupervisorRepository implements SupervisorRepository {
    private static final String TABLE = "m1_supervisor_public_profile";
    private static final String COLUMNS = "teacher_id, name, department, major, title, supervisor_type, "
            + "research_directions, email, phone, office, introduction";
    private static final RowMapper<SupervisorProfile> MAPPER = (rs, n) -> new SupervisorProfile(
            rs.getString("teacher_id"), rs.getString("name"), rs.getString("department"), rs.getString("major"),
            rs.getString("title"), rs.getString("supervisor_type"), rs.getString("research_directions"),
            rs.getString("email"), rs.getString("phone"), rs.getString("office"), rs.getString("introduction"));
    private final JdbcTemplate jdbc;

    public JdbcSupervisorRepository(@Qualifier("businessJdbcTemplate") JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public SupervisorSearchResponse search(SupervisorSearchRequest query) {
        var where = new StringBuilder(" WHERE published = TRUE");
        var args = new ArrayList<Object>();
        if (!query.keyword().isEmpty()) {
            where.append(" AND (name LIKE ? ESCAPE '!' OR research_directions LIKE ? ESCAPE '!')");
            String like = "%" + query.keyword().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            args.add(like); args.add(like);
        }
        for (var filter : List.of(Map.entry("department", query.department()),
                Map.entry("major", query.major()), Map.entry("title", query.title()))) {
            if (!filter.getValue().isEmpty()) {
                where.append(" AND ").append(filter.getKey()).append(" = ?"); args.add(filter.getValue());
            }
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM " + TABLE + where, Long.class, args.toArray());
        args.add(query.pageSize()); args.add((query.page() - 1) * query.pageSize());
        var items = jdbc.query("SELECT " + COLUMNS + " FROM " + TABLE + where
                + " ORDER BY teacher_id LIMIT ? OFFSET ?", MAPPER, args.toArray())
                .stream().map(SupervisorSummary::from).toList();
        return new SupervisorSearchResponse(items, total == null ? 0 : total, query.page(), query.pageSize());
    }

    public SupervisorFilters filters() {
        var rows = jdbc.query("SELECT " + COLUMNS + " FROM " + TABLE + " WHERE published = TRUE", MAPPER);
        return new SupervisorFilters(rows.stream().map(SupervisorProfile::department).distinct().sorted().toList(),
                rows.stream().map(SupervisorProfile::major).distinct().sorted().toList(),
                rows.stream().map(SupervisorProfile::title).distinct().sorted().toList());
    }

    public Optional<SupervisorProfile> findPublished(String teacherId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM " + TABLE
                + " WHERE teacher_id = ? AND published = TRUE", MAPPER, teacherId).stream().findFirst();
    }
}
