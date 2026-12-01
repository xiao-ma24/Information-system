-- 用于单独的空联调库。列来自交付后端的读写映射。
CREATE TABLE rsr_project (
    project_id VARCHAR(64) PRIMARY KEY,
    project_name VARCHAR(300),
    project_category VARCHAR(20),
    project_status VARCHAR(20),
    college_id VARCHAR(32),
    leader_emp_id VARCHAR(64),
    emp_id VARCHAR(64),
    org_id VARCHAR(32),
    security_level VARCHAR(10),
    total_fund DECIMAL(18, 2),
    approved_date DATE,
    valid_from DATE,
    valid_to DATE,
    created_at DATETIME,
    close_status VARCHAR(20),
    lx_jl VARCHAR(200),
    project_date_range VARCHAR(32),
    meta_json JSON
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rsr_project_member (
    cg_id VARCHAR(64) PRIMARY KEY,
    cg_lx VARCHAR(20),
    cg_mc VARCHAR(300),
    cl_bz VARCHAR(100),
    doi VARCHAR(255),
    owner_emp_id VARCHAR(64),
    project_id VARCHAR(64),
    rd_dj VARCHAR(20),
    security_level VARCHAR(10),
    sh_zt VARCHAR(20),
    zz_list VARCHAR(200),
    meta_json JSON
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rsr_attachment (
    arrival_id VARCHAR(64) PRIMARY KEY,
    project_id VARCHAR(64),
    amount DECIMAL(18, 2),
    arrival_date DATE,
    claim_status VARCHAR(20),
    finance_batch_no VARCHAR(64),
    fund_year INT,
    security_level VARCHAR(10),
    source_unit VARCHAR(255),
    tz_id VARCHAR(66),
    voucher_no VARCHAR(100),
    meta_json JSON
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rsr_project_close (
    expense_id VARCHAR(64) PRIMARY KEY,
    project_id VARCHAR(64),
    amount DECIMAL(18, 2),
    created_by_emp_id VARCHAR(64),
    expense_date DATE,
    expense_status VARCHAR(20),
    fund_year INT,
    purpose TEXT,
    security_level VARCHAR(10),
    subject_code VARCHAR(20),
    voucher_no VARCHAR(100),
    meta_json JSON
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rsr_award (
    process_id BIGINT PRIMARY KEY,
    project_id VARCHAR(64),
    apply_content TEXT,
    apply_emp_id VARCHAR(64),
    approval_id VARCHAR(64),
    new_end_date DATE,
    old_end_date DATE,
    process_result VARCHAR(20),
    process_type VARCHAR(20),
    security_level VARCHAR(10),
    submitted_at DATETIME,
    meta_json JSON
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rsr_project_achievement (
    project_id VARCHAR(64),
    cl_lx VARCHAR(20),
    cl_pc VARCHAR(40),
    jy_jg VARCHAR(24),
    submitted_at DATETIME,
    wj_id VARCHAR(255),
    meta_json JSON,
    PRIMARY KEY (project_id, cl_lx)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE VIEW rsr_achievement AS
    SELECT a.*, p.college_id FROM rsr_project_member a LEFT JOIN rsr_project p ON p.project_id = a.project_id;

CREATE VIEW rsr_project_fund AS
    SELECT tz_id, project_id, SUM(amount) AS amount FROM rsr_attachment GROUP BY tz_id, project_id;
