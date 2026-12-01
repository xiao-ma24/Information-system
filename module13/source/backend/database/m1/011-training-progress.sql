-- 用户授权的M1增量；来源business-progress、dfd-progress及M1系统设计报告§4.4。
-- 独立保存核对快照和补正，不改成绩、计划、考核原始事实。可重复执行。
CREATE TABLE IF NOT EXISTS m1_progress_rule (
 rule_id VARCHAR(36) PRIMARY KEY, scheme_id VARCHAR(36) NOT NULL,
 content_json MEDIUMTEXT NOT NULL, created_by VARCHAR(80) NOT NULL,
 rule_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_progress_rule (scheme_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_course_evidence (
 evidence_id VARCHAR(36) PRIMARY KEY, student_id CHAR(20) NOT NULL,
 unit_id VARCHAR(80) NOT NULL, batch_id VARCHAR(80) NOT NULL,
 content_json MEDIUMTEXT NOT NULL, created_by VARCHAR(80) NOT NULL,
 evidence_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_progress_evidence (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_check (
 check_id VARCHAR(32) PRIMARY KEY, student_id CHAR(20) NOT NULL,
 unit_id VARCHAR(80) NOT NULL, batch_id VARCHAR(80) NOT NULL,
 version_no INT NOT NULL, revision INT NOT NULL DEFAULT 0,
 previous_id VARCHAR(32) NULL, status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
 fingerprint VARCHAR(64) NOT NULL, content_json MEDIUMTEXT NOT NULL,
 review_json MEDIUMTEXT NULL, created_by VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_progress_version (student_id,version_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_correction (
 correction_id VARCHAR(36) PRIMARY KEY, check_id VARCHAR(32) NOT NULL,
 item_code VARCHAR(100) NOT NULL, explanation VARCHAR(4000) NOT NULL,
 status VARCHAR(24) NOT NULL DEFAULT 'DRAFT', revision INT NOT NULL DEFAULT 0,
 created_by VARCHAR(80) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (check_id) REFERENCES m1_progress_check(check_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_material (
 material_id VARCHAR(36) PRIMARY KEY, correction_id VARCHAR(36) NOT NULL,
 file_name VARCHAR(180) NOT NULL, media_type VARCHAR(80) NOT NULL,
 file_size INT NOT NULL, file_content LONGBLOB NOT NULL,
 FOREIGN KEY (correction_id) REFERENCES m1_progress_correction(correction_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_event (
 event_id VARCHAR(36) PRIMARY KEY, check_id VARCHAR(32) NOT NULL,
 correction_id VARCHAR(36) NULL, actor_id VARCHAR(80) NOT NULL,
 actor_role VARCHAR(20) NOT NULL, action_code VARCHAR(32) NOT NULL,
 opinion VARCHAR(4000) NOT NULL, event_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (check_id) REFERENCES m1_progress_check(check_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
