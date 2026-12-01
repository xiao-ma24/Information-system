package com.campus.club.service;

import java.util.List;

import javax.sql.DataSource;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Service;

@Service
public class DemoResetService {

    private static final List<String> TABLES = List.of(
            "activity_plaza_post_like",
            "activity_plaza_reply",
            "activity_plaza_post_image",
            "activity_plaza_post",
            "volunteer_hour_like",
            "sports_activity_rating",
            "user_hobby_tag",
            "volunteer_hour_summary",
            "volunteer_hour",
            "activity_sign",
            "registration",
            "audit_record",
            "volunteer_activity",
            "activity",
            "club_assessment",
            "club_member",
            "club");

    private final JdbcTemplate jdbc;
    private final DataSource dataSource;

    public DemoResetService(JdbcTemplate jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    public void reset() {
        Resource demoData = new ClassPathResource("02-data.sql");
        if (!demoData.exists()) {
            throw new com.campus.club.common.BusinessException(
                    404, "当前部署未包含演示数据，不能执行重置");
        }
        jdbc.execute("SET FOREIGN_KEY_CHECKS = 0");
        try {
            for (String table : TABLES) {
                jdbc.execute("TRUNCATE TABLE " + table);
            }
        } finally {
            jdbc.execute("SET FOREIGN_KEY_CHECKS = 1");
        }
        ResourceDatabasePopulator populator =
                new ResourceDatabasePopulator(demoData);
        populator.setSqlScriptEncoding("UTF-8");
        populator.execute(dataSource);
    }
}
