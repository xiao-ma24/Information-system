package cn.ustb.lib.controller;

import cn.ustb.lib.common.*;
import cn.ustb.lib.service.CircService;
import cn.ustb.lib.service.ReservationHoldService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/circ")
public class CircController {

	private final CircService circ;
	private final JdbcTemplate jdbc;
	private final ReservationHoldService holds;

	public CircController(CircService circ, JdbcTemplate jdbc, ReservationHoldService holds) {
		this.circ = circ;
		this.jdbc = jdbc;
		this.holds = holds;
	}

	@PostMapping("/borrow")
	public ApiResponse<Map<String, String>> borrow(@RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader", "staff", "admin");
		Long bookId = holds.bookForBarcode(String.valueOf(body.get("barcode")));
		if (bookId != null) holds.expireForBook(bookId);
		Long readerId = null;
		if (body.get("readerBusinessId") != null) {
			readerId = circ.readerId(String.valueOf(body.get("readerBusinessId")).trim());
		} else if (body.get("readerId") instanceof Number id) {
			readerId = id.longValue();
		} else if (body.get("readerId") != null) {
			throw new ApiException(400, "读者编号格式不正确");
		}
		String no = circ.borrow(cu, String.valueOf(body.get("barcode")),
				readerId,
				req.getRemoteAddr());
		return ApiResponse.ok(Map.of("borrowNo", no));
	}

	@PostMapping("/return")
	public ApiResponse<Map<String, String>> giveBack(@RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader", "staff", "admin");
		String fineNo = circ.giveBack(cu, body.get("barcode"), req.getRemoteAddr());
		return ApiResponse.ok(Map.of("fineNo", fineNo == null ? "" : fineNo));
	}

	@PostMapping("/renew/{borrowId}")
	public ApiResponse<String> renew(@PathVariable long borrowId, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader", "staff", "admin");
		return ApiResponse.ok(circ.renew(cu, borrowId, req.getRemoteAddr()));
	}

	@PostMapping("/reserve")
	public ApiResponse<Map<String, String>> reserve(@RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader");
		holds.expireForBook(((Number) body.get("bookId")).longValue());
		String no = circ.reserve(cu, ((Number) body.get("bookId")).longValue(), req.getRemoteAddr());
		return ApiResponse.ok(Map.of("reserveNo", no));
	}

	@PostMapping("/reserve/{id}/cancel")
	public ApiResponse<String> cancel(@PathVariable long id, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(circ.cancelReserve(cu, id, req.getRemoteAddr()));
	}

	@GetMapping("/my-borrows")
	public ApiResponse<List<Map<String, Object>>> myBorrows() {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT b.*, CASE WHEN b.borrow_status=0 AND b.due_date<CURDATE() THEN 2 ELSE b.borrow_status END AS display_status, i.call_no, bk.reader_title
				FROM lib_borrow b
				JOIN lib_book_item i ON i.barcode=b.barcode
				JOIN lib_book bk ON bk.isbn=i.isbn
				WHERE b.reader_id=(SELECT reader_id FROM lib_reader WHERE student_id=? OR emp_id=?)
				ORDER BY b.borrow_status IN (0,2) DESC, b.borrow_date DESC
				""", cu.businessId(), cu.businessId()));
	}

	@GetMapping("/my-reserves")
	public ApiResponse<List<Map<String, Object>>> myReserves() {
		CurrentUser cu = Authz.require("reader");
		holds.requireSchema();
		var books = jdbc.queryForList("SELECT DISTINCT book_id FROM lib_reserve WHERE reader_id=(SELECT reader_id FROM lib_reader WHERE student_id=? OR emp_id=?) AND reserve_status=1 AND hold_barcode IS NOT NULL AND hold_until<=NOW()", Long.class, cu.businessId(), cu.businessId());
		for (Long bookId : books) holds.expireForBook(bookId);
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT r.*, bk.reader_title FROM lib_reserve r
				JOIN lib_book bk ON bk.book_id=r.book_id
				WHERE r.reader_id=(SELECT reader_id FROM lib_reader WHERE student_id=? OR emp_id=?)
				ORDER BY r.reserve_date DESC
				""", cu.businessId(), cu.businessId()));
	}

	@GetMapping("/borrows")
	public ApiResponse<List<Map<String, Object>>> allBorrows(@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "active") String scope) {
		Authz.require("staff", "admin");
		String sql = """
				SELECT b.*, CASE WHEN b.borrow_status=0 AND b.due_date<CURDATE() THEN 2 ELSE b.borrow_status END AS display_status, r.student_id, r.emp_id, bk.reader_title
				FROM lib_borrow b
				JOIN lib_reader r ON r.reader_id=b.reader_id
				JOIN lib_book_item i ON i.barcode=b.barcode
				JOIN lib_book bk ON bk.isbn=i.isbn
				WHERE (?='all' OR b.borrow_status IN (0,2))
				  AND (?='' OR b.borrow_no LIKE ? OR r.student_id LIKE ? OR r.emp_id LIKE ? OR bk.reader_title LIKE ?)
				ORDER BY b.borrow_date DESC LIMIT 200
				""";
		String like = "%" + (q == null ? "" : q.trim()) + "%";
		return ApiResponse.ok(jdbc.queryForList(sql, scope, q == null ? "" : like, like, like, like, like));
	}

	@GetMapping("/readers/lookup")
	public ApiResponse<Map<String, Object>> lookup(@RequestParam String id) {
		Authz.require("staff", "admin");
		List<Map<String, Object>> rows = jdbc.queryForList("""
				SELECT r.*, (SELECT COUNT(*) FROM lib_borrow b WHERE b.reader_id=r.reader_id AND b.borrow_status IN (0,2)) AS active_cnt,
				       (SELECT COUNT(*) FROM lib_fine f WHERE f.reader_id=r.reader_id AND f.pay_status=0) AS unpaid_cnt
				FROM lib_reader r WHERE r.student_id=? OR r.emp_id=?
				""", id, id);
		if (rows.isEmpty()) {
			throw new ApiException(404, "读者不存在");
		}
		return ApiResponse.ok(rows.get(0));
	}
}
