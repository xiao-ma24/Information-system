-- M3 implementation only. Target: postgraduate_mgmt. Explicit execution, never automatic startup DDL.
-- Sources: M3系统设计报告 §§1,3,4; 三端角色权限与业务分工 §3 M3.
-- Module workflow records, not external student/award/payment master data. No existing tables altered.
CREATE TABLE IF NOT EXISTS m3_application (
 id VARCHAR(36) PRIMARY KEY, student_id VARCHAR(80) NOT NULL, unit_id VARCHAR(80) NOT NULL,
 batch_id VARCHAR(80) NOT NULL, category VARCHAR(20) NOT NULL, project VARCHAR(40) NOT NULL,
 period VARCHAR(80) NOT NULL, rule_ref VARCHAR(300) NOT NULL, statement TEXT NOT NULL,
 status VARCHAR(32) NOT NULL DEFAULT 'DRAFT', result_ref VARCHAR(300),
 test_data BOOLEAN NOT NULL DEFAULT FALSE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(student_id, project, period), CHECK (category IN ('SCHOLARSHIP','HONOR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_material (
 id VARCHAR(36) PRIMARY KEY, application_id VARCHAR(36) NOT NULL, file_name VARCHAR(180) NOT NULL,
 media_type VARCHAR(80) NOT NULL, file_size INT NOT NULL, file_content MEDIUMBLOB NOT NULL,
 active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(application_id) REFERENCES m3_application(id), CHECK (file_size > 0 AND file_size <= 5242880)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_review (
 sequence_no BIGINT AUTO_INCREMENT PRIMARY KEY, id VARCHAR(36) NOT NULL UNIQUE,
 application_id VARCHAR(36) NOT NULL, actor_id VARCHAR(80) NOT NULL, actor_role VARCHAR(16) NOT NULL,
 action VARCHAR(40) NOT NULL, opinion VARCHAR(2000) NOT NULL, evidence_ref VARCHAR(300) NOT NULL,
 snapshot_json TEXT NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(application_id,id), FOREIGN KEY(application_id) REFERENCES m3_application(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_publicity (
 id VARCHAR(36) PRIMARY KEY, period VARCHAR(80) NOT NULL, stage VARCHAR(16) NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, required_days INT NOT NULL,
 calendar_ref VARCHAR(300) NOT NULL, notice_ref VARCHAR(300) NOT NULL,
 calendar_json TEXT NOT NULL, closed BOOLEAN NOT NULL DEFAULT FALSE,
 closure_ref VARCHAR(300), actor_id VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CHECK(ends_on >= starts_on), CHECK(required_days >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_publicity_member (
 publicity_id VARCHAR(36) NOT NULL, application_id VARCHAR(36) NOT NULL, review_id VARCHAR(36) NOT NULL,
 PRIMARY KEY(publicity_id,application_id), FOREIGN KEY(publicity_id) REFERENCES m3_publicity(id),
 FOREIGN KEY(application_id,review_id) REFERENCES m3_review(application_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_handover (
 id VARCHAR(36) PRIMARY KEY, resource_type VARCHAR(20) NOT NULL,
 recipient VARCHAR(200) NOT NULL, channel VARCHAR(100) NOT NULL, evidence_ref VARCHAR(300) NOT NULL,
 actor_id VARCHAR(80) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_handover_member (
 handover_id VARCHAR(36) NOT NULL, resource_id VARCHAR(36) NOT NULL, basis_ref VARCHAR(300) NOT NULL,
 amount DECIMAL(12,2), PRIMARY KEY(handover_id,resource_id),
 FOREIGN KEY(handover_id) REFERENCES m3_handover(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_grant (
 id VARCHAR(36) PRIMARY KEY, student_id VARCHAR(80) NOT NULL, unit_id VARCHAR(80) NOT NULL,
 batch_id VARCHAR(80) NOT NULL, period VARCHAR(80) NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, amount DECIMAL(12,2),
 eligibility VARCHAR(20) NOT NULL, evidence_ref VARCHAR(300) NOT NULL, reason VARCHAR(2000) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', revision INT NOT NULL DEFAULT 1,
 test_data BOOLEAN NOT NULL DEFAULT FALSE, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(student_id,period), CHECK(ends_on >= starts_on), CHECK(amount IS NULL OR amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_grant_change (
 sequence_no BIGINT AUTO_INCREMENT PRIMARY KEY, grant_id VARCHAR(36) NOT NULL,
 revision INT NOT NULL, snapshot_json TEXT NOT NULL, actor_id VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(grant_id,revision), FOREIGN KEY(grant_id) REFERENCES m3_grant(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_job (
 id VARCHAR(36) PRIMARY KEY, kind VARCHAR(16) NOT NULL, title VARCHAR(160) NOT NULL,
 owner_id VARCHAR(80) NOT NULL, unit_id VARCHAR(80) NOT NULL, batch_id VARCHAR(80) NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, capacity INT NOT NULL,
 requirements VARCHAR(2000) NOT NULL, source_ref VARCHAR(300) NOT NULL,
 open BOOLEAN NOT NULL DEFAULT TRUE, test_data BOOLEAN NOT NULL DEFAULT FALSE,
 CHECK(ends_on >= starts_on), CHECK(capacity > 0), CHECK(kind IN ('TEACHING','ADMIN','RESEARCH'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_appointment (
 id VARCHAR(36) PRIMARY KEY, job_id VARCHAR(36) NOT NULL,
 student_id VARCHAR(80) NOT NULL, unit_id VARCHAR(80) NOT NULL, batch_id VARCHAR(80) NOT NULL,
 attempt_no INT NOT NULL DEFAULT 1,
 statement VARCHAR(2000) NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'APPLIED',
 decision_opinion VARCHAR(2000), decision_ref VARCHAR(300), decision_actor VARCHAR(80),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT uq_m3_appointment_attempt UNIQUE(job_id,student_id,attempt_no),
 CHECK(attempt_no > 0), FOREIGN KEY(job_id) REFERENCES m3_job(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_assessment (
 id VARCHAR(36) PRIMARY KEY, appointment_id VARCHAR(36) NOT NULL, period VARCHAR(80) NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, passed BOOLEAN NOT NULL,
 opinion VARCHAR(2000) NOT NULL, evidence_ref VARCHAR(300) NOT NULL, actor_id VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(appointment_id,period), FOREIGN KEY(appointment_id) REFERENCES m3_appointment(id),
 CHECK(ends_on >= starts_on)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_allowance (
 id VARCHAR(36) PRIMARY KEY, assessment_id VARCHAR(36) NOT NULL UNIQUE,
 amount DECIMAL(12,2) NOT NULL, evidence_ref VARCHAR(300) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED', actor_id VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(assessment_id) REFERENCES m3_assessment(id), CHECK(amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_other_program (
 id VARCHAR(36) PRIMARY KEY, title VARCHAR(160) NOT NULL, unit_id VARCHAR(80) NOT NULL,
 batch_id VARCHAR(80) NOT NULL, period VARCHAR(80) NOT NULL, requirements VARCHAR(2000) NOT NULL,
 missing_rules VARCHAR(2000) NOT NULL, source_ref VARCHAR(300) NOT NULL,
 test_data BOOLEAN NOT NULL DEFAULT FALSE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_other_result (
 id VARCHAR(36) PRIMARY KEY, program_id VARCHAR(36) NOT NULL, student_id VARCHAR(80) NOT NULL,
 result VARCHAR(2000) NOT NULL, source_ref VARCHAR(300) NOT NULL,
 test_data BOOLEAN NOT NULL DEFAULT FALSE, UNIQUE(program_id,student_id),
 FOREIGN KEY(program_id) REFERENCES m3_other_program(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- Payment is a source receipt reference, never generated by handover or allowance confirmation.
CREATE TABLE IF NOT EXISTS m3_payment_reference (
 id VARCHAR(36) PRIMARY KEY, resource_type VARCHAR(20) NOT NULL, resource_id VARCHAR(36) NOT NULL,
 basis_ref VARCHAR(300) NOT NULL, receipt_ref VARCHAR(300) NOT NULL UNIQUE, amount DECIMAL(12,2) NOT NULL,
 paid_on DATE NOT NULL, source_ref VARCHAR(300) NOT NULL, actor_id VARCHAR(80) NOT NULL,
 test_data BOOLEAN NOT NULL DEFAULT FALSE, CHECK(amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
