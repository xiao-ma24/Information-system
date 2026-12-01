package cn.ustb.lib.controller;

import cn.ustb.lib.common.*;
import cn.ustb.lib.service.CircService;
import cn.ustb.lib.service.PermService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AcqController {

	private final JdbcTemplate jdbc;
	private final LogService logs;
	private final CircService circ;
	private final PermService perms;

	public AcqController(JdbcTemplate jdbc, LogService logs, CircService circ, PermService perms) {
		this.jdbc = jdbc;
		this.logs = logs;
		this.circ = circ;
		this.perms = perms;
	}

	// ---------- 荐购 ----------
	@PostMapping("/recommend")
	@Transactional
	public ApiResponse<String> submit(@RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader");
		if (!recommendSchema()) throw new ApiException(409, "荐购数据库尚未升级，请联系管理员执行荐购迁移脚本");
		String title = body.getOrDefault("title", "").trim();
		String isbn = body.getOrDefault("isbn", "").trim();
		String author = body.getOrDefault("author", "").trim();
		String publisher = body.getOrDefault("publisher", "").trim();
		String publishInfo = body.getOrDefault("publishInfo", "").trim();
		String reason = body.getOrDefault("reason", "").trim();
		if (title.isEmpty() || author.isEmpty() || publisher.isEmpty())
			throw new ApiException(400, "题名、责任者、出版信息不能为空");
		if (title.length() > 200 || isbn.length() > 20 || author.length() > 100
				|| publisher.length() > 100 || publishInfo.length() > 200 || reason.length() > 500)
			throw new ApiException(400, "输入内容过长，请检查");
		long readerId = circ.readerId(cu.businessId());

		// 荐购时先查重：馆藏已有则不允许重复荐购
		Integer holdings = jdbc.queryForObject("""
				SELECT COUNT(*) FROM lib_book b JOIN lib_book_item i ON i.isbn=b.isbn
				WHERE ((? <> '' AND b.isbn=?) OR TRIM(b.reader_title)=TRIM(?))
				AND i.book_status NOT IN ('3','4')
				""", Integer.class, isbn, isbn, title);
		if (holdings != null && holdings > 0)
			throw new ApiException(400, "馆藏已有相同 ISBN 或书名，请直接借阅或预约");

		// 同一读者同一本书只允许一条待审记录
		Integer pending = jdbc.queryForObject("""
				SELECT COUNT(*) FROM lib_recommend
				WHERE reader_id=? AND rec_status=0
				AND ((? <> '' AND isbn=?) OR TRIM(reader_title)=TRIM(?))
				""", Integer.class, readerId, isbn, isbn, title);
		if (pending != null && pending > 0)
			throw new ApiException(400, "您已提交过相同待审荐购，请勿重复提交");

		String no = SeqUtil.no(jdbc, "lib_recommend", "rec_no", "JG");
		jdbc.update("INSERT INTO lib_recommend(rec_no, reader_id, isbn, reader_title, author, publisher, publish_info, reason, rec_status, rec_date, create_by) VALUES (?,?,?,?,?,?,?,?,0,NOW(),?)",
				no, readerId, isbn, title, author, publisher, publishInfo, reason, cu.userId());
		logs.write(cu, 1, no, true, req.getRemoteAddr());
		return ApiResponse.ok(no);
	}

@GetMapping("/recommend/my")
	public ApiResponse<List<Map<String, Object>>> myRec() {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT * FROM lib_recommend WHERE reader_id=(SELECT reader_id FROM lib_reader WHERE student_id=? OR emp_id=?)
				ORDER BY rec_date DESC
				""", cu.businessId(), cu.businessId()));
	}

	@GetMapping("/recommend")
	public ApiResponse<List<Map<String, Object>>> pendingRec(@RequestParam(defaultValue = "pending") String scope) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT r.*, rd.student_id, rd.emp_id FROM lib_recommend r JOIN lib_reader rd ON rd.reader_id=r.reader_id
				WHERE (?='all' OR r.rec_status=0) ORDER BY r.rec_date DESC LIMIT 200
				""", scope));
	}

	@PostMapping("/recommend/{id}/review")
	@Transactional
	public ApiResponse<String> reviewRec(@PathVariable long id, @RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "rec.review");
		if (!(body.get("accept") instanceof Boolean)) throw new ApiException(400, "请选择审核结论");
		String note = body.get("note") == null ? "" : String.valueOf(body.get("note")).trim();
		if (note.length() > 200) throw new ApiException(400, "审核意见不能超过200字");
		var rows = jdbc.queryForList("SELECT * FROM lib_recommend WHERE rec_id=? AND rec_status=0 FOR UPDATE", id);
		if (rows.isEmpty()) {
			throw new ApiException(400, "无待审荐购");
		}
		var rec = rows.get(0);
		boolean accept = Boolean.TRUE.equals(body.get("accept"));
		if (accept) {
			String isbn = rec.get("isbn") == null ? "" : String.valueOf(rec.get("isbn")).trim();
			Integer duplicates = jdbc.queryForObject("""
					SELECT COUNT(*) FROM lib_book b JOIN lib_book_item i ON i.isbn=b.isbn
					WHERE ((? <> '' AND b.isbn=?) OR TRIM(b.reader_title)=TRIM(?))
					AND i.book_status NOT IN ('3','4')
					""", Integer.class, isbn, isbn, rec.get("reader_title"));
			if (duplicates != null && duplicates > 0) throw new ApiException(400, "馆藏中已有相同ISBN或书名，请核对后处理");
		}
		jdbc.update("UPDATE lib_recommend SET rec_status=?, reviewer=?, review_date=NOW(), update_by=? WHERE rec_id=?",
				accept ? 1 : 2, cu.userId(), cu.userId(), id);
		circ.msg(((Number) rec.get("reader_id")).longValue(), 3,
				"您的荐购《" + rec.get("reader_title") + "》" + (accept ? "已被采纳，等待采购处理" : "未被采纳")
						+ (note.isEmpty() ? "" : "。审核意见：" + note));
		logs.write(cu, 2, String.valueOf(id), true, req.getRemoteAddr());
		return ApiResponse.ok(accept ? "已采纳" : "未采纳");
	}

	// ---------- 采购与验收 ----------
	@GetMapping("/purchase/capabilities")
	public ApiResponse<Map<String, Boolean>> purchaseCapabilities() {
		Authz.require("staff", "admin");
		return ApiResponse.ok(Map.of("batchReceiving", batchSchema()));
	}

	private boolean batchSchema() {
		Integer columns = jdbc.queryForObject("""
				SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE()
				AND table_name='lib_purchase_order' AND column_name IN ('order_isbn','order_title','planned_copies','order_author','order_publisher','order_publish_info')
				""", Integer.class);
		Integer tables = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='lib_checkin_diff'", Integer.class);
		return columns != null && columns == 6 && tables != null && tables == 1 && recommendSchema();
	}

	private boolean recommendSchema() {
		Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='lib_recommend' AND column_name IN ('author','publisher','publish_info')", Integer.class);
		return count != null && count == 3;
	}

	@GetMapping("/purchase/orders")
	public ApiResponse<List<Map<String, Object>>> orders() {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT o.*, (SELECT COUNT(*) FROM lib_checkin c WHERE c.order_no=o.order_no) AS checkin_cnt,
				       (SELECT COALESCE(SUM(c.copies),0) FROM lib_checkin c WHERE c.order_no=o.order_no AND c.result=1) AS received_copies
				FROM lib_purchase_order o ORDER BY o.order_date DESC
				"""));
	}

	@GetMapping("/recommend/lookup")
	public ApiResponse<Map<String, Object>> lookup(@RequestParam(required = false) String isbn,
			@RequestParam(required = false) String title) {
		Authz.require("staff", "admin");
		if (!recommendSchema()) throw new ApiException(409, "荐购数据库尚未升级，请联系管理员执行荐购迁移脚本");
		String i = isbn == null ? "" : isbn.trim();
		String t = title == null ? "" : title.trim();
		var rows = jdbc.queryForList("""
				SELECT rec_no, isbn, reader_title, author, publisher, publish_info, rec_date
				FROM lib_recommend
				WHERE rec_status=1 AND ((? <> '' AND isbn=?) OR TRIM(reader_title)=TRIM(?))
				ORDER BY rec_date DESC, rec_id DESC LIMIT 1
				""", i, i, t);
		return ApiResponse.ok(rows.isEmpty() ? Map.of() : rows.get(0));
	}

	@PostMapping("/purchase/orders")
	@Transactional
	public ApiResponse<String> createOrder(@RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "purchase.manage");
		if (!batchSchema()) throw new ApiException(409, "采购数据库尚未升级，请联系管理员执行采购及荐购迁移脚本");
		String supplier = requiredText(body, "supplierId", "供应商编号", 40);
		String orderIsbn = requiredText(body, "isbn", "ISBN", 20);
		String orderTitle = requiredText(body, "title", "书名", 200);
		String author = body.get("author") == null ? "" : String.valueOf(body.get("author")).trim();
		String publisher = body.get("publisher") == null ? "" : String.valueOf(body.get("publisher")).trim();
		String publishInfo = body.get("publishInfo") == null ? "" : String.valueOf(body.get("publishInfo")).trim();

		// 采购时没填作者/出版社，就从已采纳的荐购里带过来
		if (author.isEmpty() || publisher.isEmpty()) {
			var rec = jdbc.queryForList("""
					SELECT author, publisher, publish_info FROM lib_recommend
					WHERE rec_status=1 AND ((? <> '' AND isbn=?) OR TRIM(reader_title)=TRIM(?))
					ORDER BY rec_date DESC, rec_id DESC LIMIT 1
					""", orderIsbn, orderIsbn, orderTitle);
			if (!rec.isEmpty()) {
				if (author.isEmpty() && rec.get(0).get("author") != null) author = String.valueOf(rec.get(0).get("author"));
				if (publisher.isEmpty() && rec.get(0).get("publisher") != null) publisher = String.valueOf(rec.get(0).get("publisher"));
				if (publishInfo.isEmpty() && rec.get(0).get("publish_info") != null) publishInfo = String.valueOf(rec.get(0).get("publish_info"));
			}
		}
		if (author.isEmpty() || publisher.isEmpty())
			throw new ApiException(400, "责任者、出版社不能为空，请填写或先从荐购带出");
		if (author.length() > 100 || publisher.length() > 100 || publishInfo.length() > 200)
			throw new ApiException(400, "责任者或出版信息过长");

		if (!(body.get("plannedCopies") instanceof Number planned) || planned.doubleValue() != planned.intValue() || planned.intValue() < 1 || planned.intValue() > 999)
			throw new ApiException(400, "订购册数须为1至999的整数");
		LocalDate date;
		BigDecimal amount;
		try {
			date = LocalDate.parse(requiredText(body, "orderDate", "下单日期", 10));
			amount = new BigDecimal(requiredText(body, "amount", "订单金额", 20));
		} catch (java.time.DateTimeException | NumberFormatException ex) {
			throw new ApiException(400, "日期或金额格式不正确");
		}
		if (amount.signum() < 0 || amount.scale() > 2 || amount.precision() > 18)
			throw new ApiException(400, "订单金额须为非负数，最多两位小数");
		String no = SeqUtil.no(jdbc, "lib_purchase_order", "order_no", "CG");
		jdbc.update("INSERT INTO lib_purchase_order(order_no, supplier_id, order_date, order_amount, order_status, create_by, order_isbn, order_title, order_author, order_publisher, order_publish_info, planned_copies) VALUES (?,?,?,?,0,?,?,?,?,?,?,?)",
				no, supplier, java.sql.Date.valueOf(date), amount, cu.userId(), orderIsbn, orderTitle,
				author, publisher, publishInfo, planned.intValue());
		logs.write(cu, 1, no, true, req.getRemoteAddr());
		return ApiResponse.ok(no);
	}

@PostMapping("/purchase/checkin")
	@Transactional
	public ApiResponse<Map<String, Object>> checkin(@RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "purchase.manage");
		String orderNo = requiredText(body, "orderNo", "订单号", 50);
		String isbn = requiredText(body, "isbn", "ISBN", 20);
		String title = requiredText(body, "title", "书名", 200);
		if (!(body.get("qty") instanceof Number quantity) || quantity.doubleValue() != quantity.intValue() || quantity.intValue() < 1 || quantity.intValue() > 10)
			throw new ApiException(400, "验收数量须为1至10的整数");
		int qty = quantity.intValue();
		boolean batch = batchSchema();
		if (!batch) throw new ApiException(409, "采购数据库尚未升级，请联系管理员执行采购及荐购迁移脚本");
		var order = jdbc.queryForList("SELECT order_status" + (batch ? ", order_isbn, order_title, order_author, order_publisher, order_publish_info, planned_copies" : "")
				+ " FROM lib_purchase_order WHERE order_no=? AND is_deleted=0 FOR UPDATE", orderNo);
		if (order.isEmpty()) throw new ApiException(404, "采购订单不存在");
		var orderRow = order.get(0);
		if (((Number) orderRow.get("order_status")).intValue() == 2) throw new ApiException(400, "该订单已完成验收");

		Object orderIsbn = batch ? orderRow.get("order_isbn") : null;
		Object orderTitle = batch ? orderRow.get("order_title") : null;
		String orderAuthor = batch && orderRow.get("order_author") != null ? String.valueOf(orderRow.get("order_author")) : "";
		String orderPublisher = batch && orderRow.get("order_publisher") != null ? String.valueOf(orderRow.get("order_publisher")) : "";
		Number planned = batch ? (Number) orderRow.get("planned_copies") : null;
		int received = jdbc.queryForObject("SELECT COALESCE(SUM(copies),0) FROM lib_checkin WHERE order_no=? AND result=1", Integer.class, orderNo);

		// 书不对：生成差异单，不生成验收单，不上架
		if (batch && orderIsbn != null && !isbn.equals(String.valueOf(orderIsbn).trim())) {
			return diff(cu, req, orderNo, isbn, String.valueOf(orderIsbn), title,
					orderTitle == null ? null : String.valueOf(orderTitle), qty, "01", "ISBN与订单不一致");
		}
		if (batch && orderTitle != null && !title.equals(String.valueOf(orderTitle).trim())) {
			return diff(cu, req, orderNo, isbn, String.valueOf(orderIsbn), title,
					String.valueOf(orderTitle), qty, "02", "书名与订单不一致");
		}
		if (planned != null && qty > planned.intValue() - received) {
			return diff(cu, req, orderNo, isbn, String.valueOf(orderIsbn), title,
					orderTitle == null ? null : String.valueOf(orderTitle), qty, "03", "本次册数超过订单未到册数");
		}

		// 合格：生成验收单 + 馆藏条码，上架
		String checkinNo = SeqUtil.no(jdbc, "lib_checkin", "checkin_no", "YS");
		jdbc.update("INSERT IGNORE INTO lib_book(isbn, reader_title, author, publisher, class_no, subject) VALUES (?,?,?,?,'','')",
				isbn, title, orderAuthor, orderPublisher);
		for (int i = 0; i < qty; i++) {
			String barcode = "21108002814" + String.format("%03d", nextItemSeq());
			jdbc.update("INSERT INTO lib_book_item(barcode, book_status, call_no, isbn, location_id) VALUES (?, '5', '', ?, ?)",
					barcode, isbn, body.getOrDefault("locationId", "RM3F-A"));
		}
		jdbc.update("INSERT INTO lib_checkin(checkin_no, order_no, checkin_date, copies, result, create_by) VALUES (?,?,?,?,1,?)",
				checkinNo, orderNo, java.sql.Date.valueOf(LocalDate.now()), qty, cu.userId());
		int orderStatus = planned == null || received + qty == planned.intValue() ? 2 : 1;
		jdbc.update("UPDATE lib_purchase_order SET order_status=? WHERE order_no=?", orderStatus, orderNo);
		logs.write(cu, 1, checkinNo, true, req.getRemoteAddr());
		return ApiResponse.ok(Map.of("result", "OK", "checkinNo", checkinNo, "copies", qty));
	}

	private ApiResponse<Map<String, Object>> diff(CurrentUser cu, HttpServletRequest req, String orderNo,
			String isbn, String orderIsbn, String title, String orderTitle, int qty, String type, String reason) {
		String diffNo = SeqUtil.no(jdbc, "lib_checkin_diff", "diff_no", "CY");
		jdbc.update("INSERT INTO lib_checkin_diff(diff_no, order_no, isbn, order_isbn, title, order_title, qty, diff_type, remark, create_by) VALUES (?,?,?,?,?,?,?,?,?,?)",
				diffNo, orderNo, isbn, orderIsbn, title, orderTitle, qty, type, reason, cu.userId());
		logs.write(cu, 1, diffNo, false, req.getRemoteAddr());
		return ApiResponse.ok(Map.of("result", "DIFF", "diffNo", diffNo, "reason", reason));
	}

	@GetMapping("/purchase/diffs")
	public ApiResponse<List<Map<String, Object>>> diffs() {
		Authz.require("staff", "admin");
		if (!batchSchema()) throw new ApiException(409, "采购数据库尚未升级，请联系管理员执行采购及荐购迁移脚本");
		return ApiResponse.ok(jdbc.queryForList("SELECT * FROM lib_checkin_diff ORDER BY create_time DESC, diff_no DESC LIMIT 200"));
	}

@GetMapping("/purchase/orders/{orderNo}/checkins")
	public ApiResponse<List<Map<String, Object>>> checkins(@PathVariable String orderNo) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("SELECT checkin_no, checkin_date, copies, result, create_by FROM lib_checkin WHERE order_no=? ORDER BY create_time DESC, checkin_no DESC", orderNo));
	}

	private int nextItemSeq() {
		Integer max = jdbc.queryForObject("SELECT IFNULL(MAX(CAST(RIGHT(barcode,3) AS UNSIGNED)),0) FROM lib_book_item", Integer.class);
		if (max != null && max >= 999) throw new ApiException(400, "当前条码号段已用完，请联系管理员");
		return (max == null ? 0 : max) + 1;
	}

	private String requiredText(Map<String, Object> body, String key, String label, int limit) {
		Object value = body.get(key);
		String text = value == null ? "" : String.valueOf(value).trim();
		if (text.isEmpty() || text.length() > limit) throw new ApiException(400, label + "不能为空且不能超过" + limit + "个字符");
		return text;
	}

	// ---------- 消息 ----------
	@GetMapping("/message/my")
	public ApiResponse<List<Map<String, Object>>> myMsg() {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT * FROM lib_message WHERE reader_id=(SELECT reader_id FROM lib_reader WHERE student_id=? OR emp_id=?)
				ORDER BY read_status, send_time DESC LIMIT 100
				""", cu.businessId(), cu.businessId()));
	}

	@PostMapping("/message/{id}/read")
	public ApiResponse<String> readMsg(@PathVariable long id) {
		CurrentUser cu = Authz.require("reader");
		jdbc.update("UPDATE lib_message SET read_status=1 WHERE msg_id=? AND reader_id=(SELECT reader_id FROM lib_reader WHERE student_id=? OR emp_id=?)",
				id, cu.businessId(), cu.businessId());
		return ApiResponse.ok("ok");
	}
}
