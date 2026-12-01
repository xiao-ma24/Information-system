-- Core field definitions follow the physical tables in sections 3.4.8 and 3.4.9.
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE t_org (
  org_id CHAR(6) PRIMARY KEY,
  org_name VARCHAR(40) NOT NULL,
  parent_id CHAR(6),
  leader VARCHAR(30),
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  lock_version INT NOT NULL DEFAULT 0,
  FOREIGN KEY (parent_id) REFERENCES t_org(org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_employee (
  emp_id CHAR(10) PRIMARY KEY,
  emp_name VARCHAR(30) NOT NULL,
  id_card VARBINARY(512) NOT NULL,
  org_id CHAR(6) NOT NULL,
  post_type CHAR(2) NOT NULL,
  post_level CHAR(4),
  title_code CHAR(4),
  edu_level VARCHAR(10),
  work_date DATE NOT NULL,
  emp_status CHAR(2) NOT NULL,
  phone VARCHAR(20),
  salary DECIMAL(10,2),
  birth_date DATE,
  teacher_type CHAR(2),
  id_lookup CHAR(64) NOT NULL UNIQUE,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  lock_version INT NOT NULL DEFAULT 0,
  FOREIGN KEY (org_id) REFERENCES t_org(org_id),
  CHECK (salary >= 0),
  CHECK (post_type IN ('01','02','03','04')),
  CHECK (emp_status IN ('01','04','05')),
  CHECK (teacher_type IN ('01','02','03'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_user (
  user_id CHAR(10) PRIMARY KEY,
  login_name VARCHAR(30) NOT NULL UNIQUE,
  pwd_hash VARCHAR(255),
  role_code CHAR(6) NOT NULL,
  user_status CHAR(2) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  lock_version INT NOT NULL DEFAULT 0,
  FOREIGN KEY (user_id) REFERENCES t_employee(emp_id),
  CHECK (user_status IN ('00','01','02'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_user_scope (
  scope_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id CHAR(10) NOT NULL,
  role_code VARCHAR(12) NOT NULL,
  scope_mode VARCHAR(8) NOT NULL,
  org_scope CHAR(6),
  valid_from DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  valid_to DATETIME(3),
  created_by CHAR(10),
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  FOREIGN KEY (user_id) REFERENCES t_user(user_id),
  FOREIGN KEY (org_scope) REFERENCES t_org(org_id),
  INDEX ix_scope_actor (user_id, valid_from, valid_to),
  CHECK (scope_mode IN ('SELF','ORG','TREE','ALL')),
  CHECK ((scope_mode IN ('ORG','TREE')) = (org_scope IS NOT NULL)),
  CHECK (valid_to IS NULL OR valid_to >= valid_from)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_dict (
  dict_type VARCHAR(24) NOT NULL,
  code VARCHAR(24) NOT NULL,
  name VARCHAR(60) NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  sort_order INT NOT NULL DEFAULT 0,
  valid_from DATE,
  valid_to DATE,
  PRIMARY KEY (dict_type, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_rule (
  rule_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  rule_type VARCHAR(20) NOT NULL,
  version_no VARCHAR(20) NOT NULL UNIQUE,
  effective_from DATE NOT NULL,
  payload JSON NOT NULL,
  published_by CHAR(10),
  published_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  schema_version INT NOT NULL DEFAULT 1,
  is_demo BOOLEAN NOT NULL DEFAULT TRUE,
  FOREIGN KEY (published_by) REFERENCES t_user(user_id),
  INDEX ix_rule_effective (rule_type, effective_from, rule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_code_seq (
  prefix VARCHAR(8) NOT NULL,
  period VARCHAR(8) NOT NULL,
  last_seq BIGINT NOT NULL DEFAULT 0,
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (prefix, period)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_case (
  case_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  biz_type VARCHAR(16) NOT NULL,
  biz_id VARCHAR(40) NOT NULL,
  emp_id CHAR(10) NOT NULL,
  org_id CHAR(6) NOT NULL,
  current_node VARCHAR(16),
  status VARCHAR(24) NOT NULL,
  expected_version INT NOT NULL DEFAULT 0,
  payload JSON NOT NULL,
  rule_id BIGINT,
  opened_by CHAR(10) NOT NULL,
  request_key VARCHAR(64),
  request_digest CHAR(64),
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE (biz_type,biz_id),
  UNIQUE (opened_by,request_key),
  INDEX ix_case_status (status,current_node),
  INDEX ix_case_emp (emp_id,created_at),
  INDEX ix_case_org (org_id,biz_type,created_at),
  FOREIGN KEY (emp_id) REFERENCES t_employee(emp_id),
  FOREIGN KEY (org_id) REFERENCES t_org(org_id),
  FOREIGN KEY (opened_by) REFERENCES t_user(user_id),
  FOREIGN KEY (rule_id) REFERENCES t_rule(rule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_case_action (
  action_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  case_id BIGINT NOT NULL,
  action_code VARCHAR(24) NOT NULL,
  operator_id CHAR(10),
  opinion VARCHAR(500),
  acted_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  from_status VARCHAR(24),
  to_status VARCHAR(24) NOT NULL,
  request_key VARCHAR(64),
  request_digest CHAR(64),
  result_version INT NOT NULL,
  evidence JSON,
  UNIQUE (case_id,request_key),
  FOREIGN KEY (case_id) REFERENCES t_case(case_id),
  FOREIGN KEY (operator_id) REFERENCES t_user(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_attachment (
  attachment_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  case_id BIGINT NOT NULL,
  file_name VARCHAR(180) NOT NULL,
  storage_key CHAR(36) NOT NULL UNIQUE,
  sha256 CHAR(64) NOT NULL,
  scan_status VARCHAR(16) NOT NULL,
  media_type VARCHAR(80) NOT NULL,
  byte_size INT NOT NULL,
  uploaded_by CHAR(10) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  UNIQUE (case_id,sha256),
  FOREIGN KEY (case_id) REFERENCES t_case(case_id),
  FOREIGN KEY (uploaded_by) REFERENCES t_user(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_snapshot (
  snapshot_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  source_system VARCHAR(30) NOT NULL,
  source_record VARCHAR(72) NOT NULL,
  source_version VARCHAR(20) NOT NULL,
  sequence_no INT NOT NULL,
  emp_id CHAR(10) NOT NULL,
  source_period CHAR(4) NOT NULL,
  metric_code VARCHAR(16) NOT NULL,
  payload JSON NOT NULL,
  digest CHAR(64) NOT NULL,
  acquired_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  schema_version INT NOT NULL DEFAULT 1,
  supersedes_id BIGINT,
  UNIQUE (source_system, source_record, sequence_no),
  UNIQUE (emp_id,source_period,metric_code,sequence_no),
  FOREIGN KEY (emp_id) REFERENCES t_employee(emp_id),
  FOREIGN KEY (supersedes_id) REFERENCES t_snapshot(snapshot_id),
  CHECK (sequence_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_assess_batch (
  batch_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  batch_no VARCHAR(12) NOT NULL UNIQUE,
  assess_year CHAR(4) NOT NULL,
  rule_id BIGINT NOT NULL,
  org_id CHAR(6) NOT NULL,
  quota_a INT NOT NULL,
  roster_frozen BOOLEAN NOT NULL,
  roster_size INT NOT NULL,
  status VARCHAR(16) NOT NULL,
  created_by CHAR(10) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  lock_version INT NOT NULL DEFAULT 0,
  FOREIGN KEY (rule_id) REFERENCES t_rule(rule_id),
  FOREIGN KEY (org_id) REFERENCES t_org(org_id),
  FOREIGN KEY (created_by) REFERENCES t_user(user_id),
  UNIQUE (assess_year,org_id),
  CHECK (quota_a >= 0 AND quota_a <= roster_size)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_leave (
  leave_id VARCHAR(16) PRIMARY KEY,
  emp_id CHAR(10) NOT NULL,
  leave_type CHAR(4) NOT NULL,
  start_time DATETIME NOT NULL,
  end_time DATETIME NOT NULL,
  days DECIMAL(4,1) NOT NULL,
  reason VARCHAR(200) NOT NULL,
  approve_level CHAR(2) NOT NULL,
  leave_status CHAR(6) NOT NULL,
  back_date DATE,
  actual_days DECIMAL(4,1),
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  lock_version INT NOT NULL DEFAULT 0,
  FOREIGN KEY (emp_id) REFERENCES t_employee(emp_id),
  INDEX ix_leave_emp_period (emp_id,start_time,end_time),
  CHECK (end_time > start_time),
  CHECK (days > 0 AND days <= 999.5 AND MOD(days * 2,1) = 0),
  CHECK (actual_days >= 0 AND actual_days <= days AND MOD(actual_days * 2,1) = 0),
  CHECK (leave_status IN ('SUBMIT','APPR','CLOSED','RETURN','CANCEL','REJECT')),
  CHECK (leave_status <> 'CLOSED' OR (back_date IS NOT NULL AND actual_days IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_training (
  train_id VARCHAR(12) PRIMARY KEY,
  emp_id CHAR(10) NOT NULL,
  train_name VARCHAR(60) NOT NULL,
  train_type CHAR(4) NOT NULL,
  start_date DATE NOT NULL,
  real_hour DECIMAL(4,1) NOT NULL DEFAULT 0,
  finish_flag CHAR(1) NOT NULL DEFAULT '0',
  finish_date DATE,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  lock_version INT NOT NULL DEFAULT 0,
  FOREIGN KEY (emp_id) REFERENCES t_employee(emp_id),
  UNIQUE (emp_id,train_name,train_type,start_date),
  INDEX ix_training_emp_finish (emp_id,finish_date),
  CHECK (real_hour >= 0 AND real_hour <= 999.5),
  CHECK ((finish_flag = '0' AND finish_date IS NULL AND real_hour = 0)
         OR (finish_flag = '1' AND finish_date IS NOT NULL AND finish_date >= start_date))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_abroad (
  abroad_id VARCHAR(16) PRIMARY KEY,
  emp_id CHAR(10) NOT NULL,
  abroad_type CHAR(4) NOT NULL,
  country VARCHAR(30) NOT NULL,
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  approve_doc VARCHAR(30),
  apply_status CHAR(6) NOT NULL,
  actual_back_date DATE,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  lock_version INT NOT NULL DEFAULT 0,
  FOREIGN KEY (emp_id) REFERENCES t_employee(emp_id),
  INDEX ix_abroad_due (apply_status,end_date),
  CHECK (end_date >= start_date),
  CHECK (actual_back_date >= start_date),
  CHECK (apply_status IN ('SUBMIT','APPR','OUT','BACK','RETURN','CANCEL','REJECT')),
  CHECK (apply_status <> 'BACK' OR actual_back_date IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_assess_result (
  result_id INT AUTO_INCREMENT PRIMARY KEY,
  emp_id CHAR(10) NOT NULL,
  assess_year CHAR(4) NOT NULL,
  teach_score DECIMAL(5,2),
  research_score DECIMAL(5,2),
  service_score DECIMAL(5,2),
  attend_score DECIMAL(5,2),
  total_score DECIMAL(5,2),
  grade CHAR(1),
  public_status CHAR(2) NOT NULL DEFAULT '00',
  result_status CHAR(2) NOT NULL DEFAULT '00',
  duty_score DECIMAL(5,2),
  batch_id BIGINT NOT NULL,
  current_revision INT NOT NULL DEFAULT 1,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  lock_version INT NOT NULL DEFAULT 0,
  UNIQUE (emp_id, assess_year),
  FOREIGN KEY (emp_id) REFERENCES t_employee(emp_id),
  FOREIGN KEY (batch_id) REFERENCES t_assess_batch(batch_id),
  CHECK (teach_score BETWEEN 0 AND 100),
  CHECK (research_score BETWEEN 0 AND 100),
  CHECK (service_score BETWEEN 0 AND 100),
  CHECK (attend_score BETWEEN 0 AND 100),
  CHECK (duty_score BETWEEN 0 AND 100),
  CHECK (total_score BETWEEN 0 AND 100),
  CHECK (grade IN ('A','B','C','D')),
  CHECK (public_status IN ('00','01','02')),
  CHECK (result_status IN ('00','01','02','03','04'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_trace (
  trace_id VARCHAR(20) PRIMARY KEY,
  result_id INT NOT NULL,
  source_system VARCHAR(30) NOT NULL,
  source_version CHAR(20) NOT NULL,
  rule_version CHAR(20) NOT NULL,
  snapshot_id BIGINT NOT NULL,
  rule_id BIGINT NOT NULL,
  FOREIGN KEY (result_id) REFERENCES t_assess_result(result_id),
  FOREIGN KEY (snapshot_id) REFERENCES t_snapshot(snapshot_id),
  FOREIGN KEY (rule_id) REFERENCES t_rule(rule_id),
  INDEX ix_trace_result (result_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_result_history (
  history_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  result_id INT NOT NULL,
  revision INT NOT NULL,
  payload JSON NOT NULL,
  archived_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  archived_by CHAR(10) NOT NULL,
  rule_id BIGINT NOT NULL,
  digest CHAR(64) NOT NULL,
  supersedes_revision INT,
  UNIQUE (result_id,revision),
  FOREIGN KEY (result_id) REFERENCES t_assess_result(result_id),
  FOREIGN KEY (archived_by) REFERENCES t_user(user_id),
  FOREIGN KEY (rule_id) REFERENCES t_rule(rule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_movement (
  move_id VARCHAR(16) PRIMARY KEY,
  emp_id CHAR(10) NOT NULL,
  move_type CHAR(6) NOT NULL,
  effect_date DATE NOT NULL,
  reason VARCHAR(100),
  handover_flag CHAR(1) NOT NULL,
  asset_return CHAR(2) NOT NULL,
  approve_id CHAR(10) NOT NULL,
  target_org_id CHAR(6),
  target_post_type CHAR(2),
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  lock_version INT NOT NULL DEFAULT 0,
  FOREIGN KEY (emp_id) REFERENCES t_employee(emp_id),
  FOREIGN KEY (approve_id) REFERENCES t_user(user_id),
  FOREIGN KEY (target_org_id) REFERENCES t_org(org_id),
  INDEX ix_move_due (effect_date,move_id),
  CHECK (move_type IN ('JOIN','POST','EXIT','RETIRE','EXTEND','REHIRE')),
  CHECK (handover_flag IN ('0','1','2')),
  CHECK (asset_return IN ('00','01','02')),
  CHECK (move_type <> 'POST' OR (target_org_id IS NOT NULL AND target_post_type IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_exchange (
  exchange_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  message_id VARCHAR(80) NOT NULL UNIQUE,
  direction CHAR(3) NOT NULL,
  source_system VARCHAR(30) NOT NULL,
  biz_type VARCHAR(16) NOT NULL,
  biz_id VARCHAR(40),
  source_period VARCHAR(7),
  digest CHAR(64) NOT NULL,
  payload JSON,
  status VARCHAR(16) NOT NULL,
  receipt JSON,
  retry_count INT NOT NULL DEFAULT 0,
  next_retry_at DATETIME(3),
  actor_id CHAR(10),
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  FOREIGN KEY (actor_id) REFERENCES t_user(user_id),
  INDEX ix_exchange_work (status,next_retry_at),
  INDEX ix_exchange_period (biz_type,biz_id,source_period,direction)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_notice (
  notice_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  notice_type VARCHAR(24) NOT NULL,
  owner_id CHAR(10) NOT NULL,
  dedup_key VARCHAR(100) NOT NULL UNIQUE,
  status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
  biz_type VARCHAR(16) NOT NULL,
  biz_id VARCHAR(40) NOT NULL,
  org_id CHAR(6) NOT NULL,
  message VARCHAR(250) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  closed_at DATETIME(3),
  closed_by CHAR(10),
  resolution VARCHAR(500),
  FOREIGN KEY (owner_id) REFERENCES t_employee(emp_id),
  FOREIGN KEY (org_id) REFERENCES t_org(org_id),
  FOREIGN KEY (closed_by) REFERENCES t_user(user_id),
  INDEX ix_notice_owner (owner_id,status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_audit (
  audit_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  actor_id CHAR(10),
  action VARCHAR(32) NOT NULL,
  object_type VARCHAR(24) NOT NULL,
  object_id VARCHAR(80) NOT NULL,
  result VARCHAR(16) NOT NULL,
  details JSON,
  occurred_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  INDEX ix_audit_object (object_type,object_id,occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_job_run (
  job_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  job_name VARCHAR(32) NOT NULL,
  status VARCHAR(16) NOT NULL,
  started_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  finished_at DATETIME(3),
  message VARCHAR(250),
  affected_count INT NOT NULL DEFAULT 0,
  INDEX ix_job_history (job_name,started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

