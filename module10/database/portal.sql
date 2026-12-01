-- 应用于已经具备 M10 业务表的科研库。
CREATE TABLE IF NOT EXISTS m10_campus_identity (
    login_name VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin PRIMARY KEY,
    employee_id VARCHAR(64) NOT NULL,
    role_code VARCHAR(32) NOT NULL,
    college VARCHAR(128) NOT NULL,
    department VARCHAR(128) NOT NULL DEFAULT '',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_m10_campus_role CHECK (role_code IN
        ('TEACHER', 'COLLEGE_SECRETARY', 'RESEARCH_ADMIN', 'TRANSFER_REVIEWER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS m10_state_revision (
    id TINYINT PRIMARY KEY,
    revision BIGINT NOT NULL
) ENGINE=InnoDB;

INSERT IGNORE INTO m10_state_revision (id, revision) VALUES (1, 0);
