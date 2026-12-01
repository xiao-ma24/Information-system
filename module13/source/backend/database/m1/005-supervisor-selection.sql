-- 经确认后在postgraduate_mgmt执行。导师选择与申请历史；不改student_mentor共享表。
-- student_mentor的mentor_user_id尚未对接统一身份，不把工号写进该字段。
-- 已有本地课堂指导关系保留；本流程确认的新关系存云库，并供公共指导权限查询复用。
CREATE TABLE IF NOT EXISTS m1_supervisor_selection (
    student_id VARCHAR(80) PRIMARY KEY,
    teacher_id VARCHAR(80),
    confirmed_at TIMESTAMP NULL,
    INDEX idx_selection_teacher (teacher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS m1_supervisor_application (
    application_id VARCHAR(32) PRIMARY KEY,
    student_id VARCHAR(80) NOT NULL,
    student_name VARCHAR(80) NOT NULL,
    department VARCHAR(100) NOT NULL,
    major VARCHAR(100) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    teacher_id VARCHAR(80) NOT NULL,
    teacher_name VARCHAR(80) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    status VARCHAR(16) NOT NULL,
    opinion VARCHAR(1000) NOT NULL DEFAULT '',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP NULL,
    INDEX idx_supervisor_application_teacher (teacher_id, status),
    INDEX idx_supervisor_application_student (student_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
