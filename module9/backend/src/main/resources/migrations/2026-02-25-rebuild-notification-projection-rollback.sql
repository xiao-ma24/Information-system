-- =========================================================
-- Rollback: notification projection rebuild
-- Scope:
--   1) keep order_event unchanged
--   2) clear notification rows
--   3) restore default notification_subscription state
--      (admin users seeded, enabled = 0)
-- Idempotent: safe to rerun
-- =========================================================

START TRANSACTION;

DELETE FROM notification;

DELETE FROM notification_subscription;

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

COMMIT;
