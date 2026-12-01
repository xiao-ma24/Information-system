package cn.ustb.lib.controller;

import cn.ustb.lib.common.*;
import cn.ustb.lib.service.SeatService;
import cn.ustb.lib.service.PermService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/seat")
public class SeatController {

	private final SeatService seat;
	private final JdbcTemplate jdbc;
	private final LogService logs;
	private final PermService perms;

	public SeatController(SeatService seat, JdbcTemplate jdbc, LogService logs, PermService perms) {
		this.seat = seat;
		this.jdbc = jdbc;
		this.logs = logs;
		this.perms = perms;
	}

	@GetMapping("/zones")
	public ApiResponse<List<Map<String, Object>>> zones() {
		Authz.require();
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT z.*, (SELECT COUNT(*) FROM lib_seat s
				             WHERE s.zone_id=z.zone_id AND s.seat_status NOT IN (4,5)) AS actual_seat_total
				FROM lib_seat_zone z WHERE z.zone_status=1
				ORDER BY (z.zone_name LIKE '西楼%') DESC, z.floor, z.zone_id
				"""));
	}

	@GetMapping("/seats")
	public ApiResponse<List<Map<String, Object>>> seats(@RequestParam String zoneId, @RequestParam String date) {
		Authz.require();
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT s.seat_id, s.seat_type, s.seat_status,
				       (SELECT COUNT(*) FROM lib_seat_booking b
				        WHERE b.seat_id=s.seat_id AND b.use_date=? AND b.booking_status IN (0,1)) AS booked
				FROM lib_seat s WHERE s.zone_id=? AND s.seat_status NOT IN (4,5) ORDER BY s.seat_id
				""", java.sql.Date.valueOf(LocalDate.parse(date)), zoneId));
	}

	public record SeatBookingRequest(@NotBlank @Size(max = 20) String seatId, @NotNull LocalDate date,
			@NotNull Integer startHour, @NotNull Integer endHour, Integer source) {
	}

	@PostMapping("/book")
	public ApiResponse<Map<String, Object>> book(@Valid @RequestBody SeatBookingRequest body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(seat.book(cu, body.seatId(), body.date(), body.startHour(), body.endHour(),
				body.source() == null ? 2 : body.source(), req.getRemoteAddr()));
	}

	@PostMapping("/{id}/action")
	public ApiResponse<String> action(@PathVariable long id, @RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(seat.action(cu, id, body.get("action"), req.getRemoteAddr()));
	}

	@GetMapping("/my")
	public ApiResponse<List<Map<String, Object>>> my() {
		CurrentUser cu = Authz.require("reader");
		seat.sweepTimeouts(cu.businessId());
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT b.*, s.zone_id, r.room_no FROM lib_seat_booking b
				LEFT JOIN lib_seat s ON s.seat_id=b.seat_id
				LEFT JOIN lib_room r ON r.room_id=b.room_id
				WHERE b.student_id=? ORDER BY b.use_date DESC, b.start_at LIMIT 100
				""", cu.businessId()));
	}

	@GetMapping("/credit/me")
	public ApiResponse<Map<String, Object>> myCredit() {
		CurrentUser cu = Authz.require("reader");
		seat.sweepTimeouts(cu.businessId());
		var rows = jdbc.queryForList("""
				SELECT * FROM lib_reader_credit WHERE student_id=?
				""", cu.businessId());
		Map<String, Object> credit = rows.isEmpty() ? Map.of() : rows.get(0);
		List<Map<String, Object>> violations = jdbc.queryForList("""
				SELECT v.violation_id, v.violation_no, v.violation_type, v.deduct_score, v.handle_status, v.appeal_reason, b.use_date
				FROM lib_violation v JOIN lib_seat_booking b ON b.booking_id=v.booking_id
				WHERE b.student_id=? ORDER BY v.violation_id DESC
				""", cu.businessId());
		return ApiResponse.ok(Map.of("credit", credit, "violations", violations));
	}

	@PostMapping("/violation/{id}/appeal")
	public ApiResponse<String> appeal(@PathVariable long id, @RequestBody Map<String, String> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(seat.appeal(cu, id, body.getOrDefault("reason", ""), req.getRemoteAddr()));
	}

	@PostMapping("/room/apply")
	public ApiResponse<String> roomApply(@RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("reader");
		return ApiResponse.ok(seat.applyRoom(cu, String.valueOf(body.get("roomId")),
				LocalDate.parse(String.valueOf(body.get("date"))), String.valueOf(body.get("slot")),
				String.valueOf(body.getOrDefault("purpose", "")), req.getRemoteAddr()));
	}

	@GetMapping("/rooms")
	public ApiResponse<List<Map<String, Object>>> rooms() {
		Authz.require();
		return ApiResponse.ok(jdbc.queryForList("SELECT * FROM lib_room ORDER BY room_id"));
	}

	// staff views
	@GetMapping("/room-applications")
	public ApiResponse<List<Map<String, Object>>> roomApplications() {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT b.*, r.room_no, r.capacity FROM lib_seat_booking b JOIN lib_room r ON r.room_id=b.room_id
				WHERE b.booking_type=2 AND b.approve_status=0 AND b.booking_status=0
				AND TIMESTAMP(b.use_date, MAKETIME(b.start_at, 0, 0)) > NOW() ORDER BY b.booking_id DESC
				"""));
	}

	@PostMapping("/room-applications/{id}/review")
	public ApiResponse<String> reviewRoom(@PathVariable long id, @RequestBody Map<String, Boolean> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "seat.room.review");
		return ApiResponse.ok(seat.reviewRoom(cu, id, Boolean.TRUE.equals(body.get("pass")), req.getRemoteAddr()));
	}

	@GetMapping("/violations")
	public ApiResponse<List<Map<String, Object>>> violations(@RequestParam(defaultValue = "appeal") String scope) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("""
				SELECT v.*, b.student_id FROM lib_violation v JOIN lib_seat_booking b ON b.booking_id=v.booking_id
				WHERE (?='all' OR v.handle_status=2) ORDER BY v.violation_id DESC LIMIT 200
				""", scope));
	}

	@PostMapping("/violations/{id}/review")
	public ApiResponse<String> reviewAppeal(@PathVariable long id, @RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "seat.violation.review");
		return ApiResponse.ok(seat.reviewAppeal(cu, id, Boolean.TRUE.equals(body.get("pass")),
				String.valueOf(body.getOrDefault("note", "")), req.getRemoteAddr()));
	}

	@PostMapping("/zones")
	public ApiResponse<String> saveZone(@RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "seat.manage");
		if (body.get("zoneId") == null) {
			jdbc.update("INSERT INTO lib_seat_zone(zone_id, zone_name, floor, seat_total, open_time, zone_status) VALUES (?,?,?,?,?,1)",
					body.get("newZoneId"), body.get("zoneName"), body.get("floor"), body.get("seatTotal"), body.get("openTime"));
		} else {
			jdbc.update("UPDATE lib_seat_zone SET zone_name=?, floor=?, seat_total=?, open_time=?, zone_status=? WHERE zone_id=?",
					body.get("zoneName"), body.get("floor"), body.get("seatTotal"), body.get("openTime"), body.get("zoneStatus"), body.get("zoneId"));
		}
		logs.write(cu, 1, String.valueOf(body.getOrDefault("zoneId", body.get("newZoneId"))), true, req.getRemoteAddr());
		return ApiResponse.ok("saved");
	}

	@PostMapping("/seats")
	public ApiResponse<String> saveSeat(@RequestBody Map<String, Object> body, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "seat.manage");
		if (body.get("exists") == null || !Boolean.TRUE.equals(body.get("exists"))) {
			jdbc.update("INSERT INTO lib_seat(seat_id, zone_id, seat_type, seat_status) VALUES (?,?,?,0)",
					body.get("seatId"), body.get("zoneId"), body.get("seatType"));
		} else {
			jdbc.update("UPDATE lib_seat SET seat_status=?, disable_reason=? WHERE seat_id=?",
					body.get("seatStatus"), body.get("disableReason"), body.get("seatId"));
		}
		logs.write(cu, 1, String.valueOf(body.get("seatId")), true, req.getRemoteAddr());
		return ApiResponse.ok("saved");
	}

	@GetMapping("/zone-seats")
	public ApiResponse<List<Map<String, Object>>> zoneSeats(@RequestParam String zoneId) {
		Authz.require("staff", "admin");
		return ApiResponse.ok(jdbc.queryForList("SELECT * FROM lib_seat WHERE zone_id=? ORDER BY seat_id", zoneId));
	}

	@DeleteMapping("/seats/{seatId}")
	public ApiResponse<String> deleteSeat(@PathVariable String seatId, HttpServletRequest req) {
		CurrentUser cu = Authz.require("staff", "admin");
		perms.require(cu, "seat.manage");
		int used = jdbc.queryForObject("SELECT COUNT(*) FROM lib_seat_booking WHERE seat_id=?", Integer.class, seatId);
		if (used > 0) {
			throw new ApiException(400, "已有预约记录，请改为停用");
		}
		jdbc.update("DELETE FROM lib_seat WHERE seat_id=?", seatId);
		logs.write(cu, 3, seatId, true, req.getRemoteAddr());
		return ApiResponse.ok("deleted");
	}
}
