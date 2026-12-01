-- =========================================================
-- Migration: Backfill notification table from order_event
-- Date: 2026-02-25
-- Goal:
--   Incrementally populate the notification table from
--   order_event rows that have no matching notification yet.
--   Uses INSERT IGNORE + uk_notification_event_user to
--   guarantee idempotency (safe to re-run).
--
-- Prerequisites:
--   - notification table exists (created by
--     2026-02-25-rebuild-notification-projection.sql or schema.sql)
--   - order_event.user_id column is populated
-- =========================================================

-- -------------------------------------------------------
-- Part 1: Backfill notifications for reservation owners
--
-- For each order_event, insert a notification addressed to
-- the reservation owner (oe.user_id). Subscription logic:
--   * If no subscription row exists => default enabled
--   * If subscription row exists => must be enabled=1
-- -------------------------------------------------------
INSERT IGNORE INTO notification
    (event_id, user_id, reservation_id, type, title, content, created_at, read_at)
SELECT
    oe.id          AS event_id,
    oe.user_id     AS user_id,
    oe.reservation_id,
    -- type mapping (matches NotificationProjector.mapActionToType)
    CASE
        WHEN oe.action IN ('submit', 'cancel')              THEN 'reservation'
        WHEN oe.action IN ('approve', 'reject', 'modify')   THEN 'review'
        WHEN oe.action IN ('check-in', 'check-out')         THEN 'usage'
        ELSE 'system'
    END AS type,
    -- title for owner (matches NotificationProjector.buildTitle isOwner=true)
    CASE oe.action
        WHEN 'submit'    THEN '预约已提交'
        WHEN 'approve'   THEN '预约已通过'
        WHEN 'reject'    THEN '预约被拒绝'
        WHEN 'cancel'    THEN '预约已取消'
        WHEN 'check-in'  THEN '设备已签到'
        WHEN 'check-out' THEN '设备已归还'
        WHEN 'lock'      THEN '设备已锁定'
        WHEN 'unlock'    THEN '设备已解锁'
        WHEN 'modify'    THEN '预约已修改'
        ELSE '预约状态更新'
    END AS title,
    -- content for owner (matches NotificationProjector.buildContent isOwner=true)
    CONCAT(
        CASE oe.action
            WHEN 'submit'    THEN CONCAT('您提交了「', COALESCE(eq.name, ''), '」的预约申请')
            WHEN 'approve'   THEN CONCAT('您预约的「', COALESCE(eq.name, ''), '」已通过审核')
            WHEN 'reject'    THEN CONCAT('您预约的「', COALESCE(eq.name, ''), '」被拒绝')
            WHEN 'cancel'    THEN CONCAT('您已取消「', COALESCE(eq.name, ''), '」的预约')
            WHEN 'check-in'  THEN CONCAT('您已签到使用「', COALESCE(eq.name, ''), '」')
            WHEN 'check-out' THEN CONCAT('您已归还「', COALESCE(eq.name, ''), '」')
            WHEN 'lock'      THEN CONCAT('「', COALESCE(eq.name, ''), '」已被锁定')
            WHEN 'unlock'    THEN CONCAT('「', COALESCE(eq.name, ''), '」已被解锁')
            WHEN 'modify'    THEN CONCAT('「', COALESCE(eq.name, ''), '」的预约已被修改')
            ELSE CONCAT('「', COALESCE(eq.name, ''), '」预约状态已更新')
        END,
        CASE
            WHEN oe.comment IS NOT NULL AND oe.comment <> ''
                THEN CONCAT('。备注: ', oe.comment)
            ELSE ''
        END
    ) AS content,
    oe.timestamp AS created_at,
    NULL         AS read_at
FROM order_event oe
LEFT JOIN reservation r  ON r.id  = oe.reservation_id
LEFT JOIN equipment   eq ON eq.id = r.equipment_id
LEFT JOIN notification_subscription owner_sub
       ON owner_sub.user_id    = oe.user_id
      AND owner_sub.event_type = oe.action
WHERE oe.user_id IS NOT NULL
  AND (owner_sub.id IS NULL OR owner_sub.enabled = 1);

-- -------------------------------------------------------
-- Part 2: Backfill notifications for subscribed admins
--
-- For each order_event, insert a notification for every
-- active admin who has an enabled subscription for the
-- event's action type. Skip the owner (avoid duplicate).
-- -------------------------------------------------------
INSERT IGNORE INTO notification
    (event_id, user_id, reservation_id, type, title, content, created_at, read_at)
SELECT
    oe.id       AS event_id,
    admin.id    AS user_id,
    oe.reservation_id,
    -- type mapping
    CASE
        WHEN oe.action IN ('submit', 'cancel')              THEN 'reservation'
        WHEN oe.action IN ('approve', 'reject', 'modify')   THEN 'review'
        WHEN oe.action IN ('check-in', 'check-out')         THEN 'usage'
        ELSE 'system'
    END AS type,
    -- title for admin (matches NotificationProjector.buildTitle isOwner=false)
    CASE oe.action
        WHEN 'submit'    THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 提交了预约')
        WHEN 'approve'   THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 通过了预约')
        WHEN 'reject'    THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 拒绝了预约')
        WHEN 'cancel'    THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 取消了预约')
        WHEN 'check-in'  THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 已签到')
        WHEN 'check-out' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 已归还设备')
        WHEN 'lock'      THEN '设备已锁定'
        WHEN 'unlock'    THEN '设备已解锁'
        WHEN 'modify'    THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 修改了预约')
        ELSE '预约状态更新'
    END AS title,
    -- content for admin (matches NotificationProjector.buildContent isOwner=false)
    CONCAT(
        CASE oe.action
            WHEN 'submit'    THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 提交了「', COALESCE(eq.name, ''), '」的预约申请')
            WHEN 'approve'   THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 通过了「', COALESCE(eq.name, ''), '」的预约审核')
            WHEN 'reject'    THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 拒绝了「', COALESCE(eq.name, ''), '」的预约')
            WHEN 'cancel'    THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 取消了「', COALESCE(eq.name, ''), '」的预约')
            WHEN 'check-in'  THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 已签到使用「', COALESCE(eq.name, ''), '」')
            WHEN 'check-out' THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 已归还「', COALESCE(eq.name, ''), '」')
            WHEN 'lock'      THEN CONCAT('「', COALESCE(eq.name, ''), '」已被锁定')
            WHEN 'unlock'    THEN CONCAT('「', COALESCE(eq.name, ''), '」已被解锁')
            WHEN 'modify'    THEN CONCAT(COALESCE(oe.operator, '未知用户'), ' 修改了「', COALESCE(eq.name, ''), '」的预约')
            ELSE CONCAT('「', COALESCE(eq.name, ''), '」预约状态已更新')
        END,
        CASE
            WHEN oe.comment IS NOT NULL AND oe.comment <> ''
                THEN CONCAT('。备注: ', oe.comment)
            ELSE ''
        END
    ) AS content,
    oe.timestamp AS created_at,
    NULL         AS read_at
FROM order_event oe
JOIN notification_subscription admin_sub
  ON admin_sub.event_type = oe.action
 AND admin_sub.enabled    = 1
JOIN sys_user admin
  ON admin.id     = admin_sub.user_id
 AND admin.role   = 'admin'
 AND admin.status = 'active'
LEFT JOIN reservation r  ON r.id  = oe.reservation_id
LEFT JOIN equipment   eq ON eq.id = r.equipment_id
WHERE oe.user_id IS NULL OR admin.id <> oe.user_id;
