package com.ustb.logistics.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 启动时检查数据库连通性。
 * 注意：Spring Boot 打印 "Started" 并不代表连上了库（Hikari 是懒加载），
 * 所以这里主动执行一次 SELECT 1，把真实结果显示在控制台。
 */
@Component
public class StartupDiagnostics implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupDiagnostics.class);

    private final JdbcTemplate jdbc;

    public StartupDiagnostics(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            Integer one = jdbc.queryForObject("SELECT 1", Integer.class);
            String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
            Integer tables = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE()",
                    Integer.class);

            log.info("数据库连接成功：SELECT 1 = {}，当前库 = {}，表数量 = {}", one, db, tables);
            if (tables != null && tables < 35) {
                log.warn("当前库只有 {} 张表，少于预期的 35 张，请确认 schema.sql 是否完整执行", tables);
            }
        } catch (Exception e) {
            log.error("""

                    数据库连接失败，按下面顺序排查：
                      1) 环境变量 DB_URL / DB_USER / DB_PASSWORD 是否在「当前这个终端」设置过
                      2) DB_URL 的库名是否为 logistics_mgmt
                      3) JDBC URL 中的 TLS 配置和端口是否与数据库一致
                      4) 当前网络是否能访问数据库端口
                    原始错误：{}
                    """, e.getMessage());
        }
    }
}
