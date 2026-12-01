-- 学术活动、期刊论文、会议论文共用申报流程；不会改动原活动事实表。
-- 来源：business-academic-classified.svg；用户2026-11-25指定的导师审核、管理端确认流程。
-- 在云业务库执行001后执行本文件，可重复执行；原记录迁为草稿，不伪造审核结果。
CREATE TABLE IF NOT EXISTS m1_academic_submission (
    submission_id VARCHAR(32) PRIMARY KEY,
    student_id CHAR(20) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    category VARCHAR(40) NOT NULL,
    title VARCHAR(300) NOT NULL,
    content_json TEXT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    recognized_activity BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_submission_student (student_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_academic_material (
    material_id VARCHAR(36) PRIMARY KEY,
    submission_id VARCHAR(32) NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    media_type VARCHAR(80) NOT NULL,
    file_size INT NOT NULL,
    file_content LONGBLOB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_material_submission (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_academic_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_academic_review (
    review_id VARCHAR(36) PRIMARY KEY,
    review_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
    submission_id VARCHAR(32) NOT NULL,
    actor_id VARCHAR(80) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    action_code VARCHAR(40) NOT NULL,
    opinion VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_review_submission (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_academic_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO m1_academic_submission
 (submission_id, student_id, unit_id, batch_id, category, title, content_json, created_at, updated_at)
SELECT a.activity_record_id, a.student_id, a.unit_id, a.batch_id, 'ACTIVITY', a.activity_title,
 JSON_OBJECT('category','ACTIVITY','title',a.activity_title,'occurredOn',DATE_FORMAT(a.activity_date,'%Y-%m-%d'),
 'summary',a.record_text,'activityType',a.activity_type,'participationRole',a.participation_role,
 'languageCode',COALESCE(a.language_code,'UNKNOWN')),
 a.created_at, a.updated_at FROM academic_activity_record a
WHERE NOT EXISTS (SELECT 1 FROM m1_academic_submission s WHERE s.submission_id = a.activity_record_id);
