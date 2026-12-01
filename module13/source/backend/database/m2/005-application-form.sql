-- 为每次申请保存当时的中文题目、事项和补充材料；英文题目、类型、来源及关键词复用 001 中的轮次表。
CREATE TABLE IF NOT EXISTS grad_m2_form_header (
    application_id VARCHAR(50) NOT NULL,
    round_no INT NOT NULL,
    form_kind VARCHAR(30) NOT NULL,
    filed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    title_zh VARCHAR(500) NOT NULL,
    degree_level VARCHAR(10),
    supplement_id VARCHAR(50),
    PRIMARY KEY(application_id,round_no),
    FOREIGN KEY(application_id,round_no) REFERENCES grad_m2_thesis_submission(application_id,round_no),
    FOREIGN KEY(supplement_id) REFERENCES grad_m2_submission_file(file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS grad_m2_form_draft (
    student_id CHAR(20) NOT NULL,
    scope_key VARCHAR(150) NOT NULL,
    form_data JSON NOT NULL,
    saved_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(student_id,scope_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
