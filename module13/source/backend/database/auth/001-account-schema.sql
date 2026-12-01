-- 仅供获授权的本地 MySQL 账号库。先选择已确认的空库再执行。
-- 不创建数据库，不删除/清空已有表，不自动运行；四张表均以 scaffold_auth_ 开头。
CREATE TABLE scaffold_auth_account (
    user_id VARCHAR(80) PRIMARY KEY,
    username VARCHAR(80) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    role VARCHAR(16) NOT NULL,
    business_id VARCHAR(80) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    department VARCHAR(100) NOT NULL,
    major VARCHAR(100),
    phone VARCHAR(40),
    unit_id VARCHAR(80),
    batch_id VARCHAR(80),
    data_source VARCHAR(30) NOT NULL,
    UNIQUE (role, business_id)
) ENGINE=InnoDB;

CREATE TABLE scaffold_auth_permission (
    user_id VARCHAR(80) NOT NULL,
    permission VARCHAR(80) NOT NULL,
    PRIMARY KEY (user_id, permission),
    FOREIGN KEY (user_id) REFERENCES scaffold_auth_account(user_id)
) ENGINE=InnoDB;

CREATE TABLE scaffold_auth_scope (
    user_id VARCHAR(80) NOT NULL,
    module VARCHAR(8) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    PRIMARY KEY (user_id, module, unit_id, batch_id),
    FOREIGN KEY (user_id) REFERENCES scaffold_auth_account(user_id)
) ENGINE=InnoDB;

-- 本阶段仅存虚构验收指导关系；正式学籍/师资来源待对接。
CREATE TABLE scaffold_auth_guidance (
    teacher_id VARCHAR(80) NOT NULL,
    student_id VARCHAR(80) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (teacher_id, student_id)
) ENGINE=InnoDB;
