package com.lab.reservation.resource;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class BootstrapAssetsTest {
    private String resource(String name) throws Exception {
        return Files.readString(Path.of("src/main/resources", name));
    }
    @Test void schemaAndMigrationBothProvideUserReviewRecords() throws Exception {
        assertTrue(resource("schema.sql").contains("CREATE TABLE IF NOT EXISTS user_review_record"));
        assertTrue(resource("migrations/2026-02-25-create-user-review-record.sql").contains("user_review_record"));
    }
    @Test void activeSlotConstraintMatchesServiceOccupancyStates() throws Exception {
        String schema = resource("schema.sql");
        assertTrue(schema.contains("'pending', 'approved', 'in-use'"));
        assertTrue(schema.contains("UNIQUE KEY uk_reservation_active_slot"));
        assertTrue(resource("migrations/2026-02-23-add-active-slot-lock.sql").contains("active_slot_lock"));
    }
    @Test void configurationKeepsCorsOverridableForBothTransports() throws Exception {
        assertTrue(resource("application.yml").contains("${CORS_ORIGINS:http://localhost:5173}"));
        for (String file : new String[]{"WebMvcConfig.java", "NotificationWebSocketConfig.java"}) {
            String code = Files.readString(Path.of("src/main/java/com/lab/reservation/config", file));
            assertTrue(code.contains("${cors.allowed-origins:http://localhost:5173}"));
        }
    }
    @Test void passwordResetAuditMigrationIsPackaged() throws Exception {
        assertTrue(resource("migrations/2026-03-07-create-user-password-reset-record.sql")
                .contains("user_password_reset_record"));
    }
}
