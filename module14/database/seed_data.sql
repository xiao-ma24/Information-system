-- =====================================================================
-- 后勤管理系统 · 演示数据（DML）
-- 请先执行 schema.sql 建好表结构，再执行本脚本。
-- 顺序即外键依赖顺序，请勿调整。
-- =====================================================================

SET NAMES utf8mb4;

-- lg_person：12 行
INSERT INTO `lg_person` (`person_id`, `person_code`, `name`, `gender`, `phone`, `department`, `position`, `employment_type`, `person_status`, `hire_date`, `person_category`) VALUES
  (1, '1001', '张伟', '男', '13800000001', '后勤管理处', '处长', '正式员工', 1, '2015-03-01', '后勤员工'),
  (2, '1002', '李娜', '女', '13800000002', '物业服务中心', '维修工', '正式员工', 1, '2018-06-15', '后勤员工'),
  (3, '1003', '王强', '男', '13800000003', '物业服务中心', '维修工', '劳务派遣', 1, '2020-09-01', '后勤员工'),
  (4, '1004', '赵敏', '女', '13800000004', '物业服务中心', '宿舍管理负责人', '正式员工', 1, '2016-07-01', '部门管理员'),
  (5, '1005', '陈刚', '男', '13800000005', '餐饮服务中心', '厨师长', '正式员工', 1, '2014-04-20', '后勤员工'),
  (6, '1006', '刘洋', '男', '13800000006', '车辆管理中心', '司机', '正式员工', 1, '2019-11-05', '后勤员工'),
  (7, '1007', '孙丽', '女', '13800000007', '计划管理科', '科员', '正式员工', 1, '2021-03-10', '后勤员工'),
  (8, '1008', '周涛', '男', '13800000008', '财务室', '会计', '正式员工', 1, '2017-08-22', '后勤员工'),
  (9, '20240101', '张小明', '男', '13900000009', '计算机与通信工程学院', NULL, NULL, 1, NULL, '学生'),
  (10, '20240102', '李小红', '女', '13900000010', '经济管理学院', NULL, NULL, 1, NULL, '学生'),
  (11, '20240103', '王小雨', '女', '13900000011', '外国语学院', NULL, NULL, 1, NULL, '学生'),
  (12, 'T2020001', '吴建国', '男', '13700000012', '计算机与通信工程学院', NULL, NULL, 1, NULL, '教职工');

-- lg_consumable：8 行
INSERT INTO `lg_consumable` (`consumable_id`, `item_code`, `item_name`, `category`, `spec`, `unit`, `stock_qty`, `safety_stock`, `storage_location`, `is_active`) VALUES
  (1, 'HC000001', '中性笔', '办公用品', '0.5mm 黑色', '支', 800.0, 200.0, 'A库-1架-2层', 1),
  (2, 'HC000002', 'A4复印纸', '办公用品', '70g 500张/包', '包', 150.0, 50.0, 'A库-1架-3层', 1),
  (3, 'HC000003', '消毒液', '清洁用品', '5L/桶', '桶', 40.0, 20.0, 'B库-2架-1层', 1),
  (4, 'HC000004', '地面清洁剂', '清洁用品', '1L/瓶', '瓶', 60.0, 25.0, 'B库-2架-2层', 1),
  (5, 'HC000005', 'LED灯管', '维修耗材', 'T8-18W', '支', 120.0, 40.0, 'C库-1架-1层', 1),
  (6, 'HC000006', '水龙头', '维修耗材', '4分', '个', 35.0, 30.0, 'C库-1架-4层', 1),
  (7, 'HC000007', '工作手套', '劳保用品', '均码', '双', 200.0, 80.0, 'D库-3架-1层', 1),
  (8, 'HC000008', '大米', '食堂物资', '25kg/袋', '袋', 30.0, 10.0, '食堂后厨仓', 1);

-- lg_dorm_building：3 行
INSERT INTO `lg_dorm_building` (`building_id`, `building_name`, `address`, `floor_count`) VALUES
  (1, '1号楼', '校本部学生公寓区1号楼', 6),
  (2, '2号楼', '校本部学生公寓区2号楼', 6),
  (3, '3号楼', '校本部学生公寓区3号楼', 5);

