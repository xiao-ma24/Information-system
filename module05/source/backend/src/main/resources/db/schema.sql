-- 第 05 组 高校财务管理系统 · G05 统一数据字典建表脚本
-- 目标库：阿里云 DMS 公用实例 finance；本地 H2（MySQL 模式）同样可执行。
--
-- 说明：
-- 1. 22 张 fin_* 自有业务表 + 1 张公共主数据表 fin_charge_item，表名、字段名按《财务系统数据字典（统一）》落地。
-- 2. 只修正字典中明显错误的字段类型/重复定义，不改变字段业务含义：
--    charge_no、invoice.charge_no、pay_batch_no 等编号由 DECIMAL 改为字符串；
--    charge_item/charge_period/pay_method、payroll.pay_date/pay_month、balance_dir 改为文本/日期；
--    fin_expense_claim 重复的 project_id 只保留一个；fin_payroll 使用 (batch_no, emp_id) 联合主键；
--    handle_time/operated_at 改为 DATETIME，便于保留时分秒。
-- 3. m05_* 是本系统页面需要的扩展表，承载字典没有、但现有页面仍在使用的字段；
--    核心表不额外加字典外字段，外部系统按字典表即可读写。
-- 4. sys_user / fee_bill / payment_record / fin_document / budget_account /
--    budget_application 等旧名称改为“只读兼容视图”，让现有前端 API 形状不变；
--    写操作已在 Java 代码中改到 fin_* 核心表与 m05_* 扩展表。
-- 5. 外部引用表 std_student、hr_employee、rsr_project、sys_person 在本脚本中只建最小占位表；
--    DMS 公用实例如已存在这些表，请勿重复创建，按实际表结构保留即可（或使用 schema_dms_nofk.sql）。

-- ===== 0. 外部引用占位表（本地自测用；DMS 已有则跳过） =====
CREATE TABLE IF NOT EXISTS sys_person (
  person_id CHAR(20) NOT NULL PRIMARY KEY
);

CREATE TABLE IF NOT EXISTS std_student (
  student_id CHAR(20) NOT NULL PRIMARY KEY
);

CREATE TABLE IF NOT EXISTS hr_employee (
  emp_id CHAR(10) NOT NULL PRIMARY KEY
);

CREATE TABLE IF NOT EXISTS rsr_project (
  project_id CHAR(12) NOT NULL PRIMARY KEY
);

-- ===== 1. 账套、期间、科目 =====
CREATE TABLE IF NOT EXISTS fin_account_book (
  book_code            VARCHAR(20)  NOT NULL PRIMARY KEY,
  book_name            VARCHAR(100) NOT NULL,
  accounting_standard  VARCHAR(50)  NOT NULL,
  base_currency        VARCHAR(20)  NOT NULL DEFAULT 'CNY',
  book_status          CHAR(2)      NOT NULL,
  created_at           DATETIME     NOT NULL,
  start_date           DATE         NOT NULL
);

CREATE TABLE IF NOT EXISTS fin_account_period (
  period_id      VARCHAR(20) NOT NULL PRIMARY KEY,
  fiscal_year    INT         NOT NULL,
  period_no      INT         NOT NULL,
  begin_date     DATE        NOT NULL,
  end_date       DATE        NOT NULL,
  period_status  CHAR(2)     NOT NULL,
  UNIQUE (fiscal_year, period_no)
);

CREATE TABLE IF NOT EXISTS fin_account_subject (
  subject_code  VARCHAR(40)  NOT NULL PRIMARY KEY,
  subject_name  VARCHAR(100) NOT NULL,
  parent_code   VARCHAR(30),
  subject_level INT          NOT NULL,
  subject_type  VARCHAR(20)  NOT NULL,
  balance_dir   CHAR(1)      NOT NULL,
  is_leaf       TINYINT      NOT NULL
);

-- ===== 2. 资产、单据状态、预算、额度 =====
CREATE TABLE IF NOT EXISTS fin_asset_finance (
  asset_code          VARCHAR(30)  NOT NULL PRIMARY KEY,
  original_value      DECIMAL(18,2) NOT NULL,
  accum_depreciation  DECIMAL(18,2) NOT NULL,
  net_value           DECIMAL(18,2) NOT NULL,
  useful_life         INT,
  residual_rate       DECIMAL(5,2),
  writeoff_status     CHAR(2)      NOT NULL
);

