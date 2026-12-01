-- Run with the M4 application stopped, in the selected business database.
-- Incomplete historical snapshots retain their members and audit history.
START TRANSACTION;

INSERT INTO m4_handoff_action (handoff_id, action_code, actor_id)
SELECT batch.handoff_id, 'FORMAT_UPDATED', 'schema-migration'
FROM m4_handoff_batch AS batch
WHERE batch.handoff_status IN ('PREVIEW', 'FROZEN')
  AND EXISTS (SELECT 1 FROM m4_handoff_member AS member
              WHERE member.handoff_id = batch.handoff_id AND member.online_code IS NULL);

UPDATE m4_handoff_batch AS batch
SET batch.handoff_status = IF(batch.downloaded_at IS NULL, 'VOID', 'NEEDS_CORRECTION')
WHERE batch.handoff_status IN ('PREVIEW', 'FROZEN')
  AND EXISTS (SELECT 1 FROM m4_handoff_member AS member
              WHERE member.handoff_id = batch.handoff_id AND member.online_code IS NULL);

INSERT IGNORE INTO m4_operation_grant (actor_id, unit_id, batch_code, operation_code)
SELECT actor_id, unit_id, batch_code, 'ONLINE_CODE_RECEIVE'
FROM m4_operation_grant
WHERE operation_code = 'MOCK_CODE_RECEIVE';

DELETE FROM m4_operation_grant WHERE operation_code = 'MOCK_CODE_RECEIVE';
COMMIT;

SET @old_mode_check = (
    SELECT tc.constraint_name
    FROM information_schema.table_constraints AS tc
    JOIN information_schema.check_constraints AS cc
      ON cc.constraint_schema = tc.constraint_schema AND cc.constraint_name = tc.constraint_name
    WHERE tc.table_schema = DATABASE() AND tc.table_name = 'm4_handoff_batch'
      AND cc.check_clause LIKE '%output_mode%'
);
SET @handoff_ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'm4_handoff_batch' AND column_name = 'output_mode'
), CONCAT('ALTER TABLE m4_handoff_batch ',
          IF(@old_mode_check IS NULL, '', CONCAT('DROP CHECK `', @old_mode_check, '`, ')),
          'DROP COLUMN output_mode'), 'DO 0');
PREPARE m4_handoff_ddl FROM @handoff_ddl;
EXECUTE m4_handoff_ddl;
DEALLOCATE PREPARE m4_handoff_ddl;

SET @handoff_ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'm4_mock_online_code'
), 'RENAME TABLE m4_mock_online_code TO m4_online_checkin_code', 'DO 0');
PREPARE m4_handoff_ddl FROM @handoff_ddl;
EXECUTE m4_handoff_ddl;
DEALLOCATE PREPARE m4_handoff_ddl;

SET @handoff_ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'm4_online_checkin_code'
      AND constraint_name = 'chk_m4_online_checkin_code'
), 'DO 0', 'ALTER TABLE m4_online_checkin_code ADD CONSTRAINT chk_m4_online_checkin_code CHECK (REGEXP_LIKE(online_code, ''^[A-Z][0-9]{5}$'', ''c''))');
PREPARE m4_handoff_ddl FROM @handoff_ddl;
EXECUTE m4_handoff_ddl;
DEALLOCATE PREPARE m4_handoff_ddl;

DROP TRIGGER IF EXISTS m4_handoff_member_require_code;
DELIMITER //
CREATE TRIGGER m4_handoff_member_require_code
BEFORE INSERT ON m4_handoff_member FOR EACH ROW
BEGIN
    IF NEW.online_code IS NULL OR NOT REGEXP_LIKE(NEW.online_code, '^[A-Z][0-9]{5}$', 'c') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A valid online check-in code is required';
    END IF;
END//
DELIMITER ;
