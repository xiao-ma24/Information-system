-- 用户授权：同一岗位被拒绝或撤销后可以再次申请，保留旧申请记录。
-- 仅用于 001 原始结构的 MySQL 已有库；执行前确认旧唯一索引名为 job_id。
-- 单条 ALTER 保留全部旧记录并将其标为第 1 次申请；新库直接使用更新后的 001。
-- 已迁移的库不重复执行；服务启动不自动迁移。
ALTER TABLE m3_appointment
    ADD COLUMN attempt_no INT NOT NULL DEFAULT 1 AFTER batch_id,
    ADD CONSTRAINT uq_m3_appointment_attempt UNIQUE(job_id,student_id,attempt_no),
    ADD CONSTRAINT ck_m3_appointment_attempt CHECK(attempt_no > 0),
    DROP INDEX job_id;
