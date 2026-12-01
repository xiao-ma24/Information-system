-- 来源：用户2026-11-30确认的培养进程核对简化与送达学位管理要求。
-- 每个已发布核对版本只送达一次，保留送达时快照；不改写M2资格或论文阶段。
CREATE TABLE IF NOT EXISTS m1_progress_degree_handoff (
 check_id VARCHAR(32) PRIMARY KEY,
 student_id CHAR(20) NOT NULL,
 unit_id VARCHAR(80) NOT NULL,
 batch_id VARCHAR(80) NOT NULL,
 summary_json MEDIUMTEXT NOT NULL,
 sent_by VARCHAR(80) NOT NULL,
 sent_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (check_id) REFERENCES m1_progress_check(check_id),
 INDEX idx_progress_degree_scope (unit_id,batch_id,student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
