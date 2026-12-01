-- 经人工确认后在 postgraduate_mgmt 执行；不修改共享表和已有业务。
-- 来源：business-research.svg；M1系统设计报告 BP03/BP04、2.3、4.3、5节。
-- 两阶段各自保存材料、导师意见及培养单位结论；M103开题、M104中期。
CREATE TABLE IF NOT EXISTS m1_business_sequence (
    business_code VARCHAR(8) NOT NULL,
    business_year INT NOT NULL,
    current_value INT NOT NULL,
    PRIMARY KEY (business_code, business_year)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS m1_assessment_submission (
    submission_id VARCHAR(32) PRIMARY KEY,
    stage VARCHAR(16) NOT NULL,
    student_id CHAR(20) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    title VARCHAR(300) NOT NULL,
    content_json MEDIUMTEXT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    assessed_on DATE NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_assessment_student (stage, student_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_assessment_material (
    material_id VARCHAR(36) PRIMARY KEY,
    submission_id VARCHAR(32) NOT NULL,
    material_kind VARCHAR(16) NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    media_type VARCHAR(80) NOT NULL,
    file_size INT NOT NULL,
    file_content LONGBLOB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_assessment_material (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_assessment_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_assessment_review (
    review_id VARCHAR(36) PRIMARY KEY,
    review_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
    submission_id VARCHAR(32) NOT NULL,
    actor_id VARCHAR(80) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    action_code VARCHAR(40) NOT NULL,
    opinion VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_assessment_review (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_assessment_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
