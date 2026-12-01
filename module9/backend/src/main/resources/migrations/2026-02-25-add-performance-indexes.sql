-- Performance indexes migration
-- Idempotent: uses IF NOT EXISTS pattern

-- reservation: composite index for time slot queries
SET @idx = (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'reservation' AND INDEX_NAME = 'idx_reservation_equip_date_status');
SET @sql = IF(@idx = 0, 'ALTER TABLE reservation ADD INDEX idx_reservation_equip_date_status (equipment_id, `date`, status)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- notification: index for user unread queries
SET @idx = (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'notification' AND INDEX_NAME = 'idx_notification_user_read');
SET @sql = IF(@idx = 0, 'ALTER TABLE notification ADD INDEX idx_notification_user_read (user_id, read_at)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- notification: covering index for list query
SET @idx = (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'notification' AND INDEX_NAME = 'idx_notification_user_created');
SET @sql = IF(@idx = 0, 'ALTER TABLE notification ADD INDEX idx_notification_user_created (user_id, created_at DESC)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
