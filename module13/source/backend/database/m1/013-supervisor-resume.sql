-- 在 postgraduate_mgmt 执行：导师选择申请简历。保留既有申请文字、结果和指导关系。
CREATE TABLE IF NOT EXISTS m1_supervisor_resume (
    application_id VARCHAR(32) PRIMARY KEY,
    file_name VARCHAR(180) NOT NULL,
    media_type VARCHAR(100) NOT NULL,
    file_size INT NOT NULL,
    file_content LONGBLOB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_supervisor_resume_application FOREIGN KEY (application_id)
        REFERENCES m1_supervisor_application(application_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
