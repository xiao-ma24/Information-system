-- 通知系统迁移：为 order_event 表添加 read_at 列 + 补充已有预约的事件记录
-- 幂等执行：所有操作均安全可重跑
-- 执行方式: mysql -u root -p lab_reservation < backend/src/main/resources/migrations/2026-02-24-seed-order-events.sql

-- 1. 添加 read_at 列（如不存在）
SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_event' AND COLUMN_NAME = 'read_at');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE order_event ADD COLUMN read_at DATETIME DEFAULT NULL COMMENT ''Notification read timestamp'' AFTER timestamp',
    'SELECT ''read_at column already exists''');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. 为已有预约补充 submit 事件（防止重复插入）
INSERT INTO order_event (reservation_id, user_id, action, operator, comment, timestamp, read_at)
SELECT r.id, r.user_id, 'submit',
       COALESCE(u.real_name, u.username),
       '提交预约申请',
       r.created_at,
       CASE WHEN r.status IN ('approved', 'rejected', 'cancelled', 'completed') THEN DATE_ADD(r.created_at, INTERVAL 1 HOUR) ELSE NULL END
FROM reservation r
JOIN sys_user u ON u.id = r.user_id
WHERE NOT EXISTS (
    SELECT 1 FROM order_event oe WHERE oe.reservation_id = r.id AND oe.action = 'submit'
);

-- 为已审核通过的预约补充 approve 事件
INSERT INTO order_event (reservation_id, user_id, action, operator, comment, timestamp, read_at)
SELECT r.id, r.user_id, 'approve',
       COALESCE(reviewer.real_name, '系统管理员'),
       '审核通过',
       DATE_ADD(r.created_at, INTERVAL 2 HOUR),
       CASE WHEN r.status IN ('completed') THEN DATE_ADD(r.created_at, INTERVAL 3 HOUR) ELSE NULL END
FROM reservation r
LEFT JOIN sys_user reviewer ON reviewer.id = r.reviewer_id
WHERE r.status IN ('approved', 'completed', 'in-use')
  AND NOT EXISTS (
    SELECT 1 FROM order_event oe WHERE oe.reservation_id = r.id AND oe.action = 'approve'
);

-- 为已拒绝的预约补充 reject 事件
INSERT INTO order_event (reservation_id, user_id, action, operator, comment, timestamp, read_at)
SELECT r.id, r.user_id, 'reject',
       COALESCE(reviewer.real_name, '系统管理员'),
       COALESCE(r.review_comment, '审核拒绝'),
       DATE_ADD(r.created_at, INTERVAL 2 HOUR),
       NULL
FROM reservation r
LEFT JOIN sys_user reviewer ON reviewer.id = r.reviewer_id
WHERE r.status = 'rejected'
  AND NOT EXISTS (
    SELECT 1 FROM order_event oe WHERE oe.reservation_id = r.id AND oe.action = 'reject'
);

-- 为已取消的预约补充 cancel 事件
INSERT INTO order_event (reservation_id, user_id, action, operator, comment, timestamp, read_at)
SELECT r.id, r.user_id, 'cancel',
       COALESCE(u.real_name, u.username),
       '取消预约',
       DATE_ADD(r.created_at, INTERVAL 1 HOUR),
       DATE_ADD(r.created_at, INTERVAL 2 HOUR)
FROM reservation r
JOIN sys_user u ON u.id = r.user_id
WHERE r.status = 'cancelled'
  AND NOT EXISTS (
    SELECT 1 FROM order_event oe WHERE oe.reservation_id = r.id AND oe.action = 'cancel'
);