-- lg_commute_route：3 行
INSERT INTO `lg_commute_route` (`route_id`, `route_code`, `route_name`, `start_point`, `end_point`, `mileage`, `direction_desc`, `status`, `created_at`) VALUES
  (1, 'T01', '校本部—沙河校区', '校本部西门', '沙河校区南门', 18.5, '去程经停学院路、学知桥', 1, '2026-08-20 09:00:00'),
  (2, 'T02', '校本部—管庄校区', '校本部西门', '管庄校区东门', 22.0, '去程经停朝阳北路', 1, '2026-08-20 09:10:00'),
  (3, 'T03', '校本部—回龙观宿舍区', '校本部西门', '回龙观宿舍区', 15.2, '工作日早晚高峰运行', 1, '2026-08-20 09:20:00');

-- lg_code_sequence：8 行
INSERT INTO `lg_code_sequence` (`seq_id`, `biz_type`, `seq_date`, `current_value`, `updated_at`) VALUES
  (1, 'BX', '2026-11-24', 3, '2026-11-24 08:00:00'),
  (2, 'SY', '2026-11-24', 2, '2026-11-24 08:10:00'),
  (3, 'SF', '2026-11-24', 5, '2026-11-24 08:20:00'),
  (4, 'JF', '2026-11-24', 4, '2026-11-24 08:30:00'),
  (5, 'TS', '2026-11-24', 3, '2026-11-24 08:40:00'),
  (6, 'GG', '2026-11-24', 4, '2026-11-24 08:50:00'),
  (7, 'PB', '2026-11-24', 3, '2026-11-24 09:00:00'),
  (8, 'FJ', '2026-11-24', 4, '2026-11-24 09:10:00');

-- lg_dict_item：18 行
INSERT INTO `lg_dict_item` (`dict_id`, `dict_type`, `dict_code`, `dict_label`, `sort_no`, `status`, `remark`) VALUES
  (1, 'fault_type', '1', '水电', 1, 1, NULL),
  (2, 'fault_type', '2', '门窗', 2, 1, NULL),
  (3, 'fault_type', '3', '家具', 3, 1, NULL),
  (4, 'fault_type', '4', '网络', 4, 1, NULL),
  (5, 'fault_type', '5', '空调', 5, 1, NULL),
  (6, 'fault_type', '6', '其他', 6, 1, NULL),
  (7, 'complaint_type', '1', '服务态度', 1, 1, NULL),
  (8, 'complaint_type', '2', '食品安全', 2, 1, NULL),
  (9, 'complaint_type', '3', '环境卫生', 3, 1, NULL),
  (10, 'complaint_type', '4', '收费争议', 4, 1, NULL),
  (11, 'complaint_type', '5', '维修质量', 5, 1, NULL),
  (12, 'complaint_type', '6', '其他', 6, 1, NULL),
  (13, 'charge_item', '1', '住宿费', 1, 1, NULL),
  (14, 'charge_item', '2', '餐费', 2, 1, NULL),
  (15, 'charge_item', '3', '维修费', 3, 1, NULL),
  (16, 'charge_item', '4', '物业费', 4, 1, NULL),
  (17, 'charge_item', '5', '停车费', 5, 1, NULL),
  (18, 'charge_item', '6', '水电费', 6, 1, NULL);

-- lg_schedule：6 行
INSERT INTO `lg_schedule` (`schedule_id`, `person_id`, `work_date`, `shift_type`, `start_time`, `end_time`, `work_area`, `schedule_status`, `creator_id`, `created_at`) VALUES
  (1, 2, '2026-11-24', '早班', '08:00:00', '12:00:00', '教学楼A区', 1, 7, '2026-11-20 09:00:00'),
  (2, 3, '2026-11-24', '中班', '12:00:00', '18:00:00', '教学楼A区', 1, 7, '2026-11-20 09:05:00'),
  (3, 2, '2026-11-25', '晚班', '18:00:00', '22:00:00', '宿舍B栋', 0, 7, '2026-11-20 09:10:00'),
  (4, 3, '2026-11-25', '早班', '08:00:00', '12:00:00', '宿舍B栋', 0, 7, '2026-11-20 09:15:00'),
  (5, 4, '2026-11-24', '早班', '07:00:00', '15:00:00', '1号楼值班室', 1, 7, '2026-11-20 09:20:00'),
  (6, 4, '2026-11-25', '中班', '15:00:00', '23:00:00', '1号楼值班室', 0, 7, '2026-11-20 09:25:00');

