-- Stop the M4 application before upgrading. Keep previously issued snapshots for audit.
SET @handoff_major_ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'm4_handoff_member' AND column_name = 'admission_major'
), 'DO 0', 'ALTER TABLE m4_handoff_member ADD COLUMN admission_major VARCHAR(100) AFTER candidate_name');
PREPARE m4_handoff_major_ddl FROM @handoff_major_ddl;
EXECUTE m4_handoff_major_ddl;
DEALLOCATE PREPARE m4_handoff_major_ddl;

START TRANSACTION;

INSERT INTO m4_handoff_action (handoff_id, action_code, actor_id)
SELECT batch.handoff_id, 'MAJOR_FIELD_ADDED', 'schema-migration'
FROM m4_handoff_batch AS batch
WHERE batch.handoff_status IN ('PREVIEW', 'FROZEN')
  AND EXISTS (SELECT 1 FROM m4_handoff_member AS member
              WHERE member.handoff_id = batch.handoff_id AND (member.admission_major IS NULL OR CHAR_LENGTH(TRIM(member.admission_major)) = 0));

UPDATE m4_handoff_batch AS batch
SET batch.handoff_status = IF(batch.downloaded_at IS NULL, 'VOID', 'NEEDS_CORRECTION')
WHERE batch.handoff_status IN ('PREVIEW', 'FROZEN')
  AND EXISTS (SELECT 1 FROM m4_handoff_member AS member
              WHERE member.handoff_id = batch.handoff_id AND (member.admission_major IS NULL OR CHAR_LENGTH(TRIM(member.admission_major)) = 0));

COMMIT;

DROP TRIGGER IF EXISTS m4_handoff_member_require_major;
DELIMITER //
CREATE TRIGGER m4_handoff_member_require_major
BEFORE INSERT ON m4_handoff_member FOR EACH ROW
BEGIN
    IF NEW.admission_major IS NULL OR CHAR_LENGTH(TRIM(NEW.admission_major)) = 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A valid admission major is required';
    END IF;
END//
DELIMITER ;
