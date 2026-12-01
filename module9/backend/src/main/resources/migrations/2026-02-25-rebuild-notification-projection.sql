-- =========================================================
-- Migration: Notification projection rebuild
-- Goal:
--   1) create notification / notification_subscription tables (if missing)
--   2) bootstrap admin subscriptions (default disabled)
--   3) rebuild notification deliveries from order_event
-- =========================================================

CREATE TABLE IF NOT EXISTS notification (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    event_id        BIGINT       NOT NULL,
    user_id         BIGINT       NOT NULL,
    reservation_id  BIGINT       NOT NULL,
    type            VARCHAR(20)  NOT NULL COMMENT 'reservation/review/usage/system',
    title           VARCHAR(100) NOT NULL,
    content         VARCHAR(500) NOT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at         DATETIME     DEFAULT NULL,
    UNIQUE KEY uk_notification_event_user (event_id, user_id),
    INDEX idx_notification_user_created (user_id, created_at),
    INDEX idx_notification_user_read (user_id, read_at),
    INDEX idx_notification_user_type (user_id, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS notification_subscription (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    event_type      VARCHAR(50)  NOT NULL,
    enabled         TINYINT(1)   NOT NULL DEFAULT 0,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_notification_subscription_user_event (user_id, event_type),
    INDEX idx_notification_subscription_user_enabled (user_id, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO notification_subscription (user_id, event_type, enabled)
SELECT u.id, et.event_type, 0
FROM sys_user u
JOIN (
    SELECT 'submit' AS event_type
    UNION ALL SELECT 'approve'
    UNION ALL SELECT 'reject'
    UNION ALL SELECT 'modify'
    UNION ALL SELECT 'cancel'
    UNION ALL SELECT 'check-in'
    UNION ALL SELECT 'check-out'
    UNION ALL SELECT 'lock'
    UNION ALL SELECT 'unlock'
) et
WHERE u.role = 'admin';

TRUNCATE TABLE notification;

-- Projection for reservation owner:
-- default enabled when there is no subscription row;
-- if a row exists, it must be enabled=1.
INSERT INTO notification (event_id, user_id, reservation_id, type, title, content, created_at, read_at)
SELECT
    oe.id AS event_id,
    oe.user_id,
    oe.reservation_id,
    CASE
        WHEN oe.action IN ('submit', 'cancel') THEN 'reservation'
        WHEN oe.action IN ('approve', 'reject', 'modify') THEN 'review'
        WHEN oe.action IN ('check-in', 'check-out') THEN 'usage'
        ELSE 'system'
    END AS type,
    CASE oe.action
        WHEN 'submit' THEN '预约已提交'
        WHEN 'approve' THEN '预约已通过'
        WHEN 'reject' THEN '预约被拒绝'
        WHEN 'cancel' THEN '预约已取消'
        WHEN 'check-in' THEN '设备已签到'
        WHEN 'check-out' THEN '设备已归还'
        WHEN 'lock' THEN '设备已锁定'
        WHEN 'unlock' THEN '设备已解锁'
        WHEN 'modify' THEN '预约已修改'
        ELSE '预约状态更新'
    END AS title,
    CONCAT(
        CASE oe.action
            WHEN 'submit' THEN CONCAT('您提交了「', COALESCE(eq.name, ''), '」的预约申请')
            WHEN 'approve' THEN CONCAT('您预约的「', COALESCE(eq.name, ''), '」已通过审核')
            WHEN 'reject' THEN CONCAT('您预约的「', COALESCE(eq.name, ''), '」被拒绝')
            WHEN 'cancel' THEN CONCAT('您已取消「', COALESCE(eq.name, ''), '」的预约')
            WHEN 'check-in' THEN CONCAT('您已签到使用「', COALESCE(eq.name, ''), '」')
            WHEN 'check-out' THEN CONCAT('您已归还「', COALESCE(eq.name, ''), '」')
            WHEN 'lock' THEN CONCAT('「', COALESCE(eq.name, ''), '」已被锁定')
            WHEN 'unlock' THEN CONCAT('「', COALESCE(eq.name, ''), '」已被解锁')
            WHEN 'modify' THEN CONCAT('「', COALESCE(eq.name, ''), '」的预约已被修改')
            ELSE CONCAT('「', COALESCE(eq.name, ''), '」预约状态已更新')
        END,
        CASE
            WHEN oe.comment IS NOT NULL AND oe.comment <> '' THEN CONCAT('。备注: ', oe.comment)
            ELSE ''
        END
    ) AS content,
    oe.timestamp AS created_at,
    NULL AS read_at
FROM order_event oe
LEFT JOIN reservation r ON r.id = oe.reservation_id
LEFT JOIN equipment eq ON eq.id = r.equipment_id
LEFT JOIN notification_subscription owner_sub
       ON owner_sub.user_id = oe.user_id
      AND owner_sub.event_type = oe.action
WHERE oe.user_id IS NOT NULL
  AND (owner_sub.id IS NULL OR owner_sub.enabled = 1);

-- Projection for subscribed admins.
INSERT INTO notification (event_id, user_id, reservation_id, type, title, content, created_at, read_at)
SELECT
    oe.id AS event_id,
    admin.id AS user_id,
    oe.reservation_id,
    CASE
        WHEN oe.action IN ('submit', 'cancel') THEN 'reservation'
        WHEN oe.action IN ('approve', 'reject', 'modify') THEN 'review'
        WHEN oe.action IN ('check-in', 'check-out') THEN 'usage'
        ELSE 'system'
    END AS type,
    CASE oe.action
        WHEN 'submit' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 提交了预约')
        WHEN 'approve' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 通过了预约')
        WHEN 'reject' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 拒绝了预约')
        WHEN 'cancel' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 取消了预约')
        WHEN 'check-in' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 已签到')
        WHEN 'check-out' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 已归还设备')
        WHEN 'lock' THEN '设备已锁定'
        WHEN 'unlock' THEN '设备已解锁'
        WHEN 'modify' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 修改了预约')
        ELSE '预约状态更新'
    END AS title,
    CONCAT(
        CASE oe.action
            WHEN 'submit' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 提交了「', COALESCE(eq.name, ''), '」的预约申请')
            WHEN 'approve' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 通过了「', COALESCE(eq.name, ''), '」的预约审核')
            WHEN 'reject' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 拒绝了「', COALESCE(eq.name, ''), '」的预约')
            WHEN 'cancel' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 取消了「', COALESCE(eq.name, ''), '」的预约')
            WHEN 'check-in' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 已签到使用「', COALESCE(eq.name, ''), '」')
            WHEN 'check-out' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 已归还「', COALESCE(eq.name, ''), '」')
            WHEN 'lock' THEN CONCAT('「', COALESCE(eq.name, ''), '」已被锁定')
            WHEN 'unlock' THEN CONCAT('「', COALESCE(eq.name, ''), '」已被解锁')
            WHEN 'modify' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 修改了「', COALESCE(eq.name, ''), '」的预约')
            ELSE CONCAT('「', COALESCE(eq.name, ''), '」预约状态已更新')
        END,
        CASE
            WHEN oe.comment IS NOT NULL AND oe.comment <> '' THEN CONCAT('。备注: ', oe.comment)
            ELSE ''
        END
    ) AS content,
    oe.timestamp AS created_at,
    NULL AS read_at
FROM order_event oe
JOIN notification_subscription admin_sub
  ON admin_sub.event_type = oe.action
 AND admin_sub.enabled = 1
JOIN sys_user admin
  ON admin.id = admin_sub.user_id
 AND admin.role = 'admin'
 AND admin.status = 'active'
LEFT JOIN reservation r ON r.id = oe.reservation_id
LEFT JOIN equipment eq ON eq.id = r.equipment_id
WHERE oe.user_id IS NULL OR admin.id <> oe.user_id;
