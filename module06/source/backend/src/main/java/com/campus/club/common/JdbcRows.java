package com.campus.club.common;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

public final class JdbcRows {

    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private JdbcRows() {
    }

    public static Map<String, Object> map(ResultSet rs, int rowNum) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        Map<String, Object> row = new LinkedHashMap<>();
        for (int index = 1; index <= meta.getColumnCount(); index++) {
            String key = meta.getColumnLabel(index).toLowerCase();
            Object value = rs.getObject(index);
            if (value instanceof Timestamp timestamp) {
                value = timestamp.toLocalDateTime().format(DATE_TIME);
            } else if (value instanceof Date date) {
                value = date.toLocalDate().format(DATE);
            } else if (value instanceof java.math.BigDecimal decimal) {
                value = decimal.doubleValue();
            }
            row.put(key, value);
        }
        return row;
    }

    public static String text(Map<String, Object> body, String key, boolean required) {
        Object value = body.get(key);
        String text = value == null ? "" : String.valueOf(value).trim();
        if (required && text.isEmpty()) {
            throw new BusinessException("缺少必要参数：" + key);
        }
        return text;
    }

    public static int integer(Map<String, Object> body, String key, int defaultValue) {
        Object value = body.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            return defaultValue;
        }
        return Integer.parseInt(String.valueOf(value));
    }

    public static long longValue(Map<String, Object> body, String key, long defaultValue) {
        Object value = body.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            return defaultValue;
        }
        return Long.parseLong(String.valueOf(value));
    }
}
