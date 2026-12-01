-- ============================================================
-- Migration: Add read_at column to order_event for notification read state
-- Target DB: MySQL 8+
-- Safe to re-run: YES (idempotent)
-- ============================================================

DROP PROCEDURE IF EXISTS migrate_add_order_event_read_at;

DELIMITER $$

CREATE PROCEDURE migrate_add_order_event_read_at()
BEGIN
    DECLARE has_column INT DEFAULT 0;

    -- Check if column already exists
    SELECT COUNT(*)
    INTO has_column
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'order_event'
      AND COLUMN_NAME = 'read_at';

    IF has_column = 0 THEN
        ALTER TABLE order_event
            ADD COLUMN read_at DATETIME DEFAULT NULL COMMENT 'Notification read timestamp';
    END IF;
END $$

DELIMITER ;

CALL migrate_add_order_event_read_at();
DROP PROCEDURE IF EXISTS migrate_add_order_event_read_at;