CREATE TABLE IF NOT EXISTS fin_biz_status (
  status_id      VARCHAR(40)  NOT NULL PRIMARY KEY,
  biz_no         VARCHAR(30)  NOT NULL,
  biz_type       VARCHAR(40)  NOT NULL,
  node_name      VARCHAR(30)  NOT NULL,
  handler        VARCHAR(50),
  handle_time    DATETIME     NOT NULL,
  opinion        VARCHAR(1000),
  status_flag    TINYINT      NOT NULL,
  writeback_flag TINYINT      NOT NULL
);

CREATE TABLE IF NOT EXISTS fin_budget_account (
  account_no       VARCHAR(30) NOT NULL PRIMARY KEY,
  fiscal_year      INT         NOT NULL,
  project_id       CHAR(12)    NOT NULL REFERENCES rsr_project(project_id),
  unit_code        VARCHAR(30) NOT NULL,
  account_status   CHAR(2)     NOT NULL,
  open_date        DATE        NOT NULL,
  operator         VARCHAR(50),
  permission_level VARCHAR(20) NOT NULL
);

CREATE TABLE IF NOT EXISTS fin_fund_project (
  project_id     CHAR(12)     NOT NULL PRIMARY KEY REFERENCES rsr_project(project_id),
  project_name   VARCHAR(200) NOT NULL,
  dept_code      VARCHAR(50)  NOT NULL,
  control_mode   VARCHAR(20)  NOT NULL,
  project_status CHAR(2)      NOT NULL,
  begin_date     DATE,
  end_date       DATE
);

CREATE TABLE IF NOT EXISTS fin_budget_apply (
  apply_no        VARCHAR(50)   NOT NULL PRIMARY KEY,
  apply_amount    DECIMAL(18,2) NOT NULL,
  approved_amount DECIMAL(18,2),
  apply_date      DATE          NOT NULL,
  approve_status  CHAR(2)       NOT NULL,
  auditor         VARCHAR(30),
  dept_code       VARCHAR(50)   NOT NULL
);

CREATE TABLE IF NOT EXISTS fin_budget_plan (
  plan_no      VARCHAR(30)   NOT NULL PRIMARY KEY,
  account_no   VARCHAR(30)   NOT NULL REFERENCES fin_budget_account(account_no),
  project_id   CHAR(12)      NOT NULL REFERENCES fin_fund_project(project_id),
  plan_month   VARCHAR(20)   NOT NULL,
  plan_amount  DECIMAL(18,2) NOT NULL,
  plan_status  CHAR(2)       NOT NULL,
  created_at   DATETIME      NOT NULL
);

-- ===== 3. 收费、收入、票据 =====
CREATE TABLE IF NOT EXISTS fin_charge_item (
  charge_item_id     CHAR(10)      NOT NULL PRIMARY KEY,
  charge_item_name   VARCHAR(50)   NOT NULL,
  charge_item_status CHAR(2)       NOT NULL,
  charge_type        CHAR(2)       NOT NULL,
  standard_amount    DECIMAL(18,2)
);

CREATE TABLE IF NOT EXISTS fin_charge (
  charge_no         VARCHAR(30)  NOT NULL PRIMARY KEY,
  student_id        CHAR(20)     NOT NULL REFERENCES std_student(student_id),
  charge_item       VARCHAR(50)  NOT NULL,
  charge_period     VARCHAR(20)  NOT NULL,
  receivable_amount DECIMAL(18,2) NOT NULL,
  received_amount   DECIMAL(18,2) NOT NULL,
  arrears_amount    DECIMAL(18,2) NOT NULL,
  pay_method        VARCHAR(20)  NOT NULL,
  audit_status      CHAR(2)      NOT NULL,
  income_no         VARCHAR(30),
  invoice_no        VARCHAR(40)
);

CREATE TABLE IF NOT EXISTS fin_income_record (
  income_no        VARCHAR(30)   NOT NULL PRIMARY KEY,
  income_date      DATE          NOT NULL,
  income_item      VARCHAR(50)   NOT NULL,
  income_period    VARCHAR(20)   NOT NULL,
  payer_id         VARCHAR(40)   NOT NULL,
  reported_amount  DECIMAL(18,2) NOT NULL,
  received_amount  DECIMAL(18,2) NOT NULL,
  source_dept      VARCHAR(30)   NOT NULL,
  std_flag         TINYINT       NOT NULL,
  subject_code     VARCHAR(40),
  voucher_no       VARCHAR(100),
  audit_status     CHAR(2)       NOT NULL
);

