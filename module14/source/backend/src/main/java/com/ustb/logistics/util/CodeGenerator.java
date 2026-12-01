package com.ustb.logistics.util;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 单号生成器，复用 lg_code_sequence 表（按 biz_type + 日期 计数，每天重置）。
 * 生成规则：bizType + yyyyMMdd + 4 位流水，例如 BX202611240001。
 */
@Component
public class CodeGenerator {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final JdbcTemplate jdbc;

    public CodeGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public synchronized String next(String bizType) {
        LocalDate today = LocalDate.now();
        jdbc.update("""
                        INSERT INTO lg_code_sequence (biz_type, seq_date, current_value, updated_at)
                        VALUES (?, ?, 1, CURRENT_TIMESTAMP)
                        ON DUPLICATE KEY UPDATE current_value = current_value + 1, updated_at = CURRENT_TIMESTAMP
                        """,
                bizType, today);
        Integer v = jdbc.queryForObject(
                "SELECT current_value FROM lg_code_sequence WHERE biz_type = ? AND seq_date = ?",
                Integer.class, bizType, today);
        int seq = (v == null ? 1 : v);
        return bizType + today.format(DAY) + String.format("%04d", seq);
    }
}