-- lg_charge_bill：6 行
INSERT INTO `lg_charge_bill` (`charge_id`, `bill_no`, `person_id`, `charge_item`, `amount`, `fee_period`, `due_date`, `charge_status`, `bill_date`, `source_type`, `source_id`, `remark`) VALUES
  (1, 'SF202611010001', 9, '住宿费', 400.0, '2026-11', '2026-11-30', 2, '2026-11-01', NULL, NULL, '四人间月租'),
  (2, 'SF202611010002', 10, '住宿费', 400.0, '2026-11', '2026-11-30', 1, '2026-11-01', NULL, NULL, '四人间月租'),
  (3, 'SF202611010003', 11, '住宿费', 400.0, '2026-11', '2026-11-30', 0, '2026-11-01', NULL, NULL, '四人间月租'),
  (4, 'SF202611050001', 9, '餐费', 50.0, '2026-11', '2026-11-20', 2, '2026-11-05', NULL, NULL, '餐卡充值'),
  (5, 'SF202611100001', 6, '停车费', 12.0, '2026-11-10', '2026-11-15', 2, '2026-11-10', 'PARKING', 1, '由停车记录生成'),
  (6, 'SF202611150001', 1, '维修费', 80.0, '2026-11', '2026-11-30', 3, '2026-11-15', 'REPAIR', 1, '关联工单已取消，账单作废');

-- lg_repair_order：5 行
INSERT INTO `lg_repair_order` (`repair_id`, `order_no`, `reporter_id`, `location`, `fault_type`, `description`, `urgency`, `repair_status`, `handler_id`, `reported_at`, `finished_at`, `handle_result`, `cancel_reason`, `cancelled_at`) VALUES
  (1, 'BX202611130001', 9, '1号楼301室', '水电', '卫生间水龙头漏水，无法关紧', 2, 2, 2, '2026-11-13 08:30:00', '2026-11-13 11:00:00', '更换水龙头密封圈，已恢复正常', NULL, NULL),
  (2, 'BX202611140001', 10, '教学楼A区305教室', '门窗', '教室窗户合页松动，关闭不严', 1, 1, 3, '2026-11-14 09:00:00', NULL, NULL, NULL, NULL),
  (3, 'BX202611150001', 11, '2号楼201室', '家具', '书桌抽屉滑轨断裂', 1, 0, NULL, '2026-11-15 15:20:00', NULL, NULL, NULL, NULL),
  (4, 'BX202611160001', 9, '3号楼101室', '网络', '宿舍网口无法上网', 2, 2, 3, '2026-11-16 10:10:00', '2026-11-16 14:30:00', '更换网线并重配交换机端口', NULL, NULL),
  (5, 'BX202611170001', 10, '图书馆二层', '空调', '空调不制冷，出风为常温', 3, 3, NULL, '2026-11-17 13:40:00', NULL, NULL, '报修人确认设备正常，申请取消', '2026-11-17 15:00:00');

-- lg_dormitory：5 行
INSERT INTO `lg_dormitory` (`dorm_id`, `dorm_no`, `building_id`, `room_no`, `floor_no`, `room_type`, `bed_count`, `dorm_status`, `manager_id`) VALUES
  (1, '1号楼-301', 1, '301', 3, '四人间', 4, 0, 4),
  (2, '1号楼-302', 1, '302', 3, '四人间', 4, 0, 4),
  (3, '2号楼-201', 2, '201', 2, '六人间', 6, 0, 4),
  (4, '2号楼-202', 2, '202', 2, '四人间', 4, 1, 4),
  (5, '3号楼-101', 3, '101', 1, '双人间', 2, 0, 4);

-- lg_requisition：5 行
INSERT INTO `lg_requisition` (`requisition_id`, `requisition_no`, `applicant_id`, `department`, `apply_date`, `purpose`, `requisition_status`, `approver_id`, `approved_at`, `plan_check_status`, `plan_check_by`, `plan_check_at`, `budget_check_status`, `budget_check_by`, `budget_check_at`, `remark`) VALUES
  (1, 'SY202611180001', 2, '物业服务中心', '2026-11-18', '教学楼A区日常保洁消耗品补充', 2, 1, '2026-11-18 10:00:00', 1, 7, '2026-11-18 11:00:00', 1, 8, '2026-11-18 15:00:00', '已发放'),
  (2, 'SY202611190001', 3, '物业服务中心', '2026-11-19', '维修班组工具耗材领用', 1, 1, '2026-11-19 09:30:00', 1, 7, '2026-11-19 10:20:00', 0, NULL, NULL, '待预算核对'),
  (3, 'SY202611200001', 4, '住宿服务中心', '2026-11-20', '1号楼值班室清洁用品补充', 3, 1, '2026-11-20 09:00:00', 2, 7, '2026-11-20 10:00:00', 0, NULL, NULL, '计划核对退回：数量超出月度计划'),
  (4, 'SY202611210001', 5, '餐饮服务中心', '2026-11-21', '后厨劳保用品领用', 0, NULL, NULL, 0, NULL, NULL, 0, NULL, NULL, '待审批'),
  (5, 'SY202611220001', 2, '物业服务中心', '2026-11-22', '冬季防滑物资领用', 4, NULL, NULL, 0, NULL, NULL, 0, NULL, NULL, '申领人主动取消');

