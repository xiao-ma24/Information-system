package cn.ustb.lib.service;

import cn.ustb.lib.common.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class SeatService {

	private final JdbcTemplate jdbc;
	private final LogService logs;

	public SeatService(JdbcTemplate jdbc, LogService logs) {
		this.jdbc = jdbc;
		this.logs = logs;
	}

	@Transactional
	public void expireBooking(long bookingId) {
		var rows = jdbc.queryForList("""
				SELECT booking_id, seat_id, booking_status,
				       (booking_status=0 AND hold_expire_at < NOW()) AS no_show,
				       (booking_status=1 AND leave_at IS NOT NULL
				        AND TIMESTAMPADD(MINUTE, leave_limit_min, leave_at) < NOW()) AS leave_timeout
				FROM lib_seat_booking WHERE booking_id=? AND booking_type=1 FOR UPDATE
				""", bookingId);
		if (rows.isEmpty()) return;
		var row = rows.get(0);
		boolean noShow = isTrue(row.get("no_show"));
		boolean leaveTimeout = isTrue(row.get("leave_timeout"));
		if (!noShow && !leaveTimeout) return;
		int status = noShow ? 4 : 5;
		jdbc.update("UPDATE lib_seat_booking SET booking_status=?, leave_at=NULL WHERE booking_id=?", status, bookingId);
		if (leaveTimeout) {
			jdbc.update("UPDATE lib_seat SET seat_status=0 WHERE seat_id=? AND seat_status=3", row.get("seat_id"));
		}
		recordViolation(bookingId, noShow ? 1 : 2);
	}

	private boolean isTrue(Object value) {
		return Boolean.TRUE.equals(value) || (value instanceof Number n && n.intValue() == 1);
	}

	@Transactional
	public void sweepTimeouts(String studentId) {
		var ids = jdbc.queryForList("""
				SELECT booking_id FROM lib_seat_booking WHERE student_id=? AND booking_type=1
				AND ((booking_status=0 AND hold_expire_at < NOW()) OR
				(booking_status=1 AND leave_at IS NOT NULL AND TIMESTAMPADD(MINUTE, leave_limit_min, leave_at) < NOW()))
				ORDER BY booking_id
			""", Long.class, studentId);
		for (Long id : ids) expireBooking(id);
	}

	@Transactional
	public Map<String, Object> book(CurrentUser cu, String seatId, LocalDate date, int startHour,
			int endHour, int source, String ip) {
		String studentId = requireStudent(cu);
		if (startHour < 0 || endHour > 23 || endHour <= startHour || endHour - startHour > 4) {
			throw new ApiException(400, "请选择有效的1至4小时预约时段");
		}
		LocalDateTime holdUntil = date.atTime(startHour, 0).plusMinutes(15);
		if (!LocalDateTime.now().isBefore(holdUntil)) {
			throw new ApiException(400, "预约时段的签到时间已过");
		}
		if (jdbc.queryForList("""
				SELECT s.seat_id FROM lib_seat s JOIN lib_seat_zone z ON z.zone_id=s.zone_id
				WHERE s.seat_id=? AND s.seat_status NOT IN (4,5) AND z.zone_status=1
				FOR UPDATE OF s
				""", seatId).isEmpty()) {
			throw new ApiException(400, "座位不存在或不可预约");
		}
		ensureCredit(studentId);
		int credit = jdbc.queryForObject("SELECT credit_score FROM lib_reader_credit WHERE student_id=?", Integer.class, studentId);
		LocalDateTime freeze = jdbc.queryForObject("SELECT freeze_until FROM lib_reader_credit WHERE student_id=?", LocalDateTime.class, studentId);
		if (credit < 60 && freeze != null && freeze.isAfter(LocalDateTime.now())) {
			throw new ApiException(400, "信用分低于60，预约已冻结至 " + freeze);
		}
		int active = jdbc.queryForObject("SELECT COUNT(*) FROM lib_seat_booking WHERE student_id=? AND booking_status IN (0,1)", Integer.class, studentId);
		if (active >= 3) {
			throw new ApiException(400, "在途预约已达上限3条");
		}
		var conflicts = jdbc.queryForList("""
				SELECT booking_id FROM lib_seat_booking
				WHERE seat_id=? AND use_date=? AND booking_status IN (0,1) AND booking_type=1
				  AND start_at < ? AND end_at > ?
				FOR UPDATE
				""", seatId, java.sql.Date.valueOf(date),
				endHour, startHour);
		if (!conflicts.isEmpty()) {
			throw new ApiException(400, "该时段座位已被预约");
		}
		String no = SeqUtil.no(jdbc, "lib_seat_booking", "booking_no", "ZW");
		jdbc.update("""
				INSERT INTO lib_seat_booking(booking_no, student_id, seat_id, booking_type, booking_source, booking_status,
					use_date, start_at, end_at, hold_expire_at, create_by)
				VALUES (?,?,?,?,?,0,?,?,?,?,?)
				""", no, studentId, seatId, 1, source,
				java.sql.Date.valueOf(date), startHour, endHour,
				java.sql.Timestamp.valueOf(holdUntil), cu.userId());
		logs.write(cu, 1, no, true, ip);
		return jdbc.queryForMap("SELECT * FROM lib_seat_booking WHERE booking_no=?", no);
	}

	@Transactional
	public String action(CurrentUser cu, long bookingId, String act, String ip) {
		String studentId = requireStudent(cu);
		var rows = jdbc.queryForList("SELECT * FROM lib_seat_booking WHERE booking_id=? AND student_id=? FOR UPDATE", bookingId, studentId);
		if (rows.isEmpty()) {
			throw new ApiException(404, "预约不存在");
		}
		var b = rows.get(0);
		int status = ((Number) b.get("booking_status")).intValue();
		int bookingType = ((Number) b.get("booking_type")).intValue();
		switch (act) {
			case "checkin" -> {
				if (status != 0 || (bookingType == 2 && (!(b.get("approve_status") instanceof Number approval) || approval.intValue() != 1))) {
					throw new ApiException(400, "当前状态不可签到");
				}
				LocalDateTime start = ((java.sql.Date) b.get("use_date")).toLocalDate()
						.atTime(((Number) b.get("start_at")).intValue(), 0);
				LocalDateTime now = LocalDateTime.now();
				if (now.isBefore(start) || !now.isBefore(start.plusMinutes(15))) {
					throw new ApiException(400, "请在预约开始后的15分钟内签到");
				}
				jdbc.update("UPDATE lib_seat_booking SET booking_status=1, checkin_at=NOW() WHERE booking_id=?", bookingId);
				if (bookingType == 1) jdbc.update("UPDATE lib_seat SET seat_status=2 WHERE seat_id=?", b.get("seat_id"));
			}
			case "leave" -> {
				if (status != 1 || bookingType != 1) {
					throw new ApiException(400, "只有使用中才可暂离");
				}
				jdbc.update("UPDATE lib_seat_booking SET leave_at=NOW() WHERE booking_id=? AND leave_at IS NULL", bookingId);
				jdbc.update("UPDATE lib_seat SET seat_status=3 WHERE seat_id=?", b.get("seat_id"));
			}
			case "back" -> {
				if (status != 1 || bookingType != 1 || b.get("leave_at") == null) {
					throw new ApiException(400, "当前不在暂离状态");
				}
				LocalDateTime leaveAt = ((java.sql.Timestamp) b.get("leave_at")).toLocalDateTime();
				long mins = java.time.Duration.between(leaveAt, LocalDateTime.now()).toMinutes();
				int limitMin = ((Number) b.get("leave_limit_min")).intValue();
				if (mins > limitMin) {
					throw new ApiException(400, "暂离已超时，请等待系统处理");
				}
				jdbc.update("UPDATE lib_seat_booking SET leave_at=NULL WHERE booking_id=?", bookingId);
				jdbc.update("UPDATE lib_seat SET seat_status=2 WHERE seat_id=?", b.get("seat_id"));
			}
			case "checkout" -> {
				if (status != 1) {
					throw new ApiException(400, "只有使用中才可离馆");
				}
				if (b.get("leave_at") != null) {
					LocalDateTime leaveAt = ((java.sql.Timestamp) b.get("leave_at")).toLocalDateTime();
					long mins = java.time.Duration.between(leaveAt, LocalDateTime.now()).toMinutes();
					if (mins > ((Number) b.get("leave_limit_min")).intValue()) {
						throw new ApiException(400, "暂离已超时，请等待系统处理");
					}
				}
				long used = java.time.Duration.between(((java.sql.Timestamp) b.get("checkin_at")).toLocalDateTime(),
						LocalDateTime.now()).toMinutes();
				jdbc.update("UPDATE lib_seat_booking SET booking_status=2, checkout_at=NOW(), used_minutes=?, leave_at=NULL WHERE booking_id=?",
						used, bookingId);
				if (bookingType == 1) jdbc.update("UPDATE lib_seat SET seat_status=0 WHERE seat_id=?", b.get("seat_id"));
			}
			case "cancel" -> {
				if (status != 0) {
					throw new ApiException(400, "签到后不可取消");
				}
				if (bookingType == 2) {
					LocalDateTime start = ((java.sql.Date) b.get("use_date")).toLocalDate()
							.atTime(((Number) b.get("start_at")).intValue(), 0);
					if (!LocalDateTime.now().isBefore(start)) throw new ApiException(400, "预约开始后不可取消");
				}
				jdbc.update("UPDATE lib_seat_booking SET booking_status=3 WHERE booking_id=?", bookingId);
				if (bookingType == 1) jdbc.update("UPDATE lib_seat SET seat_status=0 WHERE seat_id=?", b.get("seat_id"));
			}
			default -> throw new ApiException(400, "未知操作 " + act);
		}
		logs.write(cu, 2, String.valueOf(bookingId), true, ip);
		return act + " ok";
	}

	@Transactional
	public String applyRoom(CurrentUser cu, String roomId, LocalDate date, String slot, String purpose, String ip) {
		String studentId = requireStudent(cu);
		String no = SeqUtil.no(jdbc, "lib_seat_booking", "room_apply_no", "YX");
		jdbc.update("""
				INSERT INTO lib_seat_booking(room_apply_no, student_id, room_id, booking_type, booking_source, booking_status,
					use_date, start_at, end_at, purpose, approve_status, create_by)
				VALUES (?,?,?,2,3,0,?,?,?,?,0,?)
				""", no, studentId, roomId, java.sql.Date.valueOf(date),
				Integer.parseInt(slot.split("-")[0]), Integer.parseInt(slot.split("-")[1]),
				purpose, cu.userId());
		logs.write(cu, 1, no, true, ip);
		return no;
	}

	@Transactional
	public String reviewRoom(CurrentUser cu, long bookingId, boolean pass, String ip) {
		int n = jdbc.update("UPDATE lib_seat_booking SET approve_status=?, booking_status=? WHERE booking_id=? AND booking_type=2 AND approve_status=0 AND booking_status=0 AND TIMESTAMP(use_date, MAKETIME(start_at, 0, 0)) > NOW()",
				pass ? 1 : 2, pass ? 0 : 3, bookingId);
		if (n == 0) {
			throw new ApiException(400, "无待审批申请");
		}
		logs.write(cu, 2, String.valueOf(bookingId), true, ip);
		return pass ? "已通过" : "已驳回";
	}

	private void recordViolation(long bookingId, int type) {
		int dup = jdbc.queryForObject("SELECT COUNT(*) FROM lib_violation WHERE booking_id=? AND violation_type=?", Integer.class, bookingId, type);
		if (dup > 0) {
			return;
		}
		var b = jdbc.queryForMap("SELECT student_id FROM lib_seat_booking WHERE booking_id=?", bookingId);
		String studentId = String.valueOf(b.get("student_id"));
		String no = SeqUtil.no(jdbc, "lib_violation", "violation_no", "WY");
		int deduct = switch (type) {
			case 1 -> 5;
			case 2 -> 3;
			default -> 5;
		};
		jdbc.update("INSERT INTO lib_violation(violation_no, booking_id, violation_type, deduct_score, handle_status) VALUES (?,?,?,?,1)",
				no, bookingId, type, deduct);
		ensureCredit(studentId);
		jdbc.update("UPDATE lib_reader_credit SET credit_score=GREATEST(0, credit_score-?), violation_total=violation_total+1 WHERE student_id=?",
				deduct, studentId);
		int credit = jdbc.queryForObject("SELECT credit_score FROM lib_reader_credit WHERE student_id=?", Integer.class, studentId);
		if (credit < 60) {
			jdbc.update("UPDATE lib_reader_credit SET freeze_until=NOW()+INTERVAL 7 DAY WHERE student_id=? AND (freeze_until IS NULL OR freeze_until < NOW())", studentId);
		}
		jdbc.update("UPDATE lib_seat_booking SET booking_status=5 WHERE booking_id=? AND booking_status=1", bookingId);
	}

	public String appeal(CurrentUser cu, long violationId, String reason, String ip) {
		CurrentUser user = Authz.require("reader");
		int n = jdbc.update("UPDATE lib_violation v JOIN lib_seat_booking b ON b.booking_id=v.booking_id SET v.handle_status=2, v.appeal_reason=? WHERE v.violation_id=? AND b.student_id=? AND v.handle_status=1",
				reason, violationId, user.businessId());
		if (n == 0) {
			throw new ApiException(400, "该违约记录不可申诉");
		}
		logs.write(cu, 2, String.valueOf(violationId), true, ip);
		return "申诉已提交";
	}

	@Transactional
	public String reviewAppeal(CurrentUser cu, long violationId, boolean pass, String note, String ip) {
		var rows = jdbc.queryForList("SELECT v.*, b.student_id FROM lib_violation v JOIN lib_seat_booking b ON b.booking_id=v.booking_id WHERE v.violation_id=? AND v.handle_status=2", violationId);
		if (rows.isEmpty()) {
			throw new ApiException(400, "无待复核申诉");
		}
		var v = rows.get(0);
		if (pass) {
			jdbc.update("UPDATE lib_violation SET handle_status=3, review_note=? WHERE violation_id=?", note, violationId);
			jdbc.update("UPDATE lib_reader_credit SET credit_score=LEAST(100, credit_score+?), violation_total=GREATEST(0, violation_total-1) WHERE student_id=?",
					((Number) v.get("deduct_score")).intValue(), String.valueOf(v.get("student_id")));
		} else {
			jdbc.update("UPDATE lib_violation SET handle_status=1, review_note=? WHERE violation_id=?", note, violationId);
		}
		logs.write(cu, 2, String.valueOf(violationId), true, ip);
		return pass ? "申诉成立，已回补信用分" : "申诉驳回";
	}

	private String requireStudent(CurrentUser cu) {
		if ("reader".equals(cu.role())) {
			return cu.businessId();
		}
		throw new ApiException(403, "座位操作仅限读者本人");
	}

	private void ensureCredit(String studentId) {
		jdbc.update("INSERT IGNORE INTO lib_reader_credit(student_id, credit_score, active_cnt, violation_total) VALUES (?,100,0,0)", studentId);
		List<Map<String, Object>> active = jdbc.queryForList("SELECT COUNT(*) c FROM lib_seat_booking WHERE student_id=? AND booking_status IN (0,1)", studentId);
		jdbc.update("UPDATE lib_reader_credit SET active_cnt=? WHERE student_id=?", ((Number) active.get(0).get("c")).intValue(), studentId);
	}
}
