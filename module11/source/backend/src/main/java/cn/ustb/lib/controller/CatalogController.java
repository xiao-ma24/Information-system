package cn.ustb.lib.controller;

import cn.ustb.lib.common.*;
import cn.ustb.lib.service.PermService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

	private final JdbcTemplate jdbc;
	private final LogService logs;
	private final PermService perms;

	public CatalogController(JdbcTemplate jdbc, LogService logs, PermService perms) {
		this.jdbc = jdbc;
		this.logs = logs;
		this.perms = perms;
	}

	@GetMapping("/search")
	public ApiResponse<List<Map<String, Object>>> search(@RequestParam(required = false) String q,
			@RequestParam(required = false) String classNo,
			@RequestParam(required = false) String status) {
		StringBuilder sql = new StringBuilder("""
				SELECT b.book_id, b.isbn, b.reader_title, b.author, b.publisher, b.class_no, b.subject,
				       COALESCE(SUM(i.book_status='0'), 0) AS available_cnt, COUNT(i.barcode) AS total_cnt
				FROM lib_book b LEFT JOIN lib_book_item i ON i.isbn=b.isbn
				WHERE 1=1
				""");
		java.util.ArrayList<Object> args = new java.util.ArrayList<>();
		if (q != null && !q.isBlank()) {
			sql.append(" AND (b.reader_title LIKE ? OR b.author LIKE ? OR b.isbn LIKE ?)");
			String like = "%" + q.trim() + "%";
			args.addAll(List.of(like, like, like));
		}
		if (classNo != null && !classNo.isBlank()) {
			sql.append(" AND b.class_no LIKE ?");
			args.add(classNo.trim() + "%");
		}
		if (status != null && !status.isBlank()) {
			sql.append(" AND EXISTS (SELECT 1 FROM lib_book_item i2 WHERE i2.isbn=b.isbn AND i2.book_status=?)");
			args.add(status.trim());
		}
		sql.append(" GROUP BY b.book_id ORDER BY b.book_id DESC LIMIT 100");
		return ApiResponse.ok(jdbc.queryForList(sql.toString(), args.toArray()));
	}

	@GetMapping("/book/{bookId}")
	public ApiResponse<Map<String, Object>> detail(@PathVariable long bookId,
			@RequestAttribute(required = false) Object ignored) {
		Authz.require();
		var books = jdbc.queryForList("SELECT * FROM lib_book WHERE book_id=?", bookId);
		if (books.isEmpty()) throw new ApiException(404, "书目不存在");
		Map<String, Object> book = books.get(0);
		List<Map<String, Object>> items = jdbc.queryForList(
				"SELECT barcode, call_no, book_status, location_id FROM lib_book_item WHERE isbn=?",
				String.valueOf(book.get("isbn")));
		int typeId = typeIdOfCurrent();
		Map<String, Object> rule = typeId <= 0 ? Map.of() : jdbc.queryForMap(
				"SELECT max_borrow, loan_days, renew_limit, fine_rate FROM lib_borrow_rule WHERE reader_type=? AND enabled=1", typeId);
		return ApiResponse.ok(Map.of("book", book, "items", items, "rule", rule));
	}

	private int typeIdOfCurrent() {
		CurrentUser cu = SessionHolder.user();
		if (cu == null || !"reader".equals(cu.role())) {
			return -1;
		}
		List<Map<String, Object>> rows = jdbc.queryForList(
				"SELECT type_id FROM lib_reader WHERE student_id=? OR emp_id=?", cu.businessId(), cu.businessId());
		return rows.isEmpty() ? -1 : ((Number) rows.get(0).get("type_id")).intValue();
	}

	@GetMapping("/rule/{readerType}")
	public ApiResponse<Map<String, Object>> rule(@PathVariable int readerType) {
		Authz.require();
		return ApiResponse.ok(jdbc.queryForMap("SELECT * FROM lib_borrow_rule WHERE reader_type=?", readerType));
	}

	@GetMapping("/pending")
	public ApiResponse<List<Map<String, Object>>> pending() {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT b.book_id, b.isbn, b.reader_title, b.author, b.publisher, b.class_no, b.subject,
				       COUNT(i.barcode) AS total_cnt, SUM(i.book_status='5') AS pending_cnt
				FROM lib_book b JOIN lib_book_item i ON i.isbn=b.isbn
				WHERE i.book_status='5'
				GROUP BY b.book_id, b.isbn, b.reader_title, b.author, b.publisher, b.class_no, b.subject
				ORDER BY b.book_id DESC
				"""));
	}

	@PostMapping("/complete")
	@Transactional
	public ApiResponse<Map<String, Object>> complete(@RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "holdings.manage");
		long bookId;
		try {
			bookId = Long.parseLong(String.valueOf(body.getOrDefault("bookId", "")).trim());
		} catch (NumberFormatException e) {
			throw new ApiException(400, "书目编号无效");
		}
		String classNo = text(body.get("classNo"));
		String callNo = text(body.get("callNo"));
		if (classNo.isEmpty() || callNo.isEmpty()) throw new ApiException(400, "分类号和索书号不能为空");
		if (classNo.length() > 20 || callNo.length() > 50 || text(body.get("author")).length() > 100 || text(body.get("publisher")).length() > 100 || text(body.get("subject")).length() > 100)
			throw new ApiException(400, "编目信息过长");
		String isbn;
		var books = jdbc.queryForList("SELECT isbn, author, publisher FROM lib_book WHERE book_id=? FOR UPDATE", bookId);
		if (books.isEmpty()) throw new ApiException(404, "书目不存在");
		Map<String, Object> book = books.get(0);
		isbn = String.valueOf(book.get("isbn"));
		if (jdbc.queryForObject("SELECT COUNT(*) FROM lib_book_item WHERE isbn=? AND book_status='5'", Integer.class, isbn) == 0)
			throw new ApiException(400, "该书目没有待编目的馆藏");
		String existingAuthor = book.get("author") == null ? "" : String.valueOf(book.get("author")).trim();
		String existingPublisher = book.get("publisher") == null ? "" : String.valueOf(book.get("publisher")).trim();
		if ((text(body.get("author")).isEmpty() && existingAuthor.isEmpty())
				|| (text(body.get("publisher")).isEmpty() && existingPublisher.isEmpty()))
			throw new ApiException(400, "责任者、出版社不能为空，请先在馆藏维护中补齐");
		jdbc.update("UPDATE lib_book SET class_no=?, author=COALESCE(NULLIF(?,''),author), publisher=COALESCE(NULLIF(?,''),publisher), subject=COALESCE(NULLIF(?,''),subject) WHERE book_id=?",
				classNo, text(body.get("author")), text(body.get("publisher")), text(body.get("subject")), bookId);
		int changed = jdbc.update("UPDATE lib_book_item SET call_no=?, book_status='0' WHERE isbn=? AND book_status='5'", callNo, isbn);
		logs.write(cu, 1, "CAT-" + bookId, true, req.getRemoteAddr());
		return ApiResponse.ok(Map.of("bookId", bookId, "items", changed));
	}

	private String text(Object o) {
		return o == null ? "" : String.valueOf(o).trim();
	}

}
