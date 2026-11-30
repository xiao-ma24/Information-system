-- 通勤班次增加「驳回原因」字段（需同步数据字典与设计报告）
ALTER TABLE lg_vehicle_schedule
  ADD COLUMN reject_reason VARCHAR(200) NULL DEFAULT NULL COMMENT '驳回原因' AFTER approve_time;