-- lg_meal_card：5 行
INSERT INTO `lg_meal_card` (`card_no`, `person_id`, `balance`, `open_date`, `card_status`) VALUES
  ('CK00000001', 9, 156.5, '2024-09-01', 0),
  ('CK00000002', 10, 88.0, '2024-09-01', 0),
  ('CK00000003', 11, 0.0, '2024-09-01', 1),
  ('CK00000004', 2, 320.0, '2018-06-20', 0),
  ('CK00000005', 5, 45.0, '2014-05-01', 0);

-- lg_canteen_window：4 行
INSERT INTO `lg_canteen_window` (`window_id`, `window_name`, `location`, `manager_id`, `window_status`) VALUES
  (1, '1号窗口', '第二食堂一层', 5, 0),
  (2, '3号窗口', '第二食堂一层', 5, 0),
  (3, '面食窗口', '第一食堂二层', 5, 0),
  (4, '清真窗口', '第一食堂一层', 5, 2);

-- lg_file_index：4 行
INSERT INTO `lg_file_index` (`file_id`, `file_name`, `file_path`, `file_type`, `file_size`, `uploader_id`, `uploaded_at`) VALUES
  (1, '关于2026年冬季供暖的通知.pdf', '/files/notice/20261110-heating.pdf', 'pdf', 245760, 7, '2026-11-10 09:15:00'),
  (2, '关于食堂满意度调查的公告.pdf', '/files/notice/20261112-canteen.pdf', 'pdf', 189440, 5, '2026-11-12 14:30:00'),
  (3, '投诉证据照片1.jpg', '/files/complaint/20261113-evidence1.jpg', 'jpg', 1048576, 9, '2026-11-13 09:18:00'),
  (4, '投诉证据照片2.jpg', '/files/complaint/20261114-evidence2.jpg', 'jpg', 786432, 10, '2026-11-14 12:38:00');

-- lg_vehicle：4 行
INSERT INTO `lg_vehicle` (`vehicle_id`, `plate_no`, `vehicle_type`, `seat_count`, `owner_dept`, `driver_id`, `vehicle_status`, `inspect_due_date`, `remark`, `created_at`) VALUES
  (1, '京A12345', '大中型客车', 45, '车辆管理中心', 6, 1, '2027-03-15', '校车1号', '2024-01-10 09:00:00'),
  (2, '京A12346', '大中型客车', 45, '车辆管理中心', 6, 1, '2027-05-20', '校车2号', '2024-01-10 09:10:00'),
  (3, '京B88888', '商务车', 7, '车辆管理中心', NULL, 1, '2027-01-08', '公务用车', '2024-02-18 10:00:00'),
  (4, '京C66666', '面包车', 9, '车辆管理中心', 6, 2, '2026-12-01', '维修中，暂不排班', '2024-03-05 11:00:00');

-- lg_query_theme：6 行
INSERT INTO `lg_query_theme` (`theme_id`, `theme_code`, `theme_name`, `source_table`, `condition_fields`, `order_clause`, `theme_status`, `maintain_dept`, `created_by`, `created_at`, `remark`) VALUES
  (1, 'repair_progress', '报修进度查询', 'lg_repair_order', 'order_no,reporter_id,repair_status', 'reported_at DESC', 1, '办公室', 7, '2026-11-01 09:00:00', '面向学生与教职工'),
  (2, 'requisition_progress', '申领进度查询', 'lg_requisition', 'requisition_no,applicant_id,requisition_status', 'created_at DESC', 1, '办公室', 7, '2026-11-01 09:10:00', '面向后勤员工'),
  (3, 'charge_status', '收费缴费查询', 'lg_charge_bill', 'bill_no,person_id,charge_status', 'bill_date DESC', 1, '办公室', 8, '2026-11-01 09:20:00', '面向学生与后勤员工'),
  (4, 'dorm_checkin', '住宿信息查询', 'lg_dorm_checkin', 'person_id,bed_id', 'checkin_date DESC', 1, '办公室', 7, '2026-11-01 09:30:00', '面向部门管理员'),
  (5, 'complaint_progress', '投诉进度查询', 'lg_complaint_order', 'complaint_no,complainant_id,complaint_status', 'complained_at DESC', 1, '办公室', 7, '2026-11-01 09:40:00', '面向学生'),
  (6, 'vehicle_schedule', '通勤班次查询', 'lg_vehicle_schedule', 'work_date,route_id,vehicle_id', 'departure_time ASC', 1, '办公室', 7, '2026-11-01 09:50:00', '全校公开');

