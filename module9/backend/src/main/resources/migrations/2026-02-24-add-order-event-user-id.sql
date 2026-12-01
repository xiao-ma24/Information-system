-- ========================================
-- 为 order_event 表添加 user_id 列
-- 用于通知系统按用户筛选通知（修复 admin 看到所有用户通知的 bug）
-- 幂等执行，安全可重跑
-- ========================================

-- 1. 添加 user_id 列（如果不存在）
SET @col_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'order_event'
      AND COLUMN_NAME = 'user_id'
);

SET @sql = IF(@col_exists = 0,
    'ALTER TABLE order_event ADD COLUMN user_id BIGINT AFTER reservation_id',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. 回填现有数据：从 reservation 表关联获取 user_id
UPDATE order_event oe
    JOIN reservation r ON oe.reservation_id = r.id
SET oe.user_id = r.user_id
WHERE oe.user_id IS NULL;

-- 3. 添加索引（如果不存在）
SET @idx_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'order_event'
      AND INDEX_NAME = 'idx_user'
);

SET @sql = IF(@idx_exists = 0,
    'CREATE INDEX idx_user ON order_event(user_id)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 4. 验证无 NULL user_id 残留（有则报错终止）
SET @null_count = (SELECT COUNT(*) FROM order_event WHERE user_id IS NULL);
SET @sql = IF(@null_count > 0,
    CONCAT('SIGNAL SQLSTATE ''45000'' SET MESSAGE_TEXT = ''Found ', @null_count, ' order_event rows with NULL user_id'''),
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 5. 将 user_id 设为 NOT NULL（如果尚未约束）
SET @is_nullable = (
    SELECT IS_NULLABLE FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'order_event'
      AND COLUMN_NAME = 'user_id'
);

SET @sql = IF(@is_nullable = 'YES',
    'ALTER TABLE order_event MODIFY COLUMN user_id BIGINT NOT NULL',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 6. 添加复合索引：user_id + timestamp（分页查询优化）
SET @idx_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'order_event'
      AND INDEX_NAME = 'idx_user_timestamp'
);

SET @sql = IF(@idx_exists = 0,
    'CREATE INDEX idx_user_timestamp ON order_event(user_id, timestamp)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 7. 添加复合索引：user_id + read_at（未读计数查询优化）
SET @idx_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'order_event'
      AND INDEX_NAME = 'idx_user_read_at'
);

SET @sql = IF(@idx_exists = 0,
    'CREATE INDEX idx_user_read_at ON order_event(user_id, read_at)',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
