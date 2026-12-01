package cn.ustb.lib.common;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public final class SeqUtil {

	private SeqUtil() {
	}

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

	/** Allocate a daily sequence atomically, starting after pre-migration numbers. */
	public static String no(JdbcTemplate jdbc, String table, String column, String prefix) {
		if (!table.matches("[a-z_]+") || !column.matches("[a-z_]+") || !prefix.matches("[A-Z]+"))
			throw new IllegalArgumentException("Invalid sequence identifier");
		String key = prefix + LocalDate.now().format(DAY);
		Long sequence = jdbc.execute((ConnectionCallback<Long>) connection -> {
			long existing;
			String sql = "SELECT COALESCE(MAX(CAST(RIGHT(`" + column + "`,4) AS UNSIGNED)),0) FROM `" + table
					+ "` WHERE `" + column + "` REGEXP ?";
			try (var statement = connection.prepareStatement(sql)) {
				statement.setString(1, "^" + key + "[0-9]{4}$");
				try (var result = statement.executeQuery()) { result.next(); existing = result.getLong(1); }
			}
			try (var statement = connection.prepareStatement("""
					INSERT INTO lib_sequence(sequence_key, sequence_value) VALUES (?, LAST_INSERT_ID(?))
					ON DUPLICATE KEY UPDATE sequence_value=LAST_INSERT_ID(GREATEST(sequence_value, ?)+1)
					""")) {
				statement.setString(1, key);
				statement.setLong(2, existing + 1);
				statement.setLong(3, existing);
				statement.executeUpdate();
			}
			try (var statement = connection.createStatement(); var result = statement.executeQuery("SELECT LAST_INSERT_ID()")) {
				result.next(); return result.getLong(1);
			}
		});
		if (sequence == null || sequence > 9999) throw new ApiException(500, "当日单号已用尽，请联系管理员");
		return key + String.format("%04d", sequence);
	}
}
