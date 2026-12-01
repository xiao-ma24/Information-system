-- 在已有财务表和财务岗位数据的 DMS 库使用。此视图供校园统一登录模式读取。
CREATE TABLE IF NOT EXISTS fin_emp_post (
  emp_id     VARCHAR(30) NOT NULL COMMENT '工号或学号',
  emp_name   VARCHAR(40) NOT NULL COMMENT '姓名',
  post_code  VARCHAR(10) DEFAULT '',
  post_name  VARCHAR(60) DEFAULT '',
  dept_code  VARCHAR(12) DEFAULT '',
  dept_name  VARCHAR(80) DEFAULT '',
  role_code  VARCHAR(20) NOT NULL,
  status     VARCHAR(10) DEFAULT '在职',
  source     VARCHAR(40) DEFAULT '',
  PRIMARY KEY (emp_id),
  KEY idx_emp_post_role (role_code),
  KEY idx_emp_post_dept (dept_code)
) ENGINE=InnoDB;

CREATE OR REPLACE VIEW sys_user AS
SELECT u.user_account AS username,
       COALESCE(NULLIF(p.emp_name, ''), u.user_name) AS name,
       u.person_id AS user_no,
       p.role_code AS role_code,
       COALESCE(p.dept_code, '') AS dept,
       NULL AS password_hash
FROM fin_sys_user u
JOIN fin_emp_post p ON p.emp_id = u.user_account
WHERE u.account_status = '01'
  AND p.status = '在职'
  AND p.role_code IN ('teacher', 'dept', 'finance', 'admin')
UNION ALL
SELECT p.emp_id AS username,
       p.emp_name AS name,
       p.emp_id AS user_no,
       p.role_code AS role_code,
       COALESCE(p.dept_code, '') AS dept,
       NULL AS password_hash
FROM fin_emp_post p
WHERE p.role_code = 'student' AND p.status = '在读'
  AND NOT EXISTS (SELECT 1 FROM fin_sys_user u WHERE u.user_account = p.emp_id);