-- lg_parking_permit：4 行
INSERT INTO `lg_parking_permit` (`permit_id`, `plate_no`, `permit_type`, `owner_person_id`, `valid_from`, `valid_to`, `status`, `created_at`) VALUES
  (1, '京A12345', 1, 6, '2026-01-01', NULL, 1, '2026-01-01 08:00:00'),
  (2, '京B88888', 1, 1, '2026-01-01', '2026-12-31', 1, '2026-01-01 08:10:00'),
  (3, '京N12345', 2, 12, '2026-11-20', '2026-11-22', 1, '2026-11-18 16:00:00'),
  (4, '京P66666', 2, NULL, '2026-11-18', '2026-11-18', 2, '2026-11-17 09:00:00');

-- lg_fee_standard：6 行
INSERT INTO `lg_fee_standard` (`standard_id`, `charge_item`, `vehicle_type`, `billing_unit`, `unit_price`, `free_minutes`, `effective_from`, `effective_to`, `status`, `created_by`, `created_at`, `remark`) VALUES
  (1, '停车费', '校内车辆', '分钟', 0.0, 0, '2026-01-01', NULL, 1, 8, '2026-01-01 08:00:00', '校内车辆免费'),
  (2, '停车费', '校外车辆', '分钟', 0.05, 15, '2026-01-01', NULL, 1, 8, '2026-01-01 08:05:00', '15分钟内免费，每20分钟1元'),
  (3, '停车费', '特种车辆', '分钟', 0.0, 0, '2026-01-01', NULL, 1, 8, '2026-01-01 08:10:00', '特种车辆免收'),
  (4, '水电费', NULL, '度', 0.52, 0, '2026-09-01', NULL, 1, 8, '2026-08-25 10:00:00', '居民电价'),
  (5, '住宿费', NULL, '月', 400.0, 0, '2026-09-01', '2027-07-31', 1, 8, '2026-08-25 10:10:00', '四人间标准'),
  (6, '物业费', NULL, '平方米', 3.2, 0, '2026-01-01', NULL, 0, 8, '2026-01-01 10:00:00', '旧标准，已停用');

-- lg_audit_log：5 行
INSERT INTO `lg_audit_log` (`log_id`, `user_id`, `action`, `business_type`, `business_id`, `detail`, `client_ip`, `created_at`) VALUES
  (1, 7, 'LOGIN', NULL, NULL, '登录成功', '10.12.30.5', '2026-11-24 08:00:00'),
  (2, 7, 'QUERY', '报修', 1, 'condition=order_no:BX202611130001', '10.12.30.5', '2026-11-24 08:05:00'),
  (3, 8, 'PAYMENT', '收费', 1, 'charge_id=1,amount=400.00,method=微信', '10.12.30.6', '2026-11-24 08:30:00'),
  (4, 1, 'EXPORT', '申领', 1, '导出 2026-11 申领汇总', '10.12.30.7', '2026-11-24 09:10:00'),
  (5, 2, 'UPDATE', '报修', 2, 'status:1->2, handler_id=3', '10.12.30.21', '2026-11-24 09:40:00');

-- lg_payment_bill：4 行
INSERT INTO `lg_payment_bill` (`payment_id`, `payment_no`, `charge_id`, `payer_id`, `paid_amount`, `pay_method`, `transaction_no`, `paid_at`, `payment_status`, `operator_id`) VALUES
  (1, 'JF202611010001', 1, 9, 400.0, 3, 'WX202611010001', '2026-11-01 10:20:00', 1, 8),
  (2, 'JF202611020001', 2, 10, 200.0, 4, 'AL202611020001', '2026-11-02 11:05:00', 1, 8),
  (3, 'JF202611050001', 4, 9, 50.0, 3, 'WX202611050001', '2026-11-05 12:30:00', 1, 8),
  (4, 'JF202611100001', 5, 6, 12.0, 5, NULL, '2026-11-10 18:00:00', 1, 8);

