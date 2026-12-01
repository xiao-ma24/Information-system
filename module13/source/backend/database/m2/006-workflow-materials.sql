-- 依据第一周分析报告 §2.2.1、§2.2.4，按正式申请轮次和修改轮次归档。
CREATE TABLE IF NOT EXISTS grad_m2_recommendation (
    application_id VARCHAR(50) NOT NULL,
    round_no INT NOT NULL,
    batch_code VARCHAR(200) NOT NULL,
    recommended_by VARCHAR(80) NOT NULL,
    opinion TEXT NOT NULL,
    recommended_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (application_id, round_no),
    FOREIGN KEY (application_id, round_no) REFERENCES grad_m2_thesis_submission(application_id, round_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS grad_m2_revision_feedback_file (
    revision_id VARCHAR(50) PRIMARY KEY,
    file_id VARCHAR(50) NOT NULL UNIQUE,
    FOREIGN KEY (revision_id) REFERENCES grad_m2_revision(revision_id),
    FOREIGN KEY (file_id) REFERENCES grad_m2_submission_file(file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
