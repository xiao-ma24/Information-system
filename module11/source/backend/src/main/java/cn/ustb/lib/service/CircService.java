package cn.ustb.lib.service;

import cn.ustb.lib.common.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class CircService {
	private static final Logger log = LoggerFactory.getLogger(CircService.class);
	@Value("${app.circulation.overdue-fine-cap:20}")
	private BigDecimal overdueFineCap;

	private final JdbcTemplate jdbc;
	private final LogService logs;
	private final ReservationHoldService holds;

	public CircService(JdbcTemplate jdbc, LogService logs, ReservationHoldService holds) {
		this.jdbc = jdbc;
		this.logs = logs;
		this.holds = holds;
	}

	/** Resolve an existing reader record by its bound student or employee identifier. */
	public long readerId(String businessId) {
		var rows = jdbc.queryForList("SELECT reader_id FROM lib_reader WHERE student_id=? OR emp_id=?",
				businessId, businessId);
		if (!rows.isEmpty()) {
			return ((Number) rows.get(0).get("reader_id")).longValue();
		}
		throw new ApiException(404, "未找到读者档案，请联系馆员确认身份和借阅规则");
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public synchronized String borrow(CurrentUser cu, String barcode, Long onBehalfOf, String ip) {
		if (!"reader".equals(cu.role()) && onBehalfOf == null) {
			throw new ApiException(400, "请选择借书的读者");
		}
		long readerId = "reader".equals(cu.role()) ? readerId(cu.businessId()) : onBehalfOf;
		holds.requireSchema();
		Long bookId = holds.bookForBarcode(barcode);
		if (bookId == null) throw new ApiException(400, "条码不存在或没有对应书目");
		holds.lockBook(bookId);
		if (jdbc.queryForList("SELECT reader_id FROM lib_reader WHERE reader_id=? FOR UPDATE", readerId).isEmpty()) {
			throw new ApiException(404, "读者档案不存在");
		}
		var item = jdbc.queryForList("SELECT * FROM lib_book_item WHERE barcode=?", barcode);
		if (item.isEmpty()) {
			throw new ApiException(400, "条码不存在");
		}
		int status = Integer.parseInt(String.valueOf(item.get(0).get("book_status")));
		var reserved = jdbc.queryForList("SELECT reserve_id FROM lib_reserve WHERE book_id=? AND reader_id=? AND reserve_status=1 AND hold_barcode=? AND hold_until>NOW() FOR UPDATE", bookId, readerId, barcode);
		if (status != 0 && !(status == 2 && !reserved.isEmpty())) {
			throw new ApiException(400, "该册当前不可借（状态码 " + status + "）");
		}
		int cardStatus = jdbc.queryForObject("SELECT card_status FROM lib_reader WHERE reader_id=?", Integer.class, readerId);
		if (cardStatus != 0) {
			throw new ApiException(400, "读者卡状态异常，禁止借阅");
		}
		int overdue = jdbc.queryForObject("SELECT COUNT(*) FROM lib_borrow WHERE reader_id=? AND borrow_status IN (0,2) AND due_date < CURDATE()", Integer.class, readerId);
		if (overdue > 0) {
			throw new ApiException(400, "存在超期未还，先处理后再借");
		}
		int unpaid = jdbc.queryForObject("SELECT COUNT(*) FROM lib_fine WHERE reader_id=? AND pay_status=0", Integer.class, readerId);
		if (unpaid > 0) {
			throw new ApiException(400, "存在未缴罚款");
		}
		int typeId = jdbc.queryForObject("SELECT type_id FROM lib_reader WHERE reader_id=?", Integer.class, readerId);
		var rule = ruleFor(typeId);
		int active = jdbc.queryForObject("SELECT COUNT(*) FROM lib_borrow WHERE reader_id=? AND borrow_status IN (0,2)", Integer.class, readerId);
		if (active >= ((Number) rule.get("max_borrow")).intValue()) {
			throw new ApiException(400, "已达在借册数上限 " + rule.get("max_borrow"));
		}
		String no = SeqUtil.no(jdbc, "lib_borrow", "borrow_no", "JY");
		LocalDate due = LocalDate.now().plusDays(((Number) rule.get("loan_days")).longValue());
		jdbc.update("INSERT INTO lib_borrow(borrow_no, reader_id, barcode, borrow_date, due_date, renew_count, borrow_status, create_by) VALUES (?,?,?,?,?,0,0,?)",
				no, readerId, barcode, LocalDateTime.now(), Date.valueOf(due), cu.userId());
		jdbc.update("UPDATE lib_book_item SET book_status='1' WHERE barcode=?", barcode);
		if (!reserved.isEmpty()) jdbc.update("UPDATE lib_reserve SET reserve_status=2 WHERE reserve_id=?", reserved.get(0).get("reserve_id"));
		logs.write(cu, 1, no, true, ip);
		return no;
	}

	@Transactional
	public synchronized String giveBack(CurrentUser cu, String barcode, String ip) {
		holds.requireSchema();
		Long bookId = holds.bookForBarcode(barcode);
		if (bookId == null) throw new ApiException(400, "条码不存在或没有对应书目");
		holds.lockBook(bookId);
		var rows = jdbc.queryForList("SELECT * FROM lib_borrow WHERE barcode=? AND borrow_status IN (0,2) ORDER BY borrow_id DESC LIMIT 1", barcode);
		if (rows.isEmpty()) {
			throw new ApiException(400, "该册没有在借记录");
		}
		var borrow = rows.get(0);
		long borrowId = ((Number) borrow.get("borrow_id")).longValue();
		long readerId = ((Number) borrow.get("reader_id")).longValue();
		if ("reader".equals(cu.role()) && readerId != readerId(cu.businessId())) {
			throw new ApiException(403, "只能归还自己的图书");
		}
		LocalDate due = ((Date) borrow.get("due_date")).toLocalDate();
		long overdueDays = Math.max(0, LocalDate.now().toEpochDay() - due.toEpochDay());
		jdbc.update("UPDATE lib_borrow SET borrow_status=1, return_date=NOW() WHERE borrow_id=?", borrowId);
		String fineNo = null;
		if (overdueDays > 0) {
			int typeId = jdbc.queryForObject("SELECT type_id FROM lib_reader WHERE reader_id=?", Integer.class, readerId);
			BigDecimal rate = (BigDecimal) ruleFor(typeId).get("fine_rate");
			BigDecimal amount = rate.multiply(BigDecimal.valueOf(overdueDays)).min(overdueFineCap);
			fineNo = SeqUtil.no(jdbc, "lib_fine", "fine_no", "FK");
			jdbc.update("INSERT INTO lib_fine(fine_no, borrow_id, reader_id, fine_type, fine_amount, pay_status, create_by) VALUES (?,?,?,1,?,0,?)",
					fineNo, borrowId, readerId, amount, cu.userId());
			msg(readerId, 1, "还书超期 " + overdueDays + " 天，生成罚款 " + amount + " 元（单号 " + fineNo + "）");
		}
		holds.allocate(bookId, barcode);
		logs.write(cu, 2, barcode, true, ip);
		return fineNo;
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public String renew(CurrentUser cu, long borrowId, String ip) {
		var lookup = jdbc.queryForList("SELECT barcode FROM lib_borrow WHERE borrow_id=?", String.class, borrowId);
		if (lookup.isEmpty()) throw new ApiException(404, "记录不存在");
		Long bookId = holds.bookForBarcode(lookup.get(0));
		if (bookId == null) throw new ApiException(400, "借阅副本没有对应书目");
		holds.lockBook(bookId);
		var rows = jdbc.queryForList("SELECT b.*, r.type_id FROM lib_borrow b JOIN lib_reader r ON r.reader_id=b.reader_id WHERE b.borrow_id=? FOR UPDATE", borrowId);
		if (rows.isEmpty()) {
			throw new ApiException(404, "记录不存在");
		}
		var b = rows.get(0);
		if ("reader".equals(cu.role()) && ((Number) b.get("reader_id")).longValue() != readerId(cu.businessId())) {
			throw new ApiException(403, "只能续借自己的书");
		}
		int st = ((Number) b.get("borrow_status")).intValue();
		if (st != 0) {
			throw new ApiException(400, "当前状态不可续借");
		}
		if (((Date) b.get("due_date")).toLocalDate().isBefore(LocalDate.now())) {
			throw new ApiException(400, "图书已超期，请先归还");
		}
		int waits = jdbc.queryForObject("""
				SELECT COUNT(*) FROM lib_reserve r JOIN lib_book bk ON bk.book_id=r.book_id
				JOIN lib_book_item i ON i.isbn=bk.isbn
				WHERE i.barcode=? AND r.reader_id<>? AND r.reserve_status IN (0,1)
				""", Integer.class, b.get("barcode"), b.get("reader_id"));
		if (waits > 0) throw new ApiException(400, "该书已有其他读者预约，不能续借");
		var rule = ruleFor(((Number) b.get("type_id")).intValue());
		if (((Number) b.get("renew_count")).intValue() >= ((Number) rule.get("renew_limit")).intValue()) {
			throw new ApiException(400, "已达续借次数上限");
		}
		jdbc.update("UPDATE lib_borrow SET renew_count=renew_count+1, due_date=due_date+INTERVAL ? DAY WHERE borrow_id=?",
				((Number) rule.get("renew_days")).intValue(), borrowId);
		logs.write(cu, 2, String.valueOf(borrowId), true, ip);
		return "续借成功";
	}

	@Transactional
	public String registerFine(CurrentUser cu, long borrowId, int type, BigDecimal amount, String ip) {
		if (type != 2 && type != 3) throw new ApiException(400, "仅可登记遗失或损坏罚款");
		if (amount == null || amount.scale() > 2 || amount.compareTo(new BigDecimal("0.01")) < 0
				|| amount.compareTo(new BigDecimal("999999.99")) > 0)
			throw new ApiException(400, "请输入 0.01 至 999999.99 元，最多两位小数");
		var rows = jdbc.queryForList("SELECT reader_id FROM lib_borrow WHERE borrow_id=? FOR UPDATE", borrowId);
		if (rows.isEmpty()) throw new ApiException(404, "借阅记录不存在");
		int duplicate = jdbc.queryForObject("SELECT COUNT(*) FROM lib_fine WHERE borrow_id=? AND fine_type=?", Integer.class, borrowId, type);
		if (duplicate > 0) throw new ApiException(400, "该借阅记录已登记此类型罚款");
		long readerId = ((Number) rows.get(0).get("reader_id")).longValue();
		String no = SeqUtil.no(jdbc, "lib_fine", "fine_no", "FK");
		jdbc.update("INSERT INTO lib_fine(fine_no, borrow_id, reader_id, fine_type, fine_amount, pay_status, create_by) VALUES (?,?,?,?,?,0,?)",
				no, borrowId, readerId, type, amount, cu.userId());
		logs.write(cu, 1, no, true, ip);
		return no;
	}

	@Transactional
	public String reserve(CurrentUser cu, long bookId, String ip) {
		holds.requireSchema();
		holds.lockBook(bookId);
		long readerId = readerId(cu.businessId());
		String isbn = jdbc.queryForObject("SELECT isbn FROM lib_book WHERE book_id=?", String.class, bookId);
		var counts = jdbc.queryForMap("SELECT COUNT(*) AS copies, COUNT(CASE WHEN book_status='0' THEN 1 END) AS onshelf FROM lib_book_item WHERE isbn=?", isbn);
		if (((Number) counts.get("copies")).intValue() == 0) {
			throw new ApiException(400, "本馆暂无副本，无法预约");
		}
		int onshelf = ((Number) counts.get("onshelf")).intValue();
		if (onshelf > 0) {
			throw new ApiException(400, "在架册可直借，无需预约");
		}
		int dup = jdbc.queryForObject("SELECT COUNT(*) FROM lib_reserve WHERE reader_id=? AND book_id=? AND reserve_status IN (0,1)", Integer.class, readerId, bookId);
		if (dup > 0) {
			throw new ApiException(400, "已预约该书");
		}
		String no = SeqUtil.no(jdbc, "lib_reserve", "reserve_no", "YB");
		jdbc.update("INSERT INTO lib_reserve(reserve_no, reader_id, book_id, reserve_date, reserve_status, create_by) VALUES (?,?,?,NOW(),0,?)",
				no, readerId, bookId, cu.userId());
		logs.write(cu, 1, no, true, ip);
		return no;
	}

	@Transactional
	public String cancelReserve(CurrentUser cu, long reserveId, String ip) {
		holds.requireSchema();
		long reader = readerId(cu.businessId());
		var found = jdbc.queryForList("SELECT book_id FROM lib_reserve WHERE reserve_id=? AND reader_id=?", reserveId, reader);
		if (found.isEmpty()) throw new ApiException(400, "无法取消");
		long bookId = ((Number) found.get(0).get("book_id")).longValue();
		holds.lockBook(bookId);
		var rows = jdbc.queryForList("SELECT hold_barcode, reserve_status FROM lib_reserve WHERE reserve_id=? AND reader_id=? FOR UPDATE", reserveId, reader);
		if (rows.isEmpty() || !java.util.List.of(0, 1).contains(((Number) rows.get(0).get("reserve_status")).intValue())) {
			throw new ApiException(400, "无法取消");
		}
		jdbc.update("UPDATE lib_reserve SET reserve_status=4 WHERE reserve_id=?", reserveId);
		Object barcode = rows.get(0).get("hold_barcode");
		if (barcode != null) holds.allocate(bookId, String.valueOf(barcode));
		logs.write(cu, 3, String.valueOf(reserveId), true, ip);
		return "已取消";
	}

	private java.util.Map<String, Object> ruleFor(int typeId) {
		var rows = jdbc.queryForList("SELECT * FROM lib_borrow_rule WHERE reader_type=? AND enabled=1", typeId);
		if (!rows.isEmpty()) {
			return rows.get(0);
		}
		return java.util.Map.of("max_borrow", 5, "loan_days", 30, "renew_limit", 1, "renew_days", 30,
				"fine_rate", new BigDecimal("0.10"));
	}

	public void msg(long readerId, int type, String content) {
		try {
			String no = SeqUtil.no(jdbc, "lib_message", "msg_no", "XX");
			jdbc.update("INSERT INTO lib_message(msg_no, reader_id, msg_type, content, send_time, read_status) VALUES (?,?,?,?,NOW(),0)",
					no, readerId, type, content);
		} catch (Exception e) {
			log.warn("Failed to send message to reader {}", readerId, e);
		}
	}
}
