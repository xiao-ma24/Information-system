package cn.ustb.lib.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.reservation-expiry.enabled", havingValue = "true", matchIfMissing = true)
public class ReservationExpiryScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReservationExpiryScheduler.class);
    private final JdbcTemplate jdbc;
    private final ReservationHoldService holds;

    public ReservationExpiryScheduler(JdbcTemplate jdbc, ReservationHoldService holds) {
        this.jdbc = jdbc;
        this.holds = holds;
    }

    @Scheduled(fixedDelayString = "${app.reservation-expiry.interval-ms:60000}")
    public void run() {
        try {
            holds.requireSchema();
            var books = jdbc.queryForList("""
                    SELECT DISTINCT book_id FROM lib_reserve
                    WHERE reserve_status=1 AND hold_barcode IS NOT NULL AND hold_until<=NOW()
                    ORDER BY book_id LIMIT 100
                    """, Long.class);
            for (Long book : books) {
                try { holds.expireForBook(book); }
                catch (Exception e) { log.error("Failed to expire reservations for book {}", book, e); }
            }
        } catch (Exception e) { log.error("Reservation expiry sweep failed", e); }
    }
}
