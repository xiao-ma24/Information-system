-- 数据导入验收（只读）。预期合计 200 行。

-- 1) 一张表都不落的精确行数
SELECT 'lg_person' AS 表名, COUNT(*) AS 行数 FROM `lg_person`
UNION ALL
SELECT 'lg_consumable' AS 表名, COUNT(*) AS 行数 FROM `lg_consumable`
UNION ALL
SELECT 'lg_dorm_building' AS 表名, COUNT(*) AS 行数 FROM `lg_dorm_building`
UNION ALL
SELECT 'lg_commute_route' AS 表名, COUNT(*) AS 行数 FROM `lg_commute_route`
UNION ALL
SELECT 'lg_code_sequence' AS 表名, COUNT(*) AS 行数 FROM `lg_code_sequence`
UNION ALL
SELECT 'lg_dict_item' AS 表名, COUNT(*) AS 行数 FROM `lg_dict_item`
UNION ALL
SELECT 'lg_schedule' AS 表名, COUNT(*) AS 行数 FROM `lg_schedule`
UNION ALL
SELECT 'lg_charge_bill' AS 表名, COUNT(*) AS 行数 FROM `lg_charge_bill`
UNION ALL
SELECT 'lg_repair_order' AS 表名, COUNT(*) AS 行数 FROM `lg_repair_order`
UNION ALL
SELECT 'lg_dormitory' AS 表名, COUNT(*) AS 行数 FROM `lg_dormitory`
UNION ALL
SELECT 'lg_requisition' AS 表名, COUNT(*) AS 行数 FROM `lg_requisition`
UNION ALL
SELECT 'lg_meal_card' AS 表名, COUNT(*) AS 行数 FROM `lg_meal_card`
UNION ALL
SELECT 'lg_canteen_window' AS 表名, COUNT(*) AS 行数 FROM `lg_canteen_window`
UNION ALL
SELECT 'lg_file_index' AS 表名, COUNT(*) AS 行数 FROM `lg_file_index`
UNION ALL
SELECT 'lg_vehicle' AS 表名, COUNT(*) AS 行数 FROM `lg_vehicle`
UNION ALL
SELECT 'lg_query_theme' AS 表名, COUNT(*) AS 行数 FROM `lg_query_theme`
UNION ALL
SELECT 'lg_parking_permit' AS 表名, COUNT(*) AS 行数 FROM `lg_parking_permit`
UNION ALL
SELECT 'lg_fee_standard' AS 表名, COUNT(*) AS 行数 FROM `lg_fee_standard`
UNION ALL
SELECT 'lg_audit_log' AS 表名, COUNT(*) AS 行数 FROM `lg_audit_log`
UNION ALL
SELECT 'lg_payment_bill' AS 表名, COUNT(*) AS 行数 FROM `lg_payment_bill`
UNION ALL
SELECT 'lg_complaint_order' AS 表名, COUNT(*) AS 行数 FROM `lg_complaint_order`
UNION ALL
SELECT 'lg_bed' AS 表名, COUNT(*) AS 行数 FROM `lg_bed`
UNION ALL
SELECT 'lg_notice' AS 表名, COUNT(*) AS 行数 FROM `lg_notice`
UNION ALL
SELECT 'lg_requisition_detail' AS 表名, COUNT(*) AS 行数 FROM `lg_requisition_detail`
UNION ALL
SELECT 'lg_vehicle_schedule' AS 表名, COUNT(*) AS 行数 FROM `lg_vehicle_schedule`
UNION ALL
SELECT 'lg_query_auth' AS 表名, COUNT(*) AS 行数 FROM `lg_query_auth`
UNION ALL
SELECT 'lg_query_log' AS 表名, COUNT(*) AS 行数 FROM `lg_query_log`
UNION ALL
SELECT 'lg_parking_record' AS 表名, COUNT(*) AS 行数 FROM `lg_parking_record`
UNION ALL
SELECT 'lg_meter_reading' AS 表名, COUNT(*) AS 行数 FROM `lg_meter_reading`
UNION ALL
SELECT 'lg_query_field_map' AS 表名, COUNT(*) AS 行数 FROM `lg_query_field_map`
UNION ALL
SELECT 'lg_dorm_apply' AS 表名, COUNT(*) AS 行数 FROM `lg_dorm_apply`
UNION ALL
SELECT 'lg_dorm_change' AS 表名, COUNT(*) AS 行数 FROM `lg_dorm_change`
UNION ALL
SELECT 'lg_complaint_trace' AS 表名, COUNT(*) AS 行数 FROM `lg_complaint_trace`
UNION ALL
SELECT 'lg_dorm_checkin' AS 表名, COUNT(*) AS 行数 FROM `lg_dorm_checkin`
UNION ALL
SELECT 'lg_dorm_checkout' AS 表名, COUNT(*) AS 行数 FROM `lg_dorm_checkout`;

-- 2) 合计，预期 200
SELECT SUM(行数) AS 总行数 FROM (
  SELECT COUNT(*) AS 行数 FROM `lg_person`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_consumable`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_dorm_building`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_commute_route`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_code_sequence`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_dict_item`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_schedule`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_charge_bill`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_repair_order`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_dormitory`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_requisition`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_meal_card`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_canteen_window`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_file_index`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_vehicle`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_query_theme`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_parking_permit`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_fee_standard`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_audit_log`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_payment_bill`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_complaint_order`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_bed`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_notice`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_requisition_detail`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_vehicle_schedule`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_query_auth`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_query_log`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_parking_record`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_meter_reading`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_query_field_map`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_dorm_apply`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_dorm_change`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_complaint_trace`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_dorm_checkin`
UNION ALL
  SELECT COUNT(*) AS 行数 FROM `lg_dorm_checkout`
) t;

-- 3) 联查验证：申领单 + 申领人 + 明细 + 物品（外键是否真的连通）
SELECT r.requisition_no AS 申领单号,
       p.name           AS 申领人,
       r.department     AS 部门,
       r.requisition_status AS 状态,
       c.item_name      AS 物品,
       d.quantity       AS 数量
  FROM lg_requisition r
  JOIN lg_person p  ON p.person_id = r.applicant_id
  JOIN lg_requisition_detail d ON d.requisition_id = r.requisition_id
  LEFT JOIN lg_consumable c   ON c.consumable_id = d.item_id
 ORDER BY r.requisition_no, c.item_name;

-- 4) 排班 + 人员联查
SELECT s.work_date AS 日期, p.name AS 人员, s.shift_type AS 班次,
       s.start_time AS 开始, s.end_time AS 结束, s.work_area AS 区域
  FROM lg_schedule s
  JOIN lg_person p ON p.person_id = s.person_id
 ORDER BY s.work_date, s.start_time;

-- 5) 孤儿数据检查（每条都应为 0）
SELECT
  (SELECT COUNT(*) FROM lg_schedule s LEFT JOIN lg_person p ON p.person_id = s.person_id WHERE p.person_id IS NULL) AS 排班孤儿,
  (SELECT COUNT(*) FROM lg_requisition_detail d LEFT JOIN lg_requisition r ON r.requisition_id = d.requisition_id WHERE r.requisition_id IS NULL) AS 申领明细孤儿,
  (SELECT COUNT(*) FROM lg_bed b LEFT JOIN lg_dormitory m ON m.dorm_id = b.dorm_id WHERE m.dorm_id IS NULL) AS 床位孤儿,
  (SELECT COUNT(*) FROM lg_dorm_checkin c LEFT JOIN lg_bed b ON b.bed_id = c.bed_id WHERE b.bed_id IS NULL) AS 入住孤儿;
