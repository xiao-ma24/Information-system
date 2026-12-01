package cn.ustb.lib.controller;

import cn.ustb.lib.common.*;
import cn.ustb.lib.service.PermService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/holdings")
public class HoldingsController {

	private final JdbcTemplate jdbc;
	private final LogService logs;
	private final PermService perms;

	public HoldingsController(JdbcTemplate jdbc, LogService logs, PermService perms) {
		this.jdbc = jdbc;
		this.logs = logs;
		this.perms = perms;
	}

	@GetMapping
	public ApiResponse<List<Map<String, Object>>> items(@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "") String location) {
		Authz.require("staff", "admin");
		String like = "%" + q.trim() + "%";
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT i.barcode, i.book_status, i.call_no, i.isbn, i.location_id,
				       b.reader_title, b.author, b.publisher, b.class_no,
				       (SELECT COUNT(*) FROM lib_borrow bo WHERE bo.barcode=i.barcode AND bo.borrow_status IN (0,2)) AS active_borrow
				FROM lib_book_item i LEFT JOIN lib_book b ON b.isbn=i.isbn
				WHERE (?='' OR i.barcode LIKE ? OR i.isbn LIKE ? OR b.reader_title LIKE ?)
				  AND (?='' OR i.book_status=?) AND (?='' OR i.location_id=?)
				ORDER BY i.barcode LIMIT 300
				""", q.trim(), like, like, like, status.trim(), status.trim(), location.trim(), location.trim()));
	}

	@GetMapping("/books")
	public ApiResponse<List<Map<String, Object>>> books(@RequestParam(defaultValue = "") String q) {
		Authz.require("staff", "admin");
		String like = "%" + q.trim() + "%";
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT book_id, isbn, reader_title, author, publisher, class_no, subject,
				       (SELECT COUNT(*) FROM lib_book_item i WHERE i.isbn=b.isbn) AS copies
				FROM lib_book b WHERE ?='' OR isbn LIKE ? OR reader_title LIKE ?
				ORDER BY book_id DESC LIMIT 200
				""", q.trim(), like, like));
	}

	@PutMapping("/book/{isbn}")
	@Transactional
	public ApiResponse<String> editBook(@PathVariable String isbn, @RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "holdings.manage");
		String title = text(body, "title", 200, true);
		String author = text(body, "author", 100, false);
		String publisher = text(body, "publisher", 100, false);
		String classNo = text(body, "classNo", 20, false);
		String subject = text(body, "subject", 100, false);
		int n = jdbc.update("UPDATE lib_book SET reader_title=?, author=?, publisher=?, class_no=?, subject=?, update_by=? WHERE isbn=?",
				title, author, publisher, classNo.isEmpty() ? "Z" : classNo, subject, cu.userId(), isbn);
		if (n == 0) throw new ApiException(404, "书目不存在");
		logs.write(cu, 2, isbn, true, req.getRemoteAddr());
		return ApiResponse.ok("书目已更新");
	}

	@PutMapping("/{barcode}/location")
	@Transactional
	public ApiResponse<String> transfer(@PathVariable String barcode, @RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "holdings.manage");
		String location = body.getOrDefault("locationId", "").trim();
		if (location.isEmpty() || location.length() > 12) throw new ApiException(400, "馆藏地编号不能为空且不超过12个字符");
		var item = lockItem(barcode);
		String status = String.valueOf(item.get("book_status"));
		if ("1".equals(status) || "2".equals(status)) throw new ApiException(400, "借出或预约中的副本不可调拨");
		if ("4".equals(status)) throw new ApiException(400, "已剔旧副本不可调拨");
		if (activeBorrow(barcode) > 0) throw new ApiException(400, "该副本存在在借记录，先办理归还");
		jdbc.update("UPDATE lib_book_item SET location_id=? WHERE barcode=?", location, barcode);
		logs.write(cu, 2, barcode, true, req.getRemoteAddr());
		return ApiResponse.ok("调拨完成");
	}

	// 0在架 3遗失 4剔旧 5加工中；4为终态，1/2须先归还或取消预约
	private static final Map<String, Set<String>> TRANSITIONS = Map.of(
			"0", Set.of("3", "4", "5"),
			"3", Set.of("0", "4"),
			"5", Set.of("0", "3", "4"));

	@PutMapping("/{barcode}/status")
	@Transactional
	public ApiResponse<String> changeStatus(@PathVariable String barcode, @RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "holdings.manage");
		String target = String.valueOf(body.getOrDefault("status", "")).trim();
		if (!Set.of("0", "3", "4", "5").contains(target)) throw new ApiException(400, "目标状态无效");
		var item = lockItem(barcode);
		String current = String.valueOf(item.get("book_status"));
		if ("1".equals(current) || "2".equals(current)) throw new ApiException(400, "借出或预约中的副本不可变更状态");
		if (!TRANSITIONS.getOrDefault(current, Set.of()).contains(target))
			throw new ApiException(400, "当前状态不允许该变更");
		if (activeBorrow(barcode) > 0) throw new ApiException(400, "该副本存在在借记录，先办理归还");
		jdbc.update("UPDATE lib_book_item SET book_status=? WHERE barcode=?", target, barcode);
		logs.write(cu, 2, barcode, true, req.getRemoteAddr());
		return ApiResponse.ok("状态已更新");
	}

	private Map<String, Object> lockItem(String barcode) {
		var rows = jdbc.queryForList("SELECT barcode, book_status FROM lib_book_item WHERE barcode=? FOR UPDATE", barcode);
		if (rows.isEmpty()) throw new ApiException(404, "条码不存在");
		return rows.get(0);
	}

	private int activeBorrow(String barcode) {
		Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM lib_borrow WHERE barcode=? AND borrow_status IN (0,2)", Integer.class, barcode);
		return n == null ? 0 : n;
	}

	private String text(Map<String, String> body, String key, int limit, boolean required) {
		String value = body.getOrDefault(key, "").trim();
		if (value.length() > limit || (required && value.isEmpty()))
			throw new ApiException(400, "字段 " + key + " 为空或超过" + limit + "个字符");
		return value;
	}
}
