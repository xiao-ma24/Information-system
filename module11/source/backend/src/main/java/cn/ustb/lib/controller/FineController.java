package cn.ustb.lib.controller;

import cn.ustb.lib.common.*;
import cn.ustb.lib.service.PermService;
import cn.ustb.lib.service.CircService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/fine")
public class FineController {

	private final JdbcTemplate jdbc;
	private final LogService logs;
	private final PermService perms;
	private final CircService circ;

	public FineController(JdbcTemplate jdbc, LogService logs, PermService perms, CircService circ) {
		this.jdbc = jdbc;
		this.logs = logs;
		this.perms = perms;
		this.circ = circ;
	}

	public record FineRegistration(Long borrowId, Integer type, BigDecimal amount) {}

	@PostMapping
	public ApiResponse<Map<String, String>> register(@RequestBody FineRegistration body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "fine.pay");
		if (body.borrowId() == null || body.type() == null) throw new ApiException(400, "请选择借阅记录和罚款类型");
		return ApiResponse.ok(Map.of("fineNo", circ.registerFine(cu, body.borrowId(), body.type(), body.amount(), req.getRemoteAddr())));
	}

	@GetMapping("/my")
	public ApiResponse<List<Map<String, Object>>> my() {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT f.*, bk.reader_title FROM lib_fine f
				LEFT JOIN lib_borrow b ON b.borrow_id=f.borrow_id
				LEFT JOIN lib_book_item i ON i.barcode=b.barcode
				LEFT JOIN lib_book bk ON bk.isbn=i.isbn
				WHERE f.reader_id=(SELECT reader_id FROM lib_reader WHERE student_id=? OR emp_id=?)
				ORDER BY f.pay_status, f.fine_id DESC
				""", cu.businessId(), cu.businessId()));
	}

	@GetMapping
	public ApiResponse<List<Map<String, Object>>> all(@RequestParam(defaultValue = "unpaid") String scope) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT f.*, r.student_id, r.emp_id FROM lib_fine f
				JOIN lib_reader r ON r.reader_id=f.reader_id
				WHERE (?='all' OR f.pay_status=0) ORDER BY f.fine_id DESC LIMIT 200
				""", scope));
	}

	@PostMapping("/{id}/pay")
	public ApiResponse<String> pay(@PathVariable long id, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "fine.pay");
		int n = jdbc.update("UPDATE lib_fine SET pay_status=1, pay_time=NOW(), update_by=? WHERE fine_id=? AND pay_status=0", cu.userId(), id);
		if (n == 0) {
			throw new ApiException(400, "记录不存在或已缴费");
		}
		logs.write(cu, 2, String.valueOf(id), true, req.getRemoteAddr());
		return ApiResponse.ok("已缴纳");
	}

	@PostMapping("/{id}/waive")
	public ApiResponse<String> waive(@PathVariable long id, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "fine.waive");
		int n = jdbc.update("UPDATE lib_fine SET pay_status=2, update_by=? WHERE fine_id=? AND pay_status=0", cu.userId(), id);
		if (n == 0) {
			throw new ApiException(400, "记录不存在或已处理");
		}
		logs.write(cu, 2, String.valueOf(id), true, req.getRemoteAddr());
		return ApiResponse.ok("已减免");
	}

}
