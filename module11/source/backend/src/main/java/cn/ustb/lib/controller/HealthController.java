package cn.ustb.lib.controller;

import cn.ustb.lib.common.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

	private final JdbcTemplate jdbc;

	public HealthController(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@GetMapping("/api/health")
	public ApiResponse<Object> health() {
		Integer one = jdbc.queryForObject("SELECT 1", Integer.class);
		String ver = jdbc.queryForObject("SELECT VERSION()", String.class);
		String database = jdbc.queryForObject("SELECT DATABASE()", String.class);
		return ApiResponse.ok(java.util.Map.of("db", one, "version", ver, "database", database));
	}
}