-- lg_complaint_order：3 行
INSERT INTO `lg_complaint_order` (`complaint_id`, `complaint_no`, `complainant_id`, `complaint_target`, `responsible_dept`, `complaint_type`, `content_file_id`, `complained_at`, `complaint_status`, `handler_id`, `result`, `closed_at`) VALUES
  (1, 'TS202611130001', 9, '1号楼宿管值班室', '住宿服务中心', '服务态度', 3, '2026-11-13 09:20:00', 1, 4, NULL, NULL),
  (2, 'TS202611140001', 10, '第二食堂3号窗口', '餐饮服务中心', '食品安全', 4, '2026-11-14 12:40:00', 2, 5, '已核实为餐品温度不足，要求窗口整改并复检合格', '2026-11-15 16:00:00'),
  (3, 'TS202611150001', 11, '维修班组', '物业服务中心', '维修质量', 3, '2026-11-15 18:10:00', 0, NULL, NULL, NULL);

-- lg_bed：14 行
INSERT INTO `lg_bed` (`bed_id`, `dorm_id`, `bed_no`, `bed_status`) VALUES
  (1, 1, '1', 0),
  (2, 1, '2', 0),
  (3, 1, '3', 0),
  (4, 1, '4', 0),
  (5, 2, '1', 0),
  (6, 2, '2', 0),
  (7, 2, '3', 0),
  (8, 2, '4', 0),
  (9, 3, '1', 0),
  (10, 3, '2', 0),
  (11, 3, '3', 0),
  (12, 3, '4', 0),
  (13, 5, '1', 0),
  (14, 5, '2', 0);

-- lg_notice：4 行
INSERT INTO `lg_notice` (`notice_id`, `title`, `notice_type`, `content_file_id`, `publisher_id`, `published_at`, `reviewer_id`, `reviewed_at`, `review_opinion`, `notice_status`) VALUES
  (1, '关于2026年冬季供暖的通知', '通知', 1, 7, '2026-11-10 10:00:00', 1, '2026-11-10 09:40:00', '同意发布', 2),
  (2, '关于食堂满意度调查的公告', '公示', 2, 5, '2026-11-12 15:00:00', 1, '2026-11-12 14:40:00', '同意发布', 2),
  (3, '后勤管理处物业服务考核办法（征求意见稿）', '制度', NULL, 7, NULL, 1, '2026-11-20 16:00:00', '退回：请补充考核指标与分值', 3),
  (4, '2026年寒假前后勤服务安排', '通知', NULL, 7, NULL, NULL, NULL, NULL, 0);

-- lg_requisition_detail：7 行
INSERT INTO `lg_requisition_detail` (`requisition_id`, `item_type`, `item_id`, `quantity`) VALUES
  (1, 1, 3, 10.0),
  (1, 1, 4, 8.0),
  (2, 1, 5, 20.0),
  (2, 1, 6, 5.0),
  (3, 1, 1, 30.0),
  (4, 1, 7, 50.0),
  (5, 1, 7, 20.0);

-- lg_vehicle_schedule：4 行
INSERT INTO `lg_vehicle_schedule` (`vschedule_id`, `work_date`, `route_id`, `vehicle_id`, `driver_id`, `trip_direction`, `departure_time`, `arrive_time`, `schedule_status`, `approver_id`, `approve_time`, `creator_id`, `created_at`) VALUES
  (1, '2026-11-24', 1, 1, 6, '去程', '07:00:00', '07:45:00', 2, 1, '2026-11-20 10:00:00', 7, '2026-11-20 09:30:00'),
  (2, '2026-11-24', 1, 1, 6, '返程', '17:30:00', '18:15:00', 2, 1, '2026-11-20 10:05:00', 7, '2026-11-20 09:35:00'),
  (3, '2026-11-24', 2, 2, 6, '去程', '07:10:00', '08:00:00', 1, 1, '2026-11-20 10:10:00', 7, '2026-11-20 09:40:00'),
  (4, '2026-11-25', 3, 3, 6, '去程', '07:30:00', '08:05:00', 0, NULL, NULL, 7, '2026-11-21 09:00:00');

-- lg_query_auth：6 行
INSERT INTO `lg_query_auth` (`auth_id`, `theme_id`, `role_code`, `dept_code`, `data_scope`, `auth_status`, `created_by`, `created_at`, `remark`) VALUES
  (1, 1, '学生', NULL, 1, 1, 7, '2026-11-01 10:00:00', '仅本人报修'),
  (2, 1, '后勤员工', '物业服务中心', 2, 1, 7, '2026-11-01 10:05:00', '本部门报修'),
  (3, 2, '后勤员工', '物业服务中心', 2, 1, 7, '2026-11-01 10:10:00', '本部门申领'),
  (4, 3, '学生', NULL, 1, 1, 8, '2026-11-01 10:15:00', '仅本人账单'),
  (5, 4, '部门管理员', NULL, 3, 1, 7, '2026-11-01 10:20:00', '全校住宿信息'),
  (6, 6, '教职工', NULL, 3, 1, 7, '2026-11-01 10:25:00', '通勤班次公开');

