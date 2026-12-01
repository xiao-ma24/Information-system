-- 经人工确认后在 postgraduate_mgmt 执行；不修改共享 practice_record 或已有业务记录。
-- 来源：docs/modules/m1/week1/diagrams/business-practice.svg；M1系统设计报告第2、3.2、3.5节。
-- 用户2026-11-26要求三端联动：学生提交多段实践和报告/证明，导师初审，管理员登记整体考核结论。
CREATE TABLE IF NOT EXISTS m1_business_sequence (
    business_code VARCHAR(8) NOT NULL,
    business_year INT NOT NULL,
    current_value INT NOT NULL,
    PRIMARY KEY (business_code, business_year)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS m1_practice_submission (
    submission_id VARCHAR(32) PRIMARY KEY,
    student_id CHAR(20) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    title VARCHAR(300) NOT NULL,
    content_json MEDIUMTEXT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_practice_student (student_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_practice_material (
    material_id VARCHAR(36) PRIMARY KEY,
    submission_id VARCHAR(32) NOT NULL,
    material_kind VARCHAR(16) NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    media_type VARCHAR(80) NOT NULL,
    file_size INT NOT NULL,
    file_content LONGBLOB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_practice_material (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_practice_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_practice_review (
    review_id VARCHAR(36) PRIMARY KEY,
    review_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
    submission_id VARCHAR(32) NOT NULL,
    actor_id VARCHAR(80) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    action_code VARCHAR(40) NOT NULL,
    opinion VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_practice_review (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_practice_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
