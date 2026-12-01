CREATE TABLE IF NOT EXISTS grad_m2_submission_file (
    file_id VARCHAR(50) PRIMARY KEY,
    thesis_id VARCHAR(50) NOT NULL,
    purpose VARCHAR(30) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    media_type VARCHAR(100) NOT NULL,
    size_bytes INT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    submitted_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    submitted_by VARCHAR(80) NOT NULL,
    file_content MEDIUMBLOB NOT NULL,
    KEY ix_file_case (thesis_id, submitted_at),
    FOREIGN KEY (thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
