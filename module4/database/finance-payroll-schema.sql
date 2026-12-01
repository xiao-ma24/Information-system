-- Apply on the isolated faculty_runtime MySQL instance.
USE faculty_runtime;

CREATE TABLE IF NOT EXISTS faculty_runtime.t_finance_payroll (
  emp_id CHAR(10) PRIMARY KEY,
  gross_pay DECIMAL(18,2) NOT NULL,
  pay_month CHAR(7) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW faculty_runtime.v_employee_salary AS
SELECT e.emp_id, e.org_id, p.gross_pay AS salary, p.pay_month AS salary_period
FROM faculty_runtime.t_employee e
LEFT JOIN faculty_runtime.t_finance_payroll p ON p.emp_id=e.emp_id;

INSERT INTO faculty_runtime.t_cloud_sync(sync_id,counts) VALUES (2,JSON_OBJECT())
ON DUPLICATE KEY UPDATE sync_id=2;
