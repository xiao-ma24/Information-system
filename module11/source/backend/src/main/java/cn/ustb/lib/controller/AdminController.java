package cn.ustb.lib.controller;

import cn.ustb.lib.common.*;
import cn.ustb.lib.service.PermService;
import cn.ustb.lib.service.ReportService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

	private final JdbcTemplate jdbc;
	private final LogService logs;
	private final ReportService reports;
	private final PermService perms;

	public AdminController(JdbcTemplate jdbc, LogService logs, ReportService reports, PermService perms) {
		this.jdbc = jdbc;
		this.logs = logs;
		this.reports = reports;
		this.perms = perms;
	}

	// ---------- 借阅规则 ----------
	@GetMapping("/rules")
	public ApiResponse<List<Map<String, Object>>> rules() {
		Authz.require();
		return ApiResponse.ok(jdbc.queryForList("SELECT * FROM lib_borrow_rule ORDER BY reader_type"));
	}

	@PutMapping("/rules/{readerType}")
	public ApiResponse<String> saveRule(@PathVariable int readerType, @RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("admin");
		Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM lib_borrow_rule WHERE reader_type=?", Integer.class, readerType);
		if (exists != null && exists > 0) {
			jdbc.update("""
					UPDATE lib_borrow_rule SET max_borrow=?, loan_days=?, renew_limit=?, renew_days=?, fine_rate=?, enabled=?, update_by=?
					WHERE reader_type=?
					""", body.get("maxBorrow"), body.get("loanDays"), body.get("renewLimit"), body.get("renewDays"),
					body.get("fineRate"), body.get("enabled"), cu.userId(), readerType);
		} else {
			jdbc.update("""
					INSERT INTO lib_borrow_rule(rule_id, reader_type, max_borrow, loan_days, renew_limit, renew_days, fine_rate, enabled, create_by)
					VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
					""", "BR" + readerType, readerType, body.get("maxBorrow"), body.get("loanDays"), body.get("renewLimit"),
					body.get("renewDays"), body.get("fineRate"), body.get("enabled"), cu.userId());
		}
		logs.write(cu, 2, "rule-" + readerType, true, req.getRemoteAddr());
		return ApiResponse.ok("saved");
	}

	// ---------- 用户 ----------
	@GetMapping("/users")
	public ApiResponse<List<Map<String, Object>>> users() {
		Authz.require("admin");
		return ApiResponse.ok(jdbc.queryForList(
				"SELECT user_id, account, user_name, user_type, is_admin, bind_id, status, last_login FROM lib_user ORDER BY user_id"));
	}

	@PostMapping("/users")
	public ApiResponse<String> createUser(@RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("admin");
		String salt = PasswordUtil.salt();
		jdbc.update("""
				INSERT INTO lib_user(account, user_name, user_type, is_admin, bind_id, password_hash, salt, status, create_by)
				VALUES (?,?,?,?,?,?,?,?,?)
				""", body.get("account"), body.get("name"), body.get("userType"), body.getOrDefault("isAdmin", 0),
				body.get("bindId"), PasswordUtil.hash(salt, String.valueOf(body.getOrDefault("password", "Lib@123"))),
				salt, 1, cu.userId());
		logs.write(cu, 1, String.valueOf(body.get("account")), true, req.getRemoteAddr());
		return ApiResponse.ok("created");
	}

	@PutMapping("/users/{id}")
	public ApiResponse<String> updateUser(@PathVariable long id, @RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("admin");
		if (body.get("password") != null && !String.valueOf(body.get("password")).isBlank()) {
			String salt = PasswordUtil.salt();
			jdbc.update("UPDATE lib_user SET salt=?, password_hash=? WHERE user_id=?", salt,
					PasswordUtil.hash(salt, String.valueOf(body.get("password"))), id);
		}
		jdbc.update("""
				UPDATE lib_user SET user_type=?, is_admin=?, status=?, update_by=? WHERE user_id=?
				""", body.get("userType"), body.get("isAdmin"), body.getOrDefault("status", 1), cu.userId(), id);
		logs.write(cu, 2, String.valueOf(id), true, req.getRemoteAddr());
		return ApiResponse.ok("updated");
	}

	// ---------- 统计 ----------
	@GetMapping("/stat/borrow")
	public ApiResponse<Map<String, Object>> statBorrow(@RequestParam(defaultValue = "30") int days) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(Map.of(
				"daily", jdbc.queryForList("""
						SELECT DATE(borrow_date) d, COUNT(*) c FROM lib_borrow
						WHERE borrow_date >= CURDATE() - INTERVAL ? DAY GROUP BY DATE(borrow_date) ORDER BY d
						""", days),
				"hot", jdbc.queryForList("""
						SELECT bk.reader_title, bk.class_no, COUNT(*) c FROM lib_borrow b
						JOIN lib_book_item i ON i.barcode=b.barcode JOIN lib_book bk ON bk.isbn=i.isbn
						GROUP BY bk.book_id ORDER BY c DESC LIMIT 10
						"""),
				"overdue", jdbc.queryForList("""
						SELECT COUNT(*) c FROM lib_borrow WHERE borrow_status IN (0,2) AND due_date < CURDATE()
						""")));
	}

	@GetMapping("/stat/seat")
	public ApiResponse<List<Map<String, Object>>> statSeat(@RequestParam(defaultValue = "30") int days) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT z.zone_id, z.zone_name, z.seat_total,
				       COUNT(b.booking_id) book_cnt,
				       IFNULL(SUM(b.booking_status=2),0) used_cnt,
				       ROUND(IFNULL(SUM(b.booking_status=2),0) * 100 / GREATEST(1, COUNT(b.booking_id)), 2) done_rate,
				       (SELECT COUNT(*) FROM lib_violation v
					JOIN lib_seat_booking b2 ON b2.booking_id=v.booking_id
					JOIN lib_seat s2 ON s2.seat_id=b2.seat_id
					WHERE s2.zone_id=z.zone_id AND b2.use_date >= CURDATE() - INTERVAL ? DAY) viol_cnt
				FROM lib_seat_zone z
				LEFT JOIN lib_seat s ON s.zone_id=z.zone_id
				LEFT JOIN lib_seat_booking b ON b.seat_id=s.seat_id AND b.booking_type=1 AND b.use_date >= CURDATE() - INTERVAL ? DAY
				GROUP BY z.zone_id
				""", days, days));
	}

	@GetMapping("/stat/reader")
	public ApiResponse<List<Map<String, Object>>> statReader() {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT r.reader_id, MAX(IFNULL(r.student_id, r.emp_id)) AS sid, MAX(r.type_id) AS type_id,
				       COUNT(b.borrow_id) borrow_cnt,
				       CASE WHEN COUNT(b.borrow_id) >= 8 THEN 1 WHEN COUNT(b.borrow_id) >= 4 THEN 2
				            WHEN COUNT(b.borrow_id) >= 1 THEN 3 ELSE 4 END AS active_level,
				       IFNULL((SELECT SUBSTRING(k2.class_no,1,2) FROM lib_borrow b2
				               JOIN lib_book_item i2 ON i2.barcode=b2.barcode
				               JOIN lib_book k2 ON k2.isbn=i2.isbn
				               WHERE b2.reader_id=r.reader_id GROUP BY SUBSTRING(k2.class_no,1,2)
				               ORDER BY COUNT(*) DESC LIMIT 1), '-') AS pref_category
				FROM lib_reader r LEFT JOIN lib_borrow b ON b.reader_id=r.reader_id
				GROUP BY r.reader_id ORDER BY borrow_cnt DESC LIMIT 50
				"""));
	}

	// ---------- 报表导出 ----------
	@GetMapping("/report/export")
	public ResponseEntity<ByteArrayResource> export(@RequestParam String type,
			@RequestParam(defaultValue = "csv") String format,
			@RequestParam(required = false) String month, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "report.export");
		if ("audit".equals(type)) reports.validateMonth(month);
		byte[] out = reports.render(type, month, format);
		String bb = SeqUtil.no(jdbc, "lib_report_export", "report_no", "BB");
		String dc = SeqUtil.no(jdbc, "lib_report_export", "export_no", "DC");
		jdbc.update("INSERT INTO lib_report_export(report_no, export_no, report_type, stat_period, export_time, operator, file_path) VALUES (?,?,?,?,NOW(),?,?)",
				bb, dc, type, "audit".equals(type) ? month : LocalDate.now().toString(), cu.userId(), "download:" + type + ":" + format);
		logs.write(cu, 4, bb, true, req.getRemoteAddr());
		String contentType = switch (format) {
			case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
			case "pdf" -> "application/pdf";
			default -> "text/csv;charset=UTF-8";
		};
		String filename = type + "-report" + (month != null ? "-" + month : "") + "." + format;
		return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,
				"attachment; filename=" + filename)
				.contentType(MediaType.parseMediaType(contentType))
				.body(new ByteArrayResource(out));
	}

	@GetMapping("/report/audit")
	public ApiResponse<Map<String, Object>> audit(@RequestParam String month) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(reports.audit(month));
	}

	// ---------- 角色权限 ----------
	@GetMapping("/perms")
	public ApiResponse<List<Map<String, Object>>> permsList() {
		Authz.require("admin");
		return ApiResponse.ok(jdbc.queryForList("SELECT perm_key, perm_name, enabled FROM lib_role_perm WHERE role='staff' ORDER BY perm_key"));
	}

	@PutMapping("/perms/{key}")
	public ApiResponse<String> permToggle(@PathVariable String key, @RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("admin");
		if (!(body.get("enabled") instanceof Number n) || (n.intValue() != 0 && n.intValue() != 1))
			throw new ApiException(400, "enabled 须为 0 或 1");
		int updated = jdbc.update("UPDATE lib_role_perm SET enabled=? WHERE role='staff' AND perm_key=?", n.intValue(), key);
		if (updated == 0) throw new ApiException(404, "权限项不存在");
		logs.write(cu, 2, key, true, req.getRemoteAddr());
		return ApiResponse.ok("已更新");
	}

	@GetMapping("/report/records")
	public ApiResponse<List<Map<String, Object>>> exportRecords() {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("SELECT * FROM lib_report_export ORDER BY export_time DESC LIMIT 100"));
	}

	// ---------- 日志 ----------
	@GetMapping("/logs")
	public ApiResponse<List<Map<String, Object>>> logsList(@RequestParam(required = false) String account,
			@RequestParam(required = false) Integer type) {
		Authz.require("admin");
		java.util.ArrayList<Object> args = new java.util.ArrayList<>();
		String sql = "SELECT * FROM lib_op_log WHERE 1=1";
		if (account != null && !account.isBlank()) {
			sql += " AND op_account LIKE ?";
			args.add("%" + account + "%");
		}
		if (type != null) {
			sql += " AND op_type=?";
			args.add(type);
		}
		sql += " ORDER BY log_id DESC LIMIT 200";
		return ApiResponse.ok(jdbc.queryForList(sql, args.toArray()));
	}
}
