-- 用户2026-11-28授权：仅M1独立表；不改共享课程、学籍、选课或成绩表。
-- business-mainline.svg；M1系统设计报告§4.2、§5.4；手册印刷16页第12/14条、33页课程设置。
CREATE TABLE IF NOT EXISTS m1_training_scheme (
    scheme_id VARCHAR(32) PRIMARY KEY,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    major VARCHAR(100) NOT NULL,
    degree_level VARCHAR(20) NOT NULL,
    degree_type VARCHAR(20) NOT NULL,
    version_label VARCHAR(40) NOT NULL,
    content_json LONGTEXT NOT NULL,
    created_by VARCHAR(80) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_training_scheme_version (unit_id,batch_id,major,degree_level,degree_type,version_label)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_plan_student_context (
    student_id VARCHAR(80) PRIMARY KEY,
    degree_level VARCHAR(20),
    degree_type VARCHAR(20),
    verified_by VARCHAR(80),
    verified_at TIMESTAMP NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_personal_training_plan (
    plan_id VARCHAR(32) PRIMARY KEY,
    student_id VARCHAR(80) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    teacher_id VARCHAR(80) NOT NULL,
    scheme_id VARCHAR(32) NOT NULL,
    version_no INT NOT NULL,
    revision INT NOT NULL DEFAULT 0,
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    content_json LONGTEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_personal_plan_version (student_id,version_no),
    INDEX idx_personal_plan_student (student_id,status),
    FOREIGN KEY (scheme_id) REFERENCES m1_training_scheme(scheme_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_plan_history (
    history_id VARCHAR(36) PRIMARY KEY,
    history_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
    plan_id VARCHAR(32) NOT NULL,
    actor_id VARCHAR(80) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    action_code VARCHAR(30) NOT NULL,
    opinion VARCHAR(2000) NOT NULL,
    content_json LONGTEXT NOT NULL,
    revision INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (plan_id) REFERENCES m1_personal_training_plan(plan_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_business_sequence (
    business_code VARCHAR(8) NOT NULL,
    business_year INT NOT NULL,
    current_value INT NOT NULL,
    PRIMARY KEY (business_code,business_year)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