-- lg_query_log：6 行
INSERT INTO `lg_query_log` (`log_id`, `user_id`, `theme_id`, `condition_digest`, `result_count`, `result_code`, `client_ip`, `query_at`, `retention_until`) VALUES
  (1, 9, 1, 'order_no=BX202611130001', 1, 0, '10.12.30.21', '2026-11-13 12:00:00', '2027-05-13'),
  (2, 10, 1, 'reporter_id=10', 2, 0, '10.12.30.22', '2026-11-14 09:30:00', '2027-05-14'),
  (3, 2, 2, 'department=物业服务中心', 3, 0, '10.12.30.5', '2026-11-18 11:30:00', '2027-05-18'),
  (4, 11, 4, 'person_id=11', 1, 0, '10.12.30.23', '2026-11-20 08:00:00', '2027-05-20'),
  (5, 9, 1, 'order_no=BX999999', 0, 1, '10.12.30.21', '2026-11-21 10:00:00', '2027-05-21'),
  (6, 5, 3, 'charge_status=2', 0, 2, '10.12.30.6', '2026-11-22 09:00:00', '2027-05-22');

-- lg_parking_record：4 行
INSERT INTO `lg_parking_record` (`parking_id`, `plate_no`, `vehicle_type`, `permit_id`, `entry_time`, `exit_time`, `gate_released`, `created_at`, `updated_at`) VALUES
  (1, '京A12345', '校内车辆', 1, '2026-11-10 08:00:00', '2026-11-10 18:00:00', 1, '2026-11-10 08:00:00', '2026-11-10 18:00:00'),
  (2, '京N12345', '校外车辆', 3, '2026-11-20 14:00:00', NULL, 0, '2026-11-20 14:00:00', '2026-11-20 14:00:00'),
  (3, '京X00001', '校外车辆', NULL, '2026-11-11 10:00:00', '2026-11-11 12:30:00', 1, '2026-11-11 10:00:00', '2026-11-11 12:30:00'),
  (4, '京B88888', '校内车辆', 2, '2026-11-22 07:30:00', NULL, 1, '2026-11-22 07:30:00', '2026-11-22 07:30:00');

-- lg_meter_reading：4 行
INSERT INTO `lg_meter_reading` (`reading_id`, `meter_no`, `dorm_id`, `period`, `prev_reading`, `curr_reading`, `unit_price`, `reader_id`, `read_at`, `remark`) VALUES
  (1, 'EM-1-301', 1, '2026-11', 1250.0, 1310.0, 0.52, 2, '2026-11-05 10:00:00', '电表'),
  (2, 'EM-1-302', 2, '2026-11', 980.0, 1020.0, 0.52, 2, '2026-11-05 10:10:00', '电表'),
  (3, 'WM-1-301', 1, '2026-11', 320.0, 328.0, 4.1, 2, '2026-11-05 10:20:00', '水表'),
  (4, 'EM-2-201', 3, '2026-11', 2100.0, 2185.0, 0.52, 3, '2026-11-06 09:30:00', '电表');

-- lg_query_field_map：10 行
INSERT INTO `lg_query_field_map` (`map_id`, `theme_id`, `role_code`, `field_code`, `visible_type`, `mask_rule`, `sort_no`, `remark`) VALUES
  (1, 1, '学生', 'order_no', 1, NULL, 1, NULL),
  (2, 1, '学生', 'repair_status', 1, NULL, 2, NULL),
  (3, 1, '学生', 'handler_id', 0, NULL, 3, '不返回处理人'),
  (4, 1, '学生', 'reporter_id', 2, 'name:1', 4, '脱敏'),
  (5, 2, '后勤员工', 'requisition_no', 1, NULL, 1, NULL),
  (6, 2, '后勤员工', 'requisition_status', 1, NULL, 2, NULL),
  (7, 3, '学生', 'amount', 1, NULL, 3, NULL),
  (8, 4, '部门管理员', 'person_id', 1, NULL, 1, NULL),
  (9, 4, '部门管理员', 'bed_id', 1, NULL, 2, NULL),
  (10, 6, '教职工', 'departure_time', 1, NULL, 2, NULL);