CREATE TABLE IF NOT EXISTS fin_invoice (
  invoice_no      VARCHAR(40) NOT NULL PRIMARY KEY,
  charge_no       VARCHAR(30) REFERENCES fin_charge(charge_no),
  invoice_type    VARCHAR(20) NOT NULL,
  receive_date    DATE,
  receive_status  CHAR(2)     NOT NULL,
  receiver        VARCHAR(50),
  writeoff_flag   TINYINT     NOT NULL
);

-- ===== 4. 报销、奖助、项目、冻结、对账 =====
CREATE TABLE IF NOT EXISTS fin_expense_claim (
  claim_no       VARCHAR(30)   NOT NULL PRIMARY KEY,
  claim_type     VARCHAR(20)   NOT NULL,
  applicant      VARCHAR(30)   NOT NULL,
  student_id     CHAR(20)      REFERENCES std_student(student_id),
  project_id     CHAR(12)      REFERENCES fin_fund_project(project_id),
  account_no     VARCHAR(30)   REFERENCES fin_budget_account(account_no),
  claim_amount   DECIMAL(18,2) NOT NULL,
  audit_status   CHAR(2)       NOT NULL,
  submitted_at   DATETIME      NOT NULL,
  summary        VARCHAR(1000) NOT NULL,
  payee_name     VARCHAR(50)   NOT NULL,
  payee_account  VARCHAR(30)   NOT NULL,
  activity_id    BIGINT,
  pay_batch_no   VARCHAR(30),
  quota_check    VARCHAR(20)   NOT NULL,
  student_check  VARCHAR(20)   NOT NULL,
  voucher_no     VARCHAR(100)
);

CREATE TABLE IF NOT EXISTS fin_fund_freeze (
  freeze_no      VARCHAR(30)   NOT NULL PRIMARY KEY,
  biz_no         VARCHAR(30)   NOT NULL,
  project_id     CHAR(12)      NOT NULL REFERENCES fin_fund_project(project_id),
  freeze_amount  DECIMAL(18,2) NOT NULL,
  freeze_time    DATETIME      NOT NULL,
  release_time   DATETIME,
  freeze_status  CHAR(2)       NOT NULL
);

CREATE TABLE IF NOT EXISTS fin_check_diff (
  diff_id         VARCHAR(30)   NOT NULL PRIMARY KEY,
  check_batch_no  VARCHAR(30)   NOT NULL,
  check_date      DATE          NOT NULL,
  check_type      VARCHAR(20)   NOT NULL,
  book_amount     DECIMAL(18,2) NOT NULL,
  diff_amount     DECIMAL(18,2) NOT NULL,
  adjust_status   CHAR(2)       NOT NULL
);

-- ===== 5. 操作日志、工资、凭证 =====
CREATE TABLE IF NOT EXISTS fin_operation_log (
  log_id          VARCHAR(40) NOT NULL PRIMARY KEY,
  user_account    VARCHAR(30) NOT NULL,
  module_name     VARCHAR(50) NOT NULL,
  operation_type  VARCHAR(30) NOT NULL,
  operated_at     DATETIME    NOT NULL,
  biz_no          VARCHAR(30),
  ip_address      VARCHAR(50)
);

CREATE TABLE IF NOT EXISTS fin_pay_standard (
  std_id            VARCHAR(40)   NOT NULL PRIMARY KEY,
  emp_id            CHAR(10)      NOT NULL REFERENCES hr_employee(emp_id),
  attend_month      VARCHAR(20)   NOT NULL,
  salary_base       DECIMAL(18,2) NOT NULL,
  course_unit_price DECIMAL(18,2) NOT NULL,
  course_hours      DECIMAL(18,2) NOT NULL,
  attend_days       DECIMAL(18,2) NOT NULL,
  absent_days       DECIMAL(18,2) NOT NULL,
  provider          VARCHAR(30)   NOT NULL,
  check_status      CHAR(2)       NOT NULL,
  valid_from        DATE          NOT NULL
);

CREATE TABLE IF NOT EXISTS fin_payroll (
  batch_no         VARCHAR(100) NOT NULL,
  emp_id           CHAR(10)     NOT NULL REFERENCES hr_employee(emp_id),
  base_pay         DECIMAL(18,2) NOT NULL,
  course_fee       DECIMAL(18,2) NOT NULL,
  gross_pay        DECIMAL(18,2) NOT NULL,
  social_insurance DECIMAL(18,2) NOT NULL,
  income_tax       DECIMAL(18,2) NOT NULL,
  other_deduct     DECIMAL(18,2) NOT NULL DEFAULT 0,
  net_pay          DECIMAL(18,2) NOT NULL,
  pay_date         DATE,
  pay_month        VARCHAR(20)  NOT NULL,
  pay_status       CHAR(2)      NOT NULL,
  payslip_status   CHAR(2)      NOT NULL,
  PRIMARY KEY (batch_no, emp_id)
);

