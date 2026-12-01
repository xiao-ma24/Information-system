package cn.ustb.lib.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seat-timeout.enabled", havingValue = "true")
public class SeatTimeoutScheduler {
	private static final Logger log = LoggerFactory.getLogger(SeatTimeoutScheduler.class);
	private final JdbcTemplate jdbc;
	private final SeatService seats;

	public SeatTimeoutScheduler(JdbcTemplate jdbc, SeatService seats) {
		this.jdbc = jdbc;
		this.seats = seats;
	}

	@Scheduled(fixedDelayString = "${app.seat-timeout.interval-ms:60000}")
	public void run() {
		var ids = jdbc.queryForList("""
				SELECT booking_id FROM lib_seat_booking
				WHERE booking_type=1 AND ((booking_status=0 AND hold_expire_at < NOW())
				 OR (booking_status=1 AND leave_at IS NOT NULL
				 AND TIMESTAMPADD(MINUTE, leave_limit_min, leave_at) < NOW()))
				ORDER BY booking_id LIMIT 200
				""", Long.class);
		for (Long id : ids) {
			try { seats.expireBooking(id); }
			catch (Exception e) { log.error("Seat timeout processing failed for booking {}", id, e); }
		}
	}
}