-- lg_dorm_apply：5 行
INSERT INTO `lg_dorm_apply` (`apply_id`, `apply_no`, `apply_type`, `applicant_id`, `department`, `semester`, `room_type`, `expect_checkin_date`, `expect_checkout_date`, `bed_id`, `apply_reason`, `approve_status`, `approver_id`, `approved_at`, `approve_opinion`, `created_at`) VALUES
  (1, 'ZS202608200001', 1, 9, '计算机与通信工程学院', '2026-2027-1', '四人间', '2026-09-01', NULL, 1, '新生入学住宿', 1, 4, '2026-08-25 10:00:00', '同意', '2026-08-20 09:00:00'),
  (2, 'ZS202608200002', 1, 10, '经济管理学院', '2026-2027-1', '四人间', '2026-09-01', NULL, 5, '新生入学住宿', 1, 4, '2026-08-25 10:10:00', '同意', '2026-08-20 09:10:00'),
  (3, 'ZS202608200003', 1, 11, '外国语学院', '2026-2027-1', '双人间', '2026-09-01', NULL, 13, '新生入学住宿', 1, 4, '2026-08-25 10:20:00', '同意', '2026-08-20 09:20:00'),
  (4, 'ZS202611180001', 2, 11, '外国语学院', '2026-2027-1', NULL, NULL, '2026-12-31', 13, '赴境外交换，申请退宿', 1, 4, '2026-11-19 09:00:00', '同意退宿', '2026-11-18 16:00:00'),
  (5, 'ZS202611200001', 1, 12, '计算机与通信工程学院', '2026-2027-1', '单人间', '2026-12-01', NULL, NULL, '教师周转住宿申请', 0, NULL, NULL, NULL, '2026-11-20 11:00:00');

-- lg_dorm_change：2 行
INSERT INTO `lg_dorm_change` (`change_id`, `person_id`, `old_bed_id`, `new_bed_id`, `apply_reason`, `apply_at`, `approve_status`, `approver_id`, `approved_at`, `change_date`, `status`) VALUES
  (1, 10, 5, 6, '室友作息差异，申请调换', '2026-10-10 09:00:00', 1, 4, '2026-10-12 10:00:00', '2026-10-15', 1),
  (2, 9, 1, 3, '希望靠近阳台采光', '2026-11-15 14:00:00', 0, NULL, NULL, NULL, 0);

-- lg_complaint_trace：6 行
INSERT INTO `lg_complaint_trace` (`trace_id`, `complaint_id`, `action`, `from_status`, `to_status`, `operator_id`, `opinion`, `created_at`) VALUES
  (1, 1, 'CREATE', NULL, 0, 9, '提交投诉', '2026-11-13 09:20:00'),
  (2, 1, 'ASSIGN', 0, 1, 4, '分派至住宿服务中心', '2026-11-13 10:00:00'),
  (3, 2, 'CREATE', NULL, 0, 10, '提交投诉', '2026-11-14 12:40:00'),
  (4, 2, 'ASSIGN', 0, 1, 5, '分派至餐饮服务中心', '2026-11-14 13:10:00'),
  (5, 2, 'CLOSE', 1, 2, 5, '已整改并复检合格', '2026-11-15 16:00:00'),
  (6, 3, 'CREATE', NULL, 0, 11, '提交投诉', '2026-11-15 18:10:00');

-- lg_dorm_checkin：3 行
INSERT INTO `lg_dorm_checkin` (`checkin_id`, `apply_id`, `person_id`, `bed_id`, `checkin_date`, `operator_id`, `status`, `remark`, `created_at`) VALUES
  (1, 1, 9, 1, '2026-09-01', 4, 1, NULL, '2026-09-01 09:00:00'),
  (2, 2, 10, 5, '2026-09-01', 4, 1, NULL, '2026-09-01 09:10:00'),
  (3, 3, 11, 13, '2026-09-01', 4, 1, NULL, '2026-09-01 09:20:00');

-- lg_dorm_checkout：1 行
INSERT INTO `lg_dorm_checkout` (`checkout_id`, `person_id`, `bed_id`, `apply_id`, `item_check_result`, `settlement_amount`, `checkout_date`, `operator_id`, `status`, `remark`, `created_at`) VALUES
  (1, 11, 13, 4, 0, 0.0, NULL, 4, 0, '待核验物品、待结算水电', '2026-11-18 16:30:00');

COMMIT;