CREATE TABLE IF NOT EXISTS fin_quota (
  quota_id         VARCHAR(40)   NOT NULL PRIMARY KEY,
  account_no       VARCHAR(30)   NOT NULL REFERENCES fin_budget_account(account_no),
  total_amount     DECIMAL(18,2) NOT NULL,
  occupied_amount  DECIMAL(18,2) NOT NULL,
  frozen_amount    DECIMAL(18,2) NOT NULL,
  available_amount DECIMAL(18,2) NOT NULL
);

CREATE TABLE IF NOT EXISTS fin_sys_user (
  user_account   VARCHAR(30) NOT NULL PRIMARY KEY,
  user_name      VARCHAR(50) NOT NULL,
  password_hash  CHAR(64)    NOT NULL,
  role_type      VARCHAR(20) NOT NULL,
  account_status CHAR(2)     NOT NULL,
  data_scope     CHAR(2),
  person_id      CHAR(20)    NOT NULL REFERENCES sys_person(person_id)
);

CREATE TABLE IF NOT EXISTS fin_voucher (
  voucher_no       VARCHAR(100) NOT NULL PRIMARY KEY,
  voucher_type     VARCHAR(20)  NOT NULL,
  voucher_date     DATE         NOT NULL,
  period_id        VARCHAR(20)  NOT NULL REFERENCES fin_account_period(period_id),
  maker            VARCHAR(30)  NOT NULL,
  source_biz_no    VARCHAR(30),
  posted_flag      TINYINT      NOT NULL,
  attachment_count INT
);

CREATE TABLE IF NOT EXISTS fin_voucher_entry (
  entry_id      VARCHAR(30)   NOT NULL PRIMARY KEY,
  voucher_no    VARCHAR(100)  NOT NULL REFERENCES fin_voucher(voucher_no),
  entry_seq     INT           NOT NULL,
  subject_code  VARCHAR(40)   NOT NULL REFERENCES fin_account_subject(subject_code),
  summary       VARCHAR(1000) NOT NULL,
  debit_amount  DECIMAL(18,2) NOT NULL,
  credit_amount DECIMAL(18,2) NOT NULL
);

-- ===== 6. 本系统页面扩展表（字典外，不参与外部系统核心对接） =====
CREATE TABLE IF NOT EXISTS m05_user_profile (
  user_account VARCHAR(30) NOT NULL PRIMARY KEY,
  user_no      VARCHAR(32) NOT NULL,
  dept         VARCHAR(64),
  UNIQUE (user_no)
);

CREATE TABLE IF NOT EXISTS m05_charge_ext (
  charge_no VARCHAR(30) NOT NULL PRIMARY KEY,
  due_date  VARCHAR(32),
  pay_no    VARCHAR(32)
);

CREATE TABLE IF NOT EXISTS m05_income_ext (
  income_no  VARCHAR(30) NOT NULL PRIMARY KEY,
  channel    VARCHAR(32) NOT NULL,
  paid_at    VARCHAR(32) NOT NULL,
  pay_status VARCHAR(16) NOT NULL
);

CREATE TABLE IF NOT EXISTS m05_expense_claim_ext (
  claim_no      VARCHAR(30) NOT NULL PRIMARY KEY,
  applicant_user VARCHAR(64),
  applicant_no  VARCHAR(32),
  dept          VARCHAR(64),
  inbound_no    VARCHAR(32),
  invoice_no    VARCHAR(32),
  asset_amount  DECIMAL(12,2),
  created_at    VARCHAR(32)
);

CREATE TABLE IF NOT EXISTS m05_expense_claim_item (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  claim_no  VARCHAR(30)   NOT NULL,
  subject   VARCHAR(80)   NOT NULL,
  note      VARCHAR(200),
  amount    DECIMAL(12,2) NOT NULL
);

