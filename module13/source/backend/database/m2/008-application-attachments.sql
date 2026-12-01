-- 保留原申请轮次的 supplement_id；新申请按件关联到提交快照。
CREATE TABLE IF NOT EXISTS grad_m2_application_attachment (
    application_id VARCHAR(50) NOT NULL,
    round_no INT NOT NULL,
    position_no INT NOT NULL,
    file_id VARCHAR(50) NOT NULL UNIQUE,
    PRIMARY KEY (application_id, round_no, position_no),
    FOREIGN KEY (application_id, round_no) REFERENCES grad_m2_form_header(application_id, round_no),
    FOREIGN KEY (file_id) REFERENCES grad_m2_submission_file(file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
