-- M2 本地办理轨迹，供共享审批接口接通前使用。
CREATE TABLE IF NOT EXISTS grad_m2_action (
  action_id VARCHAR(50) PRIMARY KEY,
  thesis_id VARCHAR(50) NOT NULL,
  action_code VARCHAR(50) NOT NULL,
  stage_after VARCHAR(50) NOT NULL,
  operator_id VARCHAR(50) NOT NULL,
  opinion TEXT NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY ix_case_time (thesis_id, created_at),
  FOREIGN KEY (thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