CREATE TABLE IF NOT EXISTS m05_budget_apply_ext (
  apply_no      VARCHAR(50) NOT NULL PRIMARY KEY,
  applicant_user VARCHAR(64),
  applicant     VARCHAR(64),
  applicant_no  VARCHAR(32),
  unit          VARCHAR(64),
  fiscal_year   INT,
  project       VARCHAR(8),
  project_name  VARCHAR(80),
  pre_quota     DECIMAL(18,2),
  reason        VARCHAR(200),
  account_code  VARCHAR(32),
  created_at    VARCHAR(32),
  reviewed_at   VARCHAR(32),
  review_opinion VARCHAR(200)
);

CREATE TABLE IF NOT EXISTS m05_budget_prequota (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  unit         VARCHAR(64) NOT NULL,
  fiscal_year  INT NOT NULL,
  project      VARCHAR(8) NOT NULL,
  project_name VARCHAR(80) NOT NULL,
  pre_quota    DECIMAL(18,2) NOT NULL,
  remark       VARCHAR(200),
  set_by       VARCHAR(64),
  set_at       VARCHAR(32),
  CONSTRAINT uk_m05_budget_prequota UNIQUE (unit, fiscal_year, project)
);

-- 现有页面仍直接使用的扩展表（字典没有、但与核心表不冲突）
CREATE TABLE IF NOT EXISTS budget_monthly_usage (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  account_code VARCHAR(32)  NOT NULL,
  usage_month  VARCHAR(7)   NOT NULL,
  used_amount  DECIMAL(12,2) NOT NULL DEFAULT 0,
  doc_count    INT          NOT NULL DEFAULT 0,
  updated_at   VARCHAR(32)  NOT NULL,
  UNIQUE (account_code, usage_month)
);

CREATE TABLE IF NOT EXISTS bank_recon (
  id          VARCHAR(32) NOT NULL PRIMARY KEY,
  payer       VARCHAR(64) NOT NULL,
  amount      DECIMAL(12,2) NOT NULL,
  happened_at VARCHAR(32) NOT NULL,
  result      VARCHAR(16) NOT NULL,
  record_no   VARCHAR(32)
);

CREATE TABLE IF NOT EXISTS payslip (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  username  VARCHAR(64) NOT NULL,
  pay_month VARCHAR(8)  NOT NULL,
  batch     VARCHAR(32) NOT NULL,
  gross     DECIMAL(12,2) NOT NULL,
  social    DECIMAL(12,2) NOT NULL,
  tax       DECIMAL(12,2) NOT NULL,
  other     DECIMAL(12,2) NOT NULL,
  net       DECIMAL(12,2) NOT NULL,
  paid_at   VARCHAR(32) NOT NULL
);

CREATE TABLE IF NOT EXISTS payslip_item (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  payslip_id BIGINT NOT NULL,
  code       VARCHAR(8)  NOT NULL,
  name       VARCHAR(80) NOT NULL,
  amount     DECIMAL(12,2) NOT NULL
);

