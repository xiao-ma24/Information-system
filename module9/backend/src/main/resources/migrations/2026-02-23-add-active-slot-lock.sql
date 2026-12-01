-- ============================================================
-- Migration: Add active slot concurrency guard to reservation
-- Target DB: MySQL 8+
-- Safe to re-run: YES (idempotent)
-- ============================================================

DROP PROCEDURE IF EXISTS migrate_add_active_slot_lock;

DELIMITER $$

CREATE PROCEDURE migrate_add_active_slot_lock()
BEGIN
    DECLARE has_column INT DEFAULT 0;
    DECLARE has_index INT DEFAULT 0;
    DECLARE duplicate_groups INT DEFAULT 0;

    -- 1) Add generated column if missing.
    SELECT COUNT(*)
    INTO has_column
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'reservation'
      AND COLUMN_NAME = 'active_slot_lock';

    IF has_column = 0 THEN
        ALTER TABLE reservation
            ADD COLUMN active_slot_lock TINYINT GENERATED ALWAYS AS (
                CASE
                    WHEN status IN ('pending', 'approved', 'in-use') THEN 1
                    ELSE NULL
                END
            ) STORED COMMENT '活跃预约并发冲突锁';
    END IF;

    -- 2) Check if active duplicates exist before creating unique index.
    SELECT COUNT(*)
    INTO duplicate_groups
    FROM (
        SELECT equipment_id, `date`, start_time, end_time
        FROM reservation
        WHERE status IN ('pending', 'approved', 'in-use')
        GROUP BY equipment_id, `date`, start_time, end_time
        HAVING COUNT(*) > 1
    ) duplicate_slots;

    IF duplicate_groups > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Migration aborted: duplicate active reservation time slots exist. Resolve duplicates first.';
    END IF;

    -- 3) Add unique key if missing.
    SELECT COUNT(*)
    INTO has_index
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'reservation'
      AND INDEX_NAME = 'uk_reservation_active_slot';

    IF has_index = 0 THEN
        ALTER TABLE reservation
            ADD UNIQUE KEY uk_reservation_active_slot (equipment_id, `date`, start_time, end_time, active_slot_lock);
    END IF;
END $$

DELIMITER ;

CALL migrate_add_active_slot_lock();
DROP PROCEDURE IF EXISTS migrate_add_active_slot_lock;

