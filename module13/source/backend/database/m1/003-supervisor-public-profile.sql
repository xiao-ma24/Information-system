-- M1导师公开资料快照；只提供查询，不维护教师档案、招生资格或指导关系。
-- 来源：docs/03-week3-implementation/三端角色权限与业务分工.md，M1及公开信息边界。
-- 在postgraduate_mgmt中经确认后手动执行；不自动运行，不修改其他组表。
CREATE TABLE IF NOT EXISTS m1_supervisor_public_profile (
    teacher_id VARCHAR(80) PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    department VARCHAR(100) NOT NULL,
    major VARCHAR(100) NOT NULL,
    title VARCHAR(40) NOT NULL,
    supervisor_type VARCHAR(40) NOT NULL,
    research_directions VARCHAR(500) NOT NULL,
    email VARCHAR(120) NOT NULL,
    phone VARCHAR(40) NOT NULL,
    office VARCHAR(120) NOT NULL,
    introduction TEXT NOT NULL,
    published BOOLEAN NOT NULL DEFAULT FALSE,
    source VARCHAR(80) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_supervisor_published (published, teacher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
