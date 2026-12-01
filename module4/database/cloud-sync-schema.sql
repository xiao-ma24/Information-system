USE faculty_runtime;

-- Allow imported numeric post codes before HR supplies their names and assessment classifications.
SET @has_demo_post_check = (
  SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS
  WHERE CONSTRAINT_SCHEMA='faculty_runtime' AND TABLE_NAME='t_employee' AND CONSTRAINT_NAME='chk_employee_post'
);
SET @post_upgrade = IF(@has_demo_post_check > 0,
  'ALTER TABLE faculty_runtime.t_employee DROP CHECK chk_employee_post, ADD CONSTRAINT chk_employee_post_code CHECK (REGEXP_LIKE(post_type,''^[0-9]{2}$''))',
  'SELECT 1');
PREPARE faculty_post_upgrade FROM @post_upgrade;
EXECUTE faculty_post_upgrade;
DEALLOCATE PREPARE faculty_post_upgrade;

CREATE TABLE IF NOT EXISTS faculty_runtime.t_cloud_record (
  source_table VARCHAR(24) CHARACTER SET ascii NOT NULL,
  source_key VARCHAR(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
  emp_id CHAR(10),
  org_id CHAR(6),
  payload JSON NOT NULL,
  present BOOLEAN NOT NULL DEFAULT TRUE,
  issues JSON NOT NULL,
  PRIMARY KEY (source_table, source_key),
  INDEX ix_cloud_employee (source_table,present,emp_id),
  INDEX ix_cloud_org (source_table,present,org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS faculty_runtime.t_cloud_sync (
  sync_id INT PRIMARY KEY,
  last_attempt DATETIME(3),
  last_success DATETIME(3),
  outcome VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  counts JSON NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO faculty_runtime.t_cloud_sync(sync_id,counts) VALUES (1,JSON_OBJECT())
ON DUPLICATE KEY UPDATE sync_id=1;
