-- =========================================================
-- Verification: notification projection rebuild
--
-- Optional:
--   SET @target_user_id = 1;
-- If not set, this script defaults @target_user_id to 1.
-- =========================================================

SET @target_user_id = COALESCE(@target_user_id, 1);

-- ---------------------------------------------------------
-- A) Distribution by user_id (quick visibility)
-- ---------------------------------------------------------
SELECT
    n.user_id,
    COUNT(*) AS total_notifications,
    SUM(CASE WHEN n.read_at IS NULL THEN 1 ELSE 0 END) AS unread_notifications
FROM notification n
GROUP BY n.user_id
ORDER BY n.user_id;

-- ---------------------------------------------------------
-- B) Cross-user leakage check (grouped by user_id)
--    Expect: no rows returned.
-- ---------------------------------------------------------
SELECT
    n.user_id,
    COUNT(*) AS suspicious_rows
FROM notification n
LEFT JOIN order_event oe
       ON oe.id = n.event_id
LEFT JOIN sys_user receiver
       ON receiver.id = n.user_id
LEFT JOIN notification_subscription owner_sub
       ON owner_sub.user_id = oe.user_id
      AND owner_sub.event_type = oe.action
LEFT JOIN notification_subscription admin_sub
       ON admin_sub.user_id = n.user_id
      AND admin_sub.event_type = oe.action
      AND admin_sub.enabled = 1
WHERE oe.id IS NULL
   OR NOT (
       (n.user_id = oe.user_id AND (owner_sub.id IS NULL OR owner_sub.enabled = 1))
       OR (
           receiver.role = 'admin'
           AND receiver.status = 'active'
           AND admin_sub.id IS NOT NULL
           AND (oe.user_id IS NULL OR n.user_id <> oe.user_id)
       )
   )
GROUP BY n.user_id
HAVING COUNT(*) > 0
ORDER BY suspicious_rows DESC, n.user_id;

-- ---------------------------------------------------------
-- C) Read-all isolation check query
--    1. Capture timestamp below.
--    2. Invoke /api/notifications/read-all as @target_user_id.
--    3. Run the next SELECT; expect no rows.
-- ---------------------------------------------------------
SET @read_all_check_started_at = NOW(6);
SELECT
    @target_user_id AS target_user_id,
    @read_all_check_started_at AS read_all_check_started_at;

SELECT
    n.user_id,
    COUNT(*) AS affected_rows_after_read_all
FROM notification n
WHERE n.user_id <> @target_user_id
  AND n.read_at IS NOT NULL
  AND n.read_at >= @read_all_check_started_at
GROUP BY n.user_id
ORDER BY n.user_id;

-- ---------------------------------------------------------
-- D) uk_notification_event_user idempotency checks
--    Expect duplicate_rows = 0 and no rows in detail query.
-- ---------------------------------------------------------
SELECT
    COUNT(*) AS row_count,
    COUNT(DISTINCT CONCAT(n.event_id, '#', n.user_id)) AS distinct_event_user_pairs,
    COUNT(*) - COUNT(DISTINCT CONCAT(n.event_id, '#', n.user_id)) AS duplicate_rows
FROM notification n;

SELECT
    n.event_id,
    n.user_id,
    COUNT(*) AS duplicate_count
FROM notification n
GROUP BY n.event_id, n.user_id
HAVING COUNT(*) > 1
ORDER BY duplicate_count DESC, n.event_id, n.user_id;
