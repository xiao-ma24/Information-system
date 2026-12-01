-- =========================================================
-- Migration: Add foreign key constraints to notification tables
-- Date: 2026-02-25
-- Goal:
--   Add FK constraints to enforce referential integrity:
--   - notification.user_id        -> sys_user.id
--   - notification.reservation_id -> reservation.id
--   - notification_subscription.user_id -> sys_user.id
--
-- Note: notification.event_id is intentionally NOT constrained
--   because order_event rows may not always have a corresponding
--   record (e.g. system-generated notifications).
--
-- Idempotent: Uses information_schema checks before each ALTER.
-- =========================================================

-- -------------------------------------------------------
-- FK: notification.user_id -> sys_user.id
-- -------------------------------------------------------
SET @fk_exists = (
    SELECT COUNT(*)
    FROM information_schema.TABLE_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME        = 'notification'
      AND CONSTRAINT_NAME   = 'fk_notification_user'
      AND CONSTRAINT_TYPE   = 'FOREIGN KEY'
);

SET @stmt = IF(@fk_exists = 0,
    'ALTER TABLE notification ADD CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES sys_user(id)',
    'SELECT 1'
);
PREPARE _exec FROM @stmt;
EXECUTE _exec;
DEALLOCATE PREPARE _exec;

-- -------------------------------------------------------
-- FK: notification.reservation_id -> reservation.id
-- -------------------------------------------------------
SET @fk_exists = (
    SELECT COUNT(*)
    FROM information_schema.TABLE_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME        = 'notification'
      AND CONSTRAINT_NAME   = 'fk_notification_reservation'
      AND CONSTRAINT_TYPE   = 'FOREIGN KEY'
);

SET @stmt = IF(@fk_exists = 0,
    'ALTER TABLE notification ADD CONSTRAINT fk_notification_reservation FOREIGN KEY (reservation_id) REFERENCES reservation(id)',
    'SELECT 1'
);
PREPARE _exec FROM @stmt;
EXECUTE _exec;
DEALLOCATE PREPARE _exec;

-- -------------------------------------------------------
-- FK: notification_subscription.user_id -> sys_user.id
-- -------------------------------------------------------
SET @fk_exists = (
    SELECT COUNT(*)
    FROM information_schema.TABLE_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME        = 'notification_subscription'
      AND CONSTRAINT_NAME   = 'fk_notification_subscription_user'
      AND CONSTRAINT_TYPE   = 'FOREIGN KEY'
);

SET @stmt = IF(@fk_exists = 0,
    'ALTER TABLE notification_subscription ADD CONSTRAINT fk_notification_subscription_user FOREIGN KEY (user_id) REFERENCES sys_user(id)',
    'SELECT 1'
);
PREPARE _exec FROM @stmt;
EXECUTE _exec;
DEALLOCATE PREPARE _exec;
