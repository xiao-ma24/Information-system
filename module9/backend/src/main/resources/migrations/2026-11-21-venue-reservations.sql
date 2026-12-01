-- Run while application writes are stopped. Back up the database first.
-- SELECT result sets list unresolved references and overlapping active reservations.
-- MySQL DDL auto-commits. After interruption, fix the cause and rerun; do not assume rollback.
DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_venue_20261121$$
CREATE PROCEDURE migrate_venue_20261121()
BEGIN
    DECLARE issue_count BIGINT DEFAULT 0;
    DROP TEMPORARY TABLE IF EXISTS venue_migration_resolved;
    IF EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='reservation' AND column_name='lab_id') THEN
        CREATE TEMPORARY TABLE venue_migration_resolved AS SELECT r.id,COALESCE(r.lab_id,e.lab_id) AS lab_id,r.date,r.start_time,r.end_time,r.status
            FROM reservation r LEFT JOIN equipment e ON e.id=r.equipment_id;
    ELSE
        CREATE TEMPORARY TABLE venue_migration_resolved AS SELECT r.id,e.lab_id,r.date,r.start_time,r.end_time,r.status
            FROM reservation r LEFT JOIN equipment e ON e.id=r.equipment_id;
    END IF;
    SELECT 'MISSING_LAB' AS issue,r.id FROM venue_migration_resolved r LEFT JOIN lab l ON l.id=r.lab_id WHERE l.id IS NULL;
    SELECT COUNT(*) INTO issue_count FROM venue_migration_resolved r LEFT JOIN lab l ON l.id=r.lab_id WHERE l.id IS NULL;
    SELECT 'INVALID_INTERVAL' AS issue,id FROM venue_migration_resolved
        WHERE start_time NOT REGEXP '^([01][0-9]|2[0-3]):[0-5][0-9]$' OR end_time NOT REGEXP '^([01][0-9]|2[0-3]):[0-5][0-9]$' OR start_time>=end_time;
    SELECT issue_count+COUNT(*) INTO issue_count FROM venue_migration_resolved
        WHERE start_time NOT REGEXP '^([01][0-9]|2[0-3]):[0-5][0-9]$' OR end_time NOT REGEXP '^([01][0-9]|2[0-3]):[0-5][0-9]$' OR start_time>=end_time;
    -- MySQL cannot reopen one temporary table twice in a self join: copy it for preflight.
    DROP TEMPORARY TABLE IF EXISTS venue_migration_compare;
    CREATE TEMPORARY TABLE venue_migration_compare AS SELECT * FROM venue_migration_resolved;
    SELECT 'OVERLAPPING_ACTIVE' AS issue,a.id AS first_id,b.id AS second_id FROM venue_migration_resolved a JOIN venue_migration_compare b
        ON a.id<b.id AND a.lab_id=b.lab_id AND a.date=b.date AND a.start_time<b.end_time AND a.end_time>b.start_time
        WHERE a.status IN ('pending','approved','in-use') AND b.status IN ('pending','approved','in-use');
    SELECT issue_count+COUNT(*) INTO issue_count FROM venue_migration_resolved a JOIN venue_migration_compare b
        ON a.id<b.id AND a.lab_id=b.lab_id AND a.date=b.date AND a.start_time<b.end_time AND a.end_time>b.start_time
        WHERE a.status IN ('pending','approved','in-use') AND b.status IN ('pending','approved','in-use');
    SELECT 'ORPHAN_USAGE' AS issue,u.id FROM usage_record u LEFT JOIN venue_migration_resolved r ON r.id=u.reservation_id WHERE r.id IS NULL;
    SELECT issue_count+COUNT(*) INTO issue_count FROM usage_record u LEFT JOIN venue_migration_resolved r ON r.id=u.reservation_id WHERE r.id IS NULL;
    IF issue_count>0 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Venue migration stopped: resolve reported legacy conflicts first'; END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='lab' AND column_name='lab_type') THEN ALTER TABLE lab ADD COLUMN lab_type VARCHAR(20) NOT NULL DEFAULT 'shared'; END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_user' AND column_name='grade') THEN ALTER TABLE sys_user ADD COLUMN grade TINYINT NULL; END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_user' AND column_name='booking_permission') THEN ALTER TABLE sys_user ADD COLUMN booking_permission TINYINT(1) NOT NULL DEFAULT 0; END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='reservation' AND column_name='lab_id') THEN ALTER TABLE reservation ADD COLUMN lab_id BIGINT NULL; END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='reservation' AND column_name='source_type') THEN ALTER TABLE reservation ADD COLUMN source_type VARCHAR(20) NULL; END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='reservation' AND column_name='course_name') THEN ALTER TABLE reservation ADD COLUMN course_name VARCHAR(100) NULL; END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='reservation' AND column_name='course_teacher') THEN ALTER TABLE reservation ADD COLUMN course_teacher VARCHAR(50) NULL; END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='reservation' AND column_name='week_no') THEN ALTER TABLE reservation ADD COLUMN week_no INT NULL; END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='usage_record' AND column_name='lab_id') THEN ALTER TABLE usage_record ADD COLUMN lab_id BIGINT NULL; END IF;
    UPDATE reservation r JOIN venue_migration_resolved v ON v.id=r.id SET r.lab_id=v.lab_id WHERE r.lab_id IS NULL;
    UPDATE reservation r LEFT JOIN sys_user u ON u.id=r.user_id SET r.source_type=CASE WHEN u.role IN ('teacher','admin') THEN 'teacher' ELSE 'student' END WHERE r.source_type IS NULL;
    UPDATE usage_record u JOIN reservation r ON r.id=u.reservation_id SET u.lab_id=r.lab_id WHERE u.lab_id IS NULL;
    ALTER TABLE reservation MODIFY lab_id BIGINT NOT NULL, MODIFY source_type VARCHAR(20) NOT NULL, MODIFY equipment_id BIGINT NULL;
    ALTER TABLE usage_record MODIFY lab_id BIGINT NOT NULL, MODIFY equipment_id BIGINT NULL;
    IF EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='reservation' AND index_name='uk_reservation_active_slot') THEN
        ALTER TABLE reservation DROP INDEX uk_reservation_active_slot;
    END IF;
    ALTER TABLE reservation ADD UNIQUE KEY uk_reservation_active_slot(lab_id,date,start_time,end_time,active_slot_lock);
    IF NOT EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='reservation' AND index_name='idx_lab_date') THEN
        ALTER TABLE reservation ADD INDEX idx_lab_date(lab_id,date,status);
    END IF;
CREATE TABLE IF NOT EXISTS lab_closure (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    lab_id BIGINT NOT NULL,
    start_at DATETIME NOT NULL,
    end_at DATETIME NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'active',
    created_by BIGINT NOT NULL,
    cancelled_by BIGINT NULL,
    cancelled_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_closure_lab_time(lab_id,status,start_at,end_at),
    CHECK(start_at < end_at),
    CHECK(status IN ('active','cancelled'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

    DROP TEMPORARY TABLE venue_migration_compare;
    DROP TEMPORARY TABLE venue_migration_resolved;
END$$
CALL migrate_venue_20261121()$$
DROP PROCEDURE migrate_venue_20261121$$
DELIMITER ;
