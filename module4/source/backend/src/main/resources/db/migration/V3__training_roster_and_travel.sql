CREATE TABLE t_training_plan (
  plan_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(60) NOT NULL,
  train_type CHAR(4) NOT NULL,
  start_date DATE NOT NULL,
  created_by CHAR(10) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  published_at DATETIME(3),
  published_by CHAR(10),
  FOREIGN KEY (created_by) REFERENCES t_user(user_id),
  FOREIGN KEY (published_by) REFERENCES t_user(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE t_training_roster (
  plan_id BIGINT NOT NULL,
  emp_id CHAR(10) NOT NULL,
  PRIMARY KEY (plan_id,emp_id),
  FOREIGN KEY (plan_id) REFERENCES t_training_plan(plan_id),
  FOREIGN KEY (emp_id) REFERENCES t_employee(emp_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE t_training
  ADD COLUMN plan_id BIGINT NULL,
  ADD CONSTRAINT fk_training_plan FOREIGN KEY (plan_id) REFERENCES t_training_plan(plan_id),
  ADD CONSTRAINT uk_training_plan_employee UNIQUE (plan_id,emp_id);

ALTER TABLE t_abroad
  ADD COLUMN training_id VARCHAR(12) NULL,
  ADD CONSTRAINT fk_abroad_training FOREIGN KEY (training_id) REFERENCES t_training(train_id),
  ADD INDEX ix_abroad_training_status (training_id,apply_status);

INSERT INTO t_case_action(case_id,action_code,opinion,from_status,to_status,result_version)
SELECT case_id,'REROUTE','审批口径更新，待审申请转交学院确认。',status,status,expected_version+1
FROM t_case WHERE biz_type='ABROAD' AND status='PENDING' AND current_node='HR';

UPDATE t_case SET current_node='COLLEG',expected_version=expected_version+1
WHERE biz_type='ABROAD' AND status='PENDING' AND current_node='HR';

INSERT INTO t_case_action(case_id,action_code,opinion,from_status,to_status,result_version)
SELECT case_id,'REROUTE_TRAINING','待认定学时转交人事处。',status,status,expected_version+1
FROM t_case WHERE biz_type='TRAINING' AND status='REGISTERED' AND COALESCE(current_node,'')<>'HR';

UPDATE t_case SET current_node='HR',expected_version=expected_version+1
WHERE biz_type='TRAINING' AND status='REGISTERED' AND COALESCE(current_node,'')<>'HR';