CREATE TABLE IF NOT EXISTS payroll_item_def (
  code       VARCHAR(8)  NOT NULL PRIMARY KEY,
  name       VARCHAR(80) NOT NULL,
  direction  VARCHAR(8)  NOT NULL,
  calc_type  VARCHAR(16) NOT NULL,
  taxable    BOOLEAN     NOT NULL DEFAULT TRUE,
  social_base BOOLEAN    NOT NULL DEFAULT FALSE,
  sort_no    INT         NOT NULL,
  enabled    BOOLEAN     NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS payroll_rate (
  effective_from    VARCHAR(10) NOT NULL PRIMARY KEY,
  pension_rate      DECIMAL(6,4) NOT NULL,
  medical_rate      DECIMAL(6,4) NOT NULL,
  unemployment_rate DECIMAL(6,4) NOT NULL,
  housing_rate      DECIMAL(6,4) NOT NULL,
  tax_threshold     DECIMAL(12,2) NOT NULL,
  social_min        DECIMAL(12,2) NOT NULL,
  social_max        DECIMAL(12,2) NOT NULL,
  housing_min       DECIMAL(12,2) NOT NULL,
  housing_max       DECIMAL(12,2) NOT NULL,
  work_days         DECIMAL(6,2) NOT NULL,
  status            VARCHAR(16) NOT NULL
);

CREATE TABLE IF NOT EXISTS payroll_tax_bracket (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  upper_limit     DECIMAL(12,2) NOT NULL,
  rate            DECIMAL(6,4) NOT NULL,
  quick_deduction DECIMAL(12,2) NOT NULL,
  sort_no         INT NOT NULL
);

CREATE TABLE IF NOT EXISTS salary_grade (
  grade_level      INT          NOT NULL PRIMARY KEY,
  grade_name       VARCHAR(30)  NOT NULL,
  base_salary      DECIMAL(12,2) NOT NULL,
  post_salary      DECIMAL(12,2) NOT NULL,
  grade_salary     DECIMAL(12,2) NOT NULL,
  performance_base DECIMAL(12,2) NOT NULL,
  hourly_rate      DECIMAL(12,2) NOT NULL,
  title_coef       DECIMAL(6,2) NOT NULL,
  allowance        DECIMAL(12,2) NOT NULL,
  effective_from   VARCHAR(10)  NOT NULL,
  status           VARCHAR(16)  NOT NULL
);

CREATE TABLE IF NOT EXISTS salary_standard (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  username          VARCHAR(64) NOT NULL,
  grade_level       INT         NOT NULL DEFAULT 1,
  effective_from    VARCHAR(10) NOT NULL,
  base_salary       DECIMAL(12,2) NOT NULL,
  post_salary       DECIMAL(12,2) NOT NULL,
  grade_salary      DECIMAL(12,2) NOT NULL,
  performance_base  DECIMAL(12,2) NOT NULL,
  hourly_rate       DECIMAL(12,2) NOT NULL,
  title_coef        DECIMAL(6,2) NOT NULL,
  allowance         DECIMAL(12,2) NOT NULL,
  social_base       DECIMAL(12,2) NOT NULL,
  housing_base      DECIMAL(12,2) NOT NULL,
  special_deduction DECIMAL(12,2) NOT NULL,
  bank_account      VARCHAR(64),
  status            VARCHAR(16) NOT NULL,
  created_at        VARCHAR(32) NOT NULL,
  UNIQUE (username, effective_from)
);

CREATE TABLE IF NOT EXISTS salary_month_input (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  pay_month       VARCHAR(8)  NOT NULL,
  username        VARCHAR(64) NOT NULL,
  attendance_days DECIMAL(6,2) NOT NULL,
  absence_days    DECIMAL(6,2) NOT NULL,
  leave_type      VARCHAR(16),
  actual_hours    DECIMAL(8,2) NOT NULL,
  dept_coef       DECIMAL(6,2) NOT NULL,
  personal_coef   DECIMAL(6,2) NOT NULL,
  other_earn      DECIMAL(12,2) NOT NULL,
  other_deduct    DECIMAL(12,2) NOT NULL,
  remark          VARCHAR(200),
  UNIQUE (pay_month, username)
);

CREATE TABLE IF NOT EXISTS payroll_batch (
  id                 VARCHAR(32) NOT NULL PRIMARY KEY,
  batch_no           VARCHAR(32) NOT NULL,
  pay_month          VARCHAR(8)  NOT NULL,
  scope              VARCHAR(64) NOT NULL,
  status             VARCHAR(16) NOT NULL,
  head_count         INT         NOT NULL DEFAULT 0,
  total_gross        DECIMAL(12,2) NOT NULL DEFAULT 0,
  total_social       DECIMAL(12,2) NOT NULL DEFAULT 0,
  total_housing      DECIMAL(12,2) NOT NULL DEFAULT 0,
  total_tax          DECIMAL(12,2) NOT NULL DEFAULT 0,
  total_other        DECIMAL(12,2) NOT NULL DEFAULT 0,
  total_net          DECIMAL(12,2) NOT NULL DEFAULT 0,
  created_by         VARCHAR(64) NOT NULL,
  created_at         VARCHAR(32) NOT NULL,
  submitted_at       VARCHAR(32),
  reviewed_by        VARCHAR(64),
  reviewed_at        VARCHAR(32),
  approved_at        VARCHAR(32),
  approval_opinion   VARCHAR(200),
  approval_attachment VARCHAR(200),
  paid_at            VARCHAR(32),
  archived_at        VARCHAR(32),
  remark             VARCHAR(200)
);

CREATE TABLE IF NOT EXISTS payroll_detail (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  batch_id       VARCHAR(32) NOT NULL,
  username       VARCHAR(64) NOT NULL,
  name           VARCHAR(64) NOT NULL,
  user_no        VARCHAR(32) NOT NULL,
  dept           VARCHAR(64),
  gross          DECIMAL(12,2) NOT NULL,
  social         DECIMAL(12,2) NOT NULL,
  housing        DECIMAL(12,2) NOT NULL,
  tax            DECIMAL(12,2) NOT NULL,
  other_deduct   DECIMAL(12,2) NOT NULL,
  net            DECIMAL(12,2) NOT NULL,
  bank_account   VARCHAR(64),
  dept_status    VARCHAR(16) NOT NULL,
  confirmed_by   VARCHAR(64),
  confirmed_at   VARCHAR(32),
  calc_time      VARCHAR(32) NOT NULL
);

CREATE TABLE IF NOT EXISTS payroll_detail_item (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  detail_id BIGINT NOT NULL,
  code      VARCHAR(8)  NOT NULL,
  name      VARCHAR(80) NOT NULL,
  direction VARCHAR(8)  NOT NULL,
  amount    DECIMAL(12,2) NOT NULL,
  taxable   BOOLEAN     NOT NULL DEFAULT TRUE,
  formula   VARCHAR(200)
);

CREATE TABLE IF NOT EXISTS payroll_adjustment (
  id           VARCHAR(32) NOT NULL PRIMARY KEY,
  target_month VARCHAR(8)  NOT NULL,
  username     VARCHAR(64) NOT NULL,
  type         VARCHAR(8)  NOT NULL,
  amount       DECIMAL(12,2) NOT NULL,
  reason       VARCHAR(200) NOT NULL,
  status       VARCHAR(16) NOT NULL,
  created_by   VARCHAR(64) NOT NULL,
  created_at   VARCHAR(32) NOT NULL,
  approved_by  VARCHAR(64),
  approved_at  VARCHAR(32)
);

CREATE TABLE IF NOT EXISTS payroll_approval (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  batch_id   VARCHAR(32) NOT NULL,
  node       VARCHAR(64) NOT NULL,
  action     VARCHAR(16) NOT NULL,
  operator   VARCHAR(64) NOT NULL,
  opinion    VARCHAR(200),
  attachment VARCHAR(200),
  acted_at   VARCHAR(32) NOT NULL
);

CREATE TABLE IF NOT EXISTS payroll_payment (
  id           VARCHAR(32) NOT NULL PRIMARY KEY,
  batch_id     VARCHAR(32) NOT NULL,
  bank_file    VARCHAR(200) NOT NULL,
  total_count  INT         NOT NULL,
  total_amount DECIMAL(12,2) NOT NULL,
  paid_at      VARCHAR(32) NOT NULL,
  receipt_no   VARCHAR(64),
  status       VARCHAR(16) NOT NULL
);

CREATE TABLE IF NOT EXISTS payroll_appeal (
  id         VARCHAR(32) NOT NULL PRIMARY KEY,
  username   VARCHAR(64) NOT NULL,
  pay_month  VARCHAR(8)  NOT NULL,
  reason     VARCHAR(200) NOT NULL,
  status     VARCHAR(16) NOT NULL,
  reply      VARCHAR(200),
  created_at VARCHAR(32) NOT NULL,
  replied_at VARCHAR(32)
);

-- ===== 7. 旧表名兼容视图（只读，供现有前端 API 使用） =====
CREATE OR REPLACE VIEW sys_user AS
SELECT u.user_account AS username,
       u.user_name AS name,
       COALESCE(p.user_no, u.user_account) AS user_no,
       u.role_type AS role_code,
       COALESCE(p.dept, '') AS dept,
       u.password_hash AS password_hash
FROM fin_sys_user u
LEFT JOIN m05_user_profile p ON p.user_account = u.user_account;

CREATE OR REPLACE VIEW fee_bill AS
SELECT c.charge_no AS id,
       COALESCE(u.user_account, c.student_id) AS username,
       c.charge_item AS item,
       c.charge_period AS period,
       c.receivable_amount AS amount,
       CASE WHEN c.received_amount >= c.receivable_amount THEN '已缴'
            WHEN c.received_amount > 0 THEN '部分缴纳' ELSE '待缴' END AS status,
       e.due_date AS due_date,
       COALESCE(e.pay_no, c.income_no) AS pay_no
FROM fin_charge c
LEFT JOIN m05_user_profile p ON p.user_no = c.student_id
LEFT JOIN fin_sys_user u ON u.user_account = p.user_account
LEFT JOIN m05_charge_ext e ON e.charge_no = c.charge_no;

CREATE OR REPLACE VIEW payment_record AS
SELECT i.income_no AS id,
       COALESCE(u.user_account, i.payer_id) AS username,
       i.income_no AS pay_no,
       i.income_item AS item,
       i.received_amount AS amount,
       COALESCE(e.channel, '线上支付') AS channel,
       COALESCE(e.paid_at, CAST(i.income_date AS VARCHAR)) AS paid_at,
       CASE WHEN e.pay_status = '01' THEN '已到账'
            WHEN i.audit_status = '01' THEN '已到账'
            WHEN i.audit_status = '02' THEN '已退回' ELSE '待确认' END AS status
FROM fin_income_record i
LEFT JOIN m05_user_profile p ON p.user_no = i.payer_id
LEFT JOIN fin_sys_user u ON u.user_account = p.user_account
LEFT JOIN m05_income_ext e ON e.income_no = i.income_no;

CREATE OR REPLACE VIEW fin_document AS
SELECT c.claim_no AS id,
       COALESCE(e.applicant_user, c.applicant) AS username,
       c.claim_type AS doc_type,
       c.applicant AS applicant,
       COALESCE(e.applicant_no, '') AS applicant_no,
       COALESCE(e.dept, '') AS dept,
       c.summary AS summary,
       c.claim_amount AS amount,
       c.account_no AS account,
       e.inbound_no AS inbound_no,
       e.invoice_no AS invoice_no,
       e.asset_amount AS asset_amount,
       CASE c.audit_status
         WHEN '00' THEN '草稿' WHEN '01' THEN '待签批' WHEN '02' THEN '待审核'
         WHEN '03' THEN '待制单' WHEN '04' THEN '待付款' WHEN '05' THEN '已付款'
         WHEN '06' THEN '已退回' WHEN '07' THEN '已作废' ELSE '草稿' END AS status,
       COALESCE(e.created_at, SUBSTRING(CAST(c.submitted_at AS VARCHAR), 1, 16)) AS created_at
FROM fin_expense_claim c
LEFT JOIN m05_expense_claim_ext e ON e.claim_no = c.claim_no;

CREATE OR REPLACE VIEW fin_document_item AS
SELECT id, claim_no AS document_id, subject, note, amount
FROM m05_expense_claim_item;

CREATE OR REPLACE VIEW fin_document_history AS
SELECT status_id AS id, biz_no AS document_id, node_name AS node, handler AS operator,
       SUBSTRING(CAST(handle_time AS VARCHAR), 1, 16) AS happened_at, opinion
FROM fin_biz_status WHERE biz_type = 'claim';

CREATE OR REPLACE VIEW budget_account AS
SELECT a.account_no AS code,
       a.unit_code AS unit,
       a.project_id AS project,
       COALESCE(SUM(q.total_amount), 0) AS quota,
       COALESCE(SUM(q.occupied_amount), 0) AS used,
       COALESCE(SUM(q.available_amount), 0) AS balance,
       CASE a.account_status WHEN '01' THEN '冻结' ELSE '正常' END AS status,
       CAST(a.open_date AS VARCHAR) AS open_date
FROM fin_budget_account a
LEFT JOIN fin_quota q ON q.account_no = a.account_no
GROUP BY a.account_no, a.unit_code, a.project_id, a.account_status, a.open_date;

CREATE OR REPLACE VIEW budget_application AS
SELECT a.apply_no AS id,
       COALESCE(e.applicant, '') AS applicant,
       COALESCE(e.applicant_no, '') AS applicant_no,
       a.dept_code AS dept,
       COALESCE(e.unit, a.dept_code) AS unit,
       COALESCE(e.fiscal_year, YEAR(a.apply_date)) AS fiscal_year,
       COALESCE(e.project, '') AS project,
       COALESCE(e.project_name, '') AS project_name,
       a.apply_amount AS quota,
       a.approved_amount AS approved_quota,
       e.pre_quota AS pre_quota,
       COALESCE(e.reason, '') AS reason,
       CASE a.approve_status WHEN '01' THEN '已通过' WHEN '02' THEN '已退回' ELSE '待审核' END AS status,
       e.account_code AS account_code,
       COALESCE(e.created_at, CAST(a.apply_date AS VARCHAR)) AS created_at,
       a.auditor AS reviewed_by,
       e.reviewed_at AS reviewed_at,
       e.review_opinion AS review_opinion
FROM fin_budget_apply a
LEFT JOIN m05_budget_apply_ext e ON e.apply_no = a.apply_no;

CREATE OR REPLACE VIEW budget_application_history AS
SELECT status_id AS id, biz_no AS application_id, node_name AS node, handler AS operator,
       SUBSTRING(CAST(handle_time AS VARCHAR), 1, 16) AS happened_at, opinion
FROM fin_biz_status WHERE biz_type = 'budget_apply';
