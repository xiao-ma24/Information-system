-- =====================================================================
-- 后勤管理系统 · 数据库建表脚本
-- 数据库: logistics_mgmt    依据: 数据字典（4）.xlsx（35 张表 / 326 字段）
-- 引擎: InnoDB    字符集: utf8mb4    外键: 删除 RESTRICT / 更新 CASCADE
-- 用于新建的空 logistics_mgmt 库。执行前先选择此库。
-- =====================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------
-- 01. 人员（lg_person）· 主要表 · 11 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_person` (
  `person_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '人员编号',
  `person_code` VARCHAR(30) NULL DEFAULT NULL COMMENT '人员业务编号',
  `name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `gender` CHAR(1) NOT NULL COMMENT '性别',
  `phone` VARCHAR(20) NULL DEFAULT NULL COMMENT '联系电话',
  `department` VARCHAR(50) NULL DEFAULT NULL COMMENT '所属部门',
  `position` VARCHAR(50) NULL DEFAULT NULL COMMENT '岗位',
  `employment_type` VARCHAR(20) NULL DEFAULT NULL COMMENT '用工类型',
  `person_status` TINYINT NOT NULL DEFAULT 1 COMMENT '人员状态',
  `hire_date` DATE NULL DEFAULT NULL COMMENT '入职日期',
  `person_category` VARCHAR(20) NOT NULL COMMENT '人员类别',
  PRIMARY KEY (`person_id`),
  UNIQUE KEY `uk_person_code` (`person_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='人员 · 主要表';

-- ---------------------------------------------------------------
-- 02. 消耗品（lg_consumable）· 主要表 · 10 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_consumable` (
  `consumable_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '消耗品编号',
  `item_code` VARCHAR(32) NOT NULL COMMENT '物品编码',
  `item_name` VARCHAR(100) NOT NULL COMMENT '物品名称',
  `category` VARCHAR(30) NOT NULL COMMENT '物品分类',
  `spec` VARCHAR(100) NULL DEFAULT NULL COMMENT '规格型号',
  `unit` VARCHAR(10) NOT NULL COMMENT '计量单位',
  `stock_qty` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '当前库存',
  `safety_stock` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '安全库存',
  `storage_location` VARCHAR(100) NULL DEFAULT NULL COMMENT '存放位置',
  `is_active` TINYINT NOT NULL DEFAULT 1 COMMENT '上架状态',
  PRIMARY KEY (`consumable_id`),
  UNIQUE KEY `uk_consumable_code` (`item_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='消耗品 · 主要表';

-- ---------------------------------------------------------------
-- 03. 宿舍楼（lg_dorm_building）· 次要表 · 4 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_dorm_building` (
  `building_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '楼栋编号',
  `building_name` VARCHAR(50) NOT NULL COMMENT '楼栋名称',
  `address` VARCHAR(100) NOT NULL COMMENT '楼栋地址',
  `floor_count` SMALLINT NOT NULL COMMENT '楼层数',
  PRIMARY KEY (`building_id`),
  UNIQUE KEY `uk_building_name` (`building_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='宿舍楼 · 次要表';

-- ---------------------------------------------------------------
-- 04. 通勤线路（lg_commute_route）· 新增业务表 · 9 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_commute_route` (
  `route_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '线路编号',
  `route_code` VARCHAR(20) NOT NULL COMMENT '线路编码',
  `route_name` VARCHAR(50) NOT NULL COMMENT '线路名称',
  `start_point` VARCHAR(100) NOT NULL COMMENT '起点',
  `end_point` VARCHAR(100) NOT NULL COMMENT '终点',
  `mileage` DECIMAL(8,2) NULL DEFAULT NULL COMMENT '里程',
  `direction_desc` VARCHAR(200) NULL DEFAULT NULL COMMENT '方向说明',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`route_id`),
  UNIQUE KEY `uk_route_code` (`route_code`),
  KEY `idx_lg_commute_route_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='通勤线路 · 新增业务表';

-- ---------------------------------------------------------------
-- 05. 编码序列（lg_code_sequence）· 公共支撑表 · 5 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_code_sequence` (
  `seq_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '序列编号',
  `biz_type` VARCHAR(20) NOT NULL COMMENT '业务类型',
  `seq_date` DATE NOT NULL COMMENT '序列日期',
  `current_value` INT NOT NULL DEFAULT 0 COMMENT '当前值',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`seq_id`),
  UNIQUE KEY `uk_seq` (`biz_type`, `seq_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='编码序列 · 公共支撑表';

-- ---------------------------------------------------------------
-- 06. 字典项（lg_dict_item）· 公共支撑表 · 7 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_dict_item` (
  `dict_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '字典项编号',
  `dict_type` VARCHAR(30) NOT NULL COMMENT '字典类型',
  `dict_code` VARCHAR(30) NOT NULL COMMENT '字典编码',
  `dict_label` VARCHAR(50) NOT NULL COMMENT '字典标签',
  `sort_no` INT NOT NULL DEFAULT 1 COMMENT '显示顺序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`dict_id`),
  UNIQUE KEY `uk_dict_item` (`dict_type`, `dict_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='字典项 · 公共支撑表';

-- ---------------------------------------------------------------
-- 07. 排班（lg_schedule）· 主要表 · 10 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_schedule` (
  `schedule_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '排班编号',
  `person_id` BIGINT NOT NULL COMMENT '人员编号',
  `work_date` DATE NOT NULL COMMENT '排班日期',
  `shift_type` VARCHAR(20) NOT NULL COMMENT '班次',
  `start_time` TIME NOT NULL COMMENT '开始时间',
  `end_time` TIME NOT NULL COMMENT '结束时间',
  `work_area` VARCHAR(50) NOT NULL COMMENT '工作区域',
  `schedule_status` TINYINT NOT NULL DEFAULT 0 COMMENT '人员排班状态',
  `creator_id` BIGINT NOT NULL COMMENT '创建人编号',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`schedule_id`),
  UNIQUE KEY `uk_schedule_slot` (`person_id`, `work_date`, `shift_type`),
  KEY `idx_lg_schedule_creator_id` (`creator_id`),
  KEY `idx_lg_schedule_created_at` (`created_at`),
  CONSTRAINT `fk_lg_schedule_person_id` FOREIGN KEY (`person_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_schedule_creator_id` FOREIGN KEY (`creator_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='排班 · 主要表';

-- ---------------------------------------------------------------
-- 08. 收费单（lg_charge_bill）· 主要表 · 12 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_charge_bill` (
  `charge_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '收费单编号',
  `bill_no` VARCHAR(32) NOT NULL COMMENT '收费单号',
  `person_id` BIGINT NOT NULL COMMENT '人员编号',
  `charge_item` VARCHAR(50) NOT NULL COMMENT '收费项目',
  `amount` DECIMAL(12,2) NOT NULL COMMENT '应收金额',
  `fee_period` VARCHAR(30) NOT NULL COMMENT '费用周期',
  `due_date` DATE NOT NULL COMMENT '缴费期限',
  `charge_status` TINYINT NOT NULL DEFAULT 0 COMMENT '收费状态',
  `bill_date` DATE NOT NULL DEFAULT (CURRENT_DATE) COMMENT '开单日期',
  `source_type` VARCHAR(20) NULL DEFAULT NULL COMMENT '来源类型',
  `source_id` BIGINT NULL DEFAULT NULL COMMENT '来源单据编号',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`charge_id`),
  UNIQUE KEY `uk_charge_bill_no` (`bill_no`),
  UNIQUE KEY `uk_charge_source` (`source_type`, `source_id`),
  KEY `idx_lg_charge_bill_person_id` (`person_id`),
  CONSTRAINT `fk_lg_charge_bill_person_id` FOREIGN KEY (`person_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='收费单 · 主要表';

-- ---------------------------------------------------------------
-- 09. 报修工单（lg_repair_order）· 主要表 · 14 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_repair_order` (
  `repair_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '报修工单编号',
  `order_no` VARCHAR(32) NOT NULL COMMENT '报修单号',
  `reporter_id` BIGINT NOT NULL COMMENT '报修人编号',
  `location` VARCHAR(100) NOT NULL COMMENT '报修地点',
  `fault_type` VARCHAR(30) NOT NULL COMMENT '故障类型',
  `description` VARCHAR(500) NOT NULL COMMENT '故障描述',
  `urgency` TINYINT NOT NULL DEFAULT 1 COMMENT '紧急程度',
  `repair_status` TINYINT NOT NULL DEFAULT 0 COMMENT '报修状态',
  `handler_id` BIGINT NULL DEFAULT NULL COMMENT '处理人编号',
  `reported_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报修时间',
  `finished_at` DATETIME NULL DEFAULT NULL COMMENT '完成时间',
  `handle_result` VARCHAR(500) NULL DEFAULT NULL COMMENT '处理结果',
  `cancel_reason` VARCHAR(200) NULL DEFAULT NULL COMMENT '取消原因',
  `cancelled_at` DATETIME NULL DEFAULT NULL COMMENT '取消时间',
  PRIMARY KEY (`repair_id`),
  UNIQUE KEY `uk_repair_order_no` (`order_no`),
  KEY `idx_lg_repair_order_reporter_id` (`reporter_id`),
  KEY `idx_lg_repair_order_handler_id` (`handler_id`),
  KEY `idx_lg_repair_order_reported_at` (`reported_at`),
  CONSTRAINT `fk_lg_repair_order_reporter_id` FOREIGN KEY (`reporter_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_repair_order_handler_id` FOREIGN KEY (`handler_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='报修工单 · 主要表';

-- ---------------------------------------------------------------
-- 10. 宿舍（lg_dormitory）· 主要表 · 9 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_dormitory` (
  `dorm_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '宿舍编号',
  `dorm_no` VARCHAR(20) NOT NULL COMMENT '宿舍号',
  `building_id` BIGINT NOT NULL COMMENT '楼栋编号',
  `room_no` VARCHAR(10) NOT NULL COMMENT '房间号',
  `floor_no` SMALLINT NOT NULL COMMENT '楼层',
  `room_type` VARCHAR(20) NOT NULL COMMENT '房型',
  `bed_count` SMALLINT NOT NULL COMMENT '设计床位数',
  `dorm_status` TINYINT NOT NULL DEFAULT 0 COMMENT '宿舍维护状态',
  `manager_id` BIGINT NOT NULL COMMENT '管理员编号',
  PRIMARY KEY (`dorm_id`),
  UNIQUE KEY `uk_dorm_no` (`dorm_no`),
  UNIQUE KEY `uk_dorm_room` (`building_id`, `room_no`),
  KEY `idx_lg_dormitory_manager_id` (`manager_id`),
  CONSTRAINT `fk_lg_dormitory_building_id` FOREIGN KEY (`building_id`) REFERENCES `lg_dorm_building` (`building_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dormitory_manager_id` FOREIGN KEY (`manager_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='宿舍 · 主要表';

-- ---------------------------------------------------------------
-- 11. 申领（lg_requisition）· 主要表 · 16 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_requisition` (
  `requisition_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '申领单编号',
  `requisition_no` VARCHAR(32) NOT NULL COMMENT '申领单号',
  `applicant_id` BIGINT NOT NULL COMMENT '申领人编号',
  `department` VARCHAR(50) NOT NULL COMMENT '所属部门',
  `apply_date` DATE NOT NULL DEFAULT (CURRENT_DATE) COMMENT '申领日期',
  `purpose` VARCHAR(200) NOT NULL COMMENT '申领用途',
  `requisition_status` TINYINT NOT NULL DEFAULT 0 COMMENT '申领状态',
  `approver_id` BIGINT NULL DEFAULT NULL COMMENT '审批人编号',
  `approved_at` DATETIME NULL DEFAULT NULL COMMENT '审批时间',
  `plan_check_status` TINYINT NOT NULL DEFAULT 0 COMMENT '计划核对状态',
  `plan_check_by` BIGINT NULL DEFAULT NULL COMMENT '计划核对人',
  `plan_check_at` DATETIME NULL DEFAULT NULL COMMENT '计划核对时间',
  `budget_check_status` TINYINT NOT NULL DEFAULT 0 COMMENT '预算核对状态',
  `budget_check_by` BIGINT NULL DEFAULT NULL COMMENT '预算核对人',
  `budget_check_at` DATETIME NULL DEFAULT NULL COMMENT '预算核对时间',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`requisition_id`),
  UNIQUE KEY `uk_requisition_no` (`requisition_no`),
  KEY `idx_lg_requisition_applicant_id` (`applicant_id`),
  KEY `idx_lg_requisition_approver_id` (`approver_id`),
  KEY `idx_lg_requisition_plan_check_by` (`plan_check_by`),
  KEY `idx_lg_requisition_budget_check_by` (`budget_check_by`),
  CONSTRAINT `fk_lg_requisition_applicant_id` FOREIGN KEY (`applicant_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_requisition_approver_id` FOREIGN KEY (`approver_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_requisition_plan_check_by` FOREIGN KEY (`plan_check_by`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_requisition_budget_check_by` FOREIGN KEY (`budget_check_by`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='申领 · 主要表';

-- ---------------------------------------------------------------
-- 12. 餐卡（lg_meal_card）· 次要表 · 5 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_meal_card` (
  `card_no` VARCHAR(20) NOT NULL COMMENT '餐卡号',
  `person_id` BIGINT NOT NULL COMMENT '人员编号',
  `balance` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '卡内余额',
  `open_date` DATE NOT NULL DEFAULT (CURRENT_DATE) COMMENT '开卡日期',
  `card_status` TINYINT NOT NULL DEFAULT 0 COMMENT '卡状态',
  PRIMARY KEY (`card_no`),
  UNIQUE KEY `uk_meal_card_person` (`person_id`),
  CONSTRAINT `fk_lg_meal_card_person_id` FOREIGN KEY (`person_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='餐卡 · 次要表';

-- ---------------------------------------------------------------
-- 13. 食堂窗口（lg_canteen_window）· 次要表 · 5 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_canteen_window` (
  `window_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '窗口编号',
  `window_name` VARCHAR(50) NOT NULL COMMENT '窗口名称',
  `location` VARCHAR(50) NOT NULL COMMENT '所在位置',
  `manager_id` BIGINT NOT NULL COMMENT '负责人编号',
  `window_status` TINYINT NOT NULL DEFAULT 0 COMMENT '窗口状态',
  PRIMARY KEY (`window_id`),
  UNIQUE KEY `uk_window_name` (`window_name`),
  KEY `idx_lg_canteen_window_manager_id` (`manager_id`),
  CONSTRAINT `fk_lg_canteen_window_manager_id` FOREIGN KEY (`manager_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='食堂窗口 · 次要表';

-- ---------------------------------------------------------------
-- 14. 文件索引（lg_file_index）· 次要表 · 7 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_file_index` (
  `file_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '文件编号',
  `file_name` VARCHAR(255) NOT NULL COMMENT '文件名称',
  `file_path` VARCHAR(500) NOT NULL COMMENT '存储路径',
  `file_type` VARCHAR(20) NOT NULL COMMENT '文件类型',
  `file_size` BIGINT NOT NULL COMMENT '文件大小',
  `uploader_id` BIGINT NOT NULL COMMENT '上传人编号',
  `uploaded_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  PRIMARY KEY (`file_id`),
  UNIQUE KEY `uk_file_path` (`file_path`),
  KEY `idx_lg_file_index_uploader_id` (`uploader_id`),
  CONSTRAINT `fk_lg_file_index_uploader_id` FOREIGN KEY (`uploader_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='文件索引 · 次要表';

-- ---------------------------------------------------------------
-- 15. 车辆（lg_vehicle）· 主要表 · 10 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_vehicle` (
  `vehicle_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '车辆编号',
  `plate_no` VARCHAR(10) NOT NULL COMMENT '车牌号',
  `vehicle_type` VARCHAR(20) NOT NULL COMMENT '车辆类型',
  `seat_count` SMALLINT NOT NULL COMMENT '核载人数',
  `owner_dept` VARCHAR(50) NOT NULL DEFAULT '车辆管理中心' COMMENT '所属单位',
  `driver_id` BIGINT NULL DEFAULT NULL COMMENT '责任司机编号',
  `vehicle_status` TINYINT NOT NULL DEFAULT 1 COMMENT '车辆状态',
  `inspect_due_date` DATE NULL DEFAULT NULL COMMENT '检验有效期',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`vehicle_id`),
  UNIQUE KEY `uk_vehicle_plate` (`plate_no`),
  KEY `idx_lg_vehicle_driver_id` (`driver_id`),
  KEY `idx_lg_vehicle_created_at` (`created_at`),
  CONSTRAINT `fk_lg_vehicle_driver_id` FOREIGN KEY (`driver_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='车辆 · 主要表';

-- ---------------------------------------------------------------
-- 16. 查询主题（lg_query_theme）· 建议增补表 · 11 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_query_theme` (
  `theme_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主题编号',
  `theme_code` VARCHAR(30) NOT NULL COMMENT '主题编码',
  `theme_name` VARCHAR(50) NOT NULL COMMENT '主题名称',
  `source_table` VARCHAR(64) NOT NULL COMMENT '取数主表',
  `condition_fields` VARCHAR(255) NULL DEFAULT NULL COMMENT '允许条件',
  `order_clause` VARCHAR(100) NULL DEFAULT NULL COMMENT '默认排序',
  `theme_status` TINYINT NOT NULL DEFAULT 1 COMMENT '主题状态',
  `maintain_dept` VARCHAR(50) NOT NULL COMMENT '维护部门',
  `created_by` BIGINT NOT NULL COMMENT '创建人编号',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`theme_id`),
  UNIQUE KEY `uk_theme_code` (`theme_code`),
  KEY `idx_lg_query_theme_created_by` (`created_by`),
  KEY `idx_lg_query_theme_created_at` (`created_at`),
  CONSTRAINT `fk_lg_query_theme_created_by` FOREIGN KEY (`created_by`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='查询主题 · 建议增补表';

-- ---------------------------------------------------------------
-- 17. 通行与预约（lg_parking_permit）· 新增业务表 · 8 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_parking_permit` (
  `permit_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '通行/预约编号',
  `plate_no` VARCHAR(10) NOT NULL COMMENT '车牌号',
  `permit_type` TINYINT NOT NULL COMMENT '类型',
  `owner_person_id` BIGINT NULL DEFAULT NULL COMMENT '归属人编号',
  `valid_from` DATE NOT NULL COMMENT '生效日期',
  `valid_to` DATE NULL DEFAULT NULL COMMENT '失效日期',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`permit_id`),
  KEY `idx_lg_parking_permit_owner_person_id` (`owner_person_id`),
  KEY `idx_lg_parking_permit_created_at` (`created_at`),
  CONSTRAINT `fk_lg_parking_permit_owner_person_id` FOREIGN KEY (`owner_person_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='通行与预约 · 新增业务表';

-- ---------------------------------------------------------------
-- 18. 收费标准（lg_fee_standard）· 新增业务表 · 12 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_fee_standard` (
  `standard_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '标准编号',
  `charge_item` VARCHAR(50) NOT NULL COMMENT '收费项目',
  `vehicle_type` VARCHAR(20) NULL DEFAULT NULL COMMENT '车辆类别/房型',
  `billing_unit` VARCHAR(20) NOT NULL COMMENT '计费单位',
  `unit_price` DECIMAL(10,2) NOT NULL COMMENT '单价',
  `free_minutes` INT NOT NULL DEFAULT 0 COMMENT '免费时长（分钟）',
  `effective_from` DATE NOT NULL COMMENT '生效日期',
  `effective_to` DATE NULL DEFAULT NULL COMMENT '失效日期',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态',
  `created_by` BIGINT NOT NULL COMMENT '创建人编号',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`standard_id`),
  KEY `idx_lg_fee_standard_created_by` (`created_by`),
  KEY `idx_lg_fee_standard_created_at` (`created_at`),
  CONSTRAINT `fk_lg_fee_standard_created_by` FOREIGN KEY (`created_by`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='收费标准 · 新增业务表';

-- ---------------------------------------------------------------
-- 19. 审计日志（lg_audit_log）· 公共支撑表 · 8 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_audit_log` (
  `log_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志编号',
  `user_id` BIGINT NOT NULL COMMENT '操作人编号',
  `action` VARCHAR(50) NOT NULL COMMENT '动作',
  `business_type` VARCHAR(30) NULL DEFAULT NULL COMMENT '业务类型',
  `business_id` BIGINT NULL DEFAULT NULL COMMENT '业务编号',
  `detail` VARCHAR(500) NULL DEFAULT NULL COMMENT '详情',
  `client_ip` VARCHAR(45) NULL DEFAULT NULL COMMENT '客户端地址',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`log_id`),
  KEY `idx_lg_audit_log_user_id` (`user_id`),
  KEY `idx_lg_audit_log_created_at` (`created_at`),
  CONSTRAINT `fk_lg_audit_log_user_id` FOREIGN KEY (`user_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='审计日志 · 公共支撑表';

-- ---------------------------------------------------------------
-- 20. 缴费单（lg_payment_bill）· 主要表 · 10 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_payment_bill` (
  `payment_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '缴费单编号',
  `payment_no` VARCHAR(32) NOT NULL COMMENT '缴费单号',
  `charge_id` BIGINT NOT NULL COMMENT '收费单编号',
  `payer_id` BIGINT NOT NULL COMMENT '缴费人编号',
  `paid_amount` DECIMAL(12,2) NOT NULL COMMENT '缴费金额',
  `pay_method` TINYINT NOT NULL COMMENT '支付方式',
  `transaction_no` VARCHAR(64) NULL DEFAULT NULL COMMENT '支付流水号',
  `paid_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '缴费时间',
  `payment_status` TINYINT NOT NULL DEFAULT 0 COMMENT '缴费状态',
  `operator_id` BIGINT NOT NULL COMMENT '经办人编号',
  PRIMARY KEY (`payment_id`),
  UNIQUE KEY `uk_payment_no` (`payment_no`),
  UNIQUE KEY `uk_payment_txn` (`transaction_no`),
  KEY `idx_lg_payment_bill_charge_id` (`charge_id`),
  KEY `idx_lg_payment_bill_payer_id` (`payer_id`),
  KEY `idx_lg_payment_bill_operator_id` (`operator_id`),
  CONSTRAINT `fk_lg_payment_bill_charge_id` FOREIGN KEY (`charge_id`) REFERENCES `lg_charge_bill` (`charge_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_payment_bill_payer_id` FOREIGN KEY (`payer_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_payment_bill_operator_id` FOREIGN KEY (`operator_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='缴费单 · 主要表';

-- ---------------------------------------------------------------
-- 21. 投诉工单（lg_complaint_order）· 主要表 · 12 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_complaint_order` (
  `complaint_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '投诉工单编号',
  `complaint_no` VARCHAR(32) NOT NULL COMMENT '投诉单号',
  `complainant_id` BIGINT NOT NULL COMMENT '投诉人编号',
  `complaint_target` VARCHAR(100) NOT NULL COMMENT '投诉对象',
  `responsible_dept` VARCHAR(50) NULL DEFAULT NULL COMMENT '责任部门',
  `complaint_type` VARCHAR(30) NOT NULL COMMENT '投诉类型',
  `content_file_id` BIGINT NOT NULL COMMENT '正文文件编号',
  `complained_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '投诉时间',
  `complaint_status` TINYINT NOT NULL DEFAULT 0 COMMENT '投诉状态',
  `handler_id` BIGINT NULL DEFAULT NULL COMMENT '处理人编号',
  `result` VARCHAR(500) NULL DEFAULT NULL COMMENT '处理结果',
  `closed_at` DATETIME NULL DEFAULT NULL COMMENT '办结时间',
  PRIMARY KEY (`complaint_id`),
  UNIQUE KEY `uk_complaint_no` (`complaint_no`),
  KEY `idx_lg_complaint_order_complainant_id` (`complainant_id`),
  KEY `idx_lg_complaint_order_content_file_id` (`content_file_id`),
  KEY `idx_lg_complaint_order_handler_id` (`handler_id`),
  KEY `idx_lg_complaint_order_complained_at` (`complained_at`),
  CONSTRAINT `fk_lg_complaint_order_complainant_id` FOREIGN KEY (`complainant_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_complaint_order_content_file_id` FOREIGN KEY (`content_file_id`) REFERENCES `lg_file_index` (`file_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_complaint_order_handler_id` FOREIGN KEY (`handler_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='投诉工单 · 主要表';

-- ---------------------------------------------------------------
-- 22. 床位（lg_bed）· 次要表 · 4 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_bed` (
  `bed_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '床位编号',
  `dorm_id` BIGINT NOT NULL COMMENT '宿舍编号',
  `bed_no` VARCHAR(10) NOT NULL COMMENT '床位号',
  `bed_status` TINYINT NOT NULL DEFAULT 0 COMMENT '床位维护状态',
  PRIMARY KEY (`bed_id`),
  UNIQUE KEY `uk_bed_no` (`dorm_id`, `bed_no`),
  CONSTRAINT `fk_lg_bed_dorm_id` FOREIGN KEY (`dorm_id`) REFERENCES `lg_dormitory` (`dorm_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='床位 · 次要表';

-- ---------------------------------------------------------------
-- 23. 公告（lg_notice）· 次要表 · 10 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_notice` (
  `notice_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '公告编号',
  `title` VARCHAR(100) NOT NULL COMMENT '公告标题',
  `notice_type` VARCHAR(20) NOT NULL COMMENT '公告类型',
  `content_file_id` BIGINT NULL DEFAULT NULL COMMENT '正文文件编号',
  `publisher_id` BIGINT NOT NULL COMMENT '发布人编号',
  `published_at` DATETIME NULL DEFAULT NULL COMMENT '发布时间',
  `reviewer_id` BIGINT NULL DEFAULT NULL COMMENT '审核人编号',
  `reviewed_at` DATETIME NULL DEFAULT NULL COMMENT '审核时间',
  `review_opinion` VARCHAR(200) NULL DEFAULT NULL COMMENT '审核意见',
  `notice_status` TINYINT NOT NULL DEFAULT 0 COMMENT '公告状态',
  PRIMARY KEY (`notice_id`),
  KEY `idx_lg_notice_content_file_id` (`content_file_id`),
  KEY `idx_lg_notice_publisher_id` (`publisher_id`),
  KEY `idx_lg_notice_reviewer_id` (`reviewer_id`),
  CONSTRAINT `fk_lg_notice_content_file_id` FOREIGN KEY (`content_file_id`) REFERENCES `lg_file_index` (`file_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_notice_publisher_id` FOREIGN KEY (`publisher_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_notice_reviewer_id` FOREIGN KEY (`reviewer_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='公告 · 次要表';

-- ---------------------------------------------------------------
-- 24. 申领明细（lg_requisition_detail）· 次要表 · 4 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_requisition_detail` (
  `requisition_id` BIGINT NOT NULL COMMENT '申领单编号',
  `item_type` TINYINT NOT NULL COMMENT '物品类型',
  `item_id` BIGINT NOT NULL COMMENT '物品编号',
  `quantity` DECIMAL(10,2) NOT NULL COMMENT '申领数量',
  PRIMARY KEY (`requisition_id`, `item_type`, `item_id`),
  CONSTRAINT `fk_lg_requisition_detail_requisition_id` FOREIGN KEY (`requisition_id`) REFERENCES `lg_requisition` (`requisition_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='申领明细 · 次要表';

-- ---------------------------------------------------------------
-- 25. 车辆通勤排班（lg_vehicle_schedule）· 主要表 · 13 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_vehicle_schedule` (
  `vschedule_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '排班编号',
  `work_date` DATE NOT NULL COMMENT '排班日期',
  `route_id` BIGINT NOT NULL COMMENT '线路编号',
  `vehicle_id` BIGINT NOT NULL COMMENT '车辆编号',
  `driver_id` BIGINT NOT NULL COMMENT '司机编号',
  `trip_direction` VARCHAR(10) NOT NULL DEFAULT '去程' COMMENT '行驶方向',
  `departure_time` TIME NOT NULL COMMENT '发车时间',
  `arrive_time` TIME NOT NULL COMMENT '到达时间',
  `schedule_status` TINYINT NOT NULL DEFAULT 0 COMMENT '通勤排班状态',
  `approver_id` BIGINT NULL DEFAULT NULL COMMENT '审批人编号',
  `approve_time` DATETIME NULL DEFAULT NULL COMMENT '审批时间',
  `reject_reason` VARCHAR(200) NULL DEFAULT NULL COMMENT '驳回原因',
  `creator_id` BIGINT NOT NULL COMMENT '创建人编号',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`vschedule_id`),
  UNIQUE KEY `uk_vs_vehicle` (`vehicle_id`, `work_date`, `departure_time`),
  UNIQUE KEY `uk_vs_driver` (`driver_id`, `work_date`, `departure_time`),
  KEY `idx_lg_vehicle_schedule_route_id` (`route_id`),
  KEY `idx_lg_vehicle_schedule_approver_id` (`approver_id`),
  KEY `idx_lg_vehicle_schedule_creator_id` (`creator_id`),
  KEY `idx_lg_vehicle_schedule_created_at` (`created_at`),
  CONSTRAINT `fk_lg_vehicle_schedule_route_id` FOREIGN KEY (`route_id`) REFERENCES `lg_commute_route` (`route_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_vehicle_schedule_vehicle_id` FOREIGN KEY (`vehicle_id`) REFERENCES `lg_vehicle` (`vehicle_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_vehicle_schedule_driver_id` FOREIGN KEY (`driver_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_vehicle_schedule_approver_id` FOREIGN KEY (`approver_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_vehicle_schedule_creator_id` FOREIGN KEY (`creator_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='车辆通勤排班 · 主要表';

-- ---------------------------------------------------------------
-- 26. 查询授权（lg_query_auth）· 建议增补表 · 9 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_query_auth` (
  `auth_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '授权编号',
  `theme_id` BIGINT NOT NULL COMMENT '主题编号',
  `role_code` VARCHAR(30) NOT NULL COMMENT '角色编码',
  `dept_code` VARCHAR(50) NULL DEFAULT NULL COMMENT '部门范围',
  `data_scope` TINYINT NOT NULL DEFAULT 1 COMMENT '数据范围',
  `auth_status` TINYINT NOT NULL DEFAULT 1 COMMENT '授权状态',
  `created_by` BIGINT NOT NULL COMMENT '创建人编号',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`auth_id`),
  UNIQUE KEY `uk_auth_scope` (`theme_id`, `role_code`, `dept_code`),
  KEY `idx_lg_query_auth_created_by` (`created_by`),
  KEY `idx_lg_query_auth_created_at` (`created_at`),
  CONSTRAINT `fk_lg_query_auth_theme_id` FOREIGN KEY (`theme_id`) REFERENCES `lg_query_theme` (`theme_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_query_auth_created_by` FOREIGN KEY (`created_by`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='查询授权 · 建议增补表';

-- ---------------------------------------------------------------
-- 27. 查询日志（lg_query_log）· 建议增补表 · 9 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_query_log` (
  `log_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志编号',
  `user_id` BIGINT NOT NULL COMMENT '查询人编号',
  `theme_id` BIGINT NULL DEFAULT NULL COMMENT '主题编号',
  `condition_digest` VARCHAR(500) NULL DEFAULT NULL COMMENT '条件摘要',
  `result_count` INT NULL DEFAULT NULL COMMENT '返回条数',
  `result_code` TINYINT NOT NULL DEFAULT 0 COMMENT '结果代码',
  `client_ip` VARCHAR(45) NULL DEFAULT NULL COMMENT '客户端地址',
  `query_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '查询时间',
  `retention_until` DATE NULL DEFAULT NULL COMMENT '保留期限',
  PRIMARY KEY (`log_id`),
  KEY `idx_lg_query_log_user_id` (`user_id`),
  KEY `idx_lg_query_log_theme_id` (`theme_id`),
  KEY `idx_lg_query_log_query_at` (`query_at`),
  CONSTRAINT `fk_lg_query_log_user_id` FOREIGN KEY (`user_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_query_log_theme_id` FOREIGN KEY (`theme_id`) REFERENCES `lg_query_theme` (`theme_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='查询日志 · 建议增补表';

-- ---------------------------------------------------------------
-- 28. 停车记录（lg_parking_record）· 新增业务表 · 9 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_parking_record` (
  `parking_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '停车记录编号',
  `plate_no` VARCHAR(10) NOT NULL COMMENT '车牌号',
  `vehicle_type` VARCHAR(20) NOT NULL COMMENT '车辆类别',
  `permit_id` BIGINT NULL DEFAULT NULL COMMENT '通行/预约编号',
  `entry_time` DATETIME NOT NULL COMMENT '进场时间',
  `exit_time` DATETIME NULL DEFAULT NULL COMMENT '离场时间',
  `gate_released` TINYINT NOT NULL DEFAULT 0 COMMENT '闸机放行',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`parking_id`),
  UNIQUE KEY `uk_parking_permit` (`permit_id`, `entry_time`),
  KEY `idx_lg_parking_record_created_at` (`created_at`),
  CONSTRAINT `fk_lg_parking_record_permit_id` FOREIGN KEY (`permit_id`) REFERENCES `lg_parking_permit` (`permit_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='停车记录 · 新增业务表';

-- ---------------------------------------------------------------
-- 29. 抄表记录（lg_meter_reading）· 新增业务表 · 10 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_meter_reading` (
  `reading_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '抄表记录编号',
  `meter_no` VARCHAR(30) NOT NULL COMMENT '表计编号',
  `dorm_id` BIGINT NULL DEFAULT NULL COMMENT '宿舍/房间编号',
  `period` VARCHAR(20) NOT NULL COMMENT '抄表期',
  `prev_reading` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '上期读数',
  `curr_reading` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '本期读数',
  `unit_price` DECIMAL(10,2) NOT NULL COMMENT '单价',
  `reader_id` BIGINT NOT NULL COMMENT '抄表人编号',
  `read_at` DATETIME NOT NULL COMMENT '抄表时间',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`reading_id`),
  UNIQUE KEY `uk_meter_period` (`meter_no`, `period`),
  KEY `idx_lg_meter_reading_dorm_id` (`dorm_id`),
  KEY `idx_lg_meter_reading_reader_id` (`reader_id`),
  CONSTRAINT `fk_lg_meter_reading_dorm_id` FOREIGN KEY (`dorm_id`) REFERENCES `lg_dormitory` (`dorm_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_meter_reading_reader_id` FOREIGN KEY (`reader_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='抄表记录 · 新增业务表';

-- ---------------------------------------------------------------
-- 30. 查询字段映射（lg_query_field_map）· 新增业务表 · 8 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_query_field_map` (
  `map_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '映射编号',
  `theme_id` BIGINT NOT NULL COMMENT '主题编号',
  `role_code` VARCHAR(30) NOT NULL COMMENT '角色编码',
  `field_code` VARCHAR(50) NOT NULL COMMENT '字段编码',
  `visible_type` TINYINT NOT NULL DEFAULT 1 COMMENT '可见方式',
  `mask_rule` VARCHAR(30) NULL DEFAULT NULL COMMENT '脱敏规则',
  `sort_no` INT NOT NULL DEFAULT 1 COMMENT '显示顺序',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`map_id`),
  UNIQUE KEY `uk_field_map` (`theme_id`, `role_code`, `field_code`),
  CONSTRAINT `fk_lg_query_field_map_theme_id` FOREIGN KEY (`theme_id`) REFERENCES `lg_query_theme` (`theme_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='查询字段映射 · 新增业务表';

-- ---------------------------------------------------------------
-- 31. 住宿/退宿申请（lg_dorm_apply）· 新增业务表 · 16 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_dorm_apply` (
  `apply_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '申请编号',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `apply_type` TINYINT NOT NULL COMMENT '申请类型',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人编号',
  `department` VARCHAR(50) NOT NULL COMMENT '所属学院/部门',
  `semester` VARCHAR(20) NOT NULL COMMENT '申请学期',
  `room_type` VARCHAR(20) NULL DEFAULT NULL COMMENT '房型需求',
  `expect_checkin_date` DATE NULL DEFAULT NULL COMMENT '期望入住日期',
  `expect_checkout_date` DATE NULL DEFAULT NULL COMMENT '期望退宿日期',
  `bed_id` BIGINT NULL DEFAULT NULL COMMENT '床位编号',
  `apply_reason` VARCHAR(200) NOT NULL COMMENT '申请原因',
  `approve_status` TINYINT NOT NULL DEFAULT 0 COMMENT '审批状态',
  `approver_id` BIGINT NULL DEFAULT NULL COMMENT '审批人编号',
  `approved_at` DATETIME NULL DEFAULT NULL COMMENT '审批时间',
  `approve_opinion` VARCHAR(200) NULL DEFAULT NULL COMMENT '审批意见',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`apply_id`),
  UNIQUE KEY `uk_dorm_apply_no` (`apply_no`),
  KEY `idx_lg_dorm_apply_applicant_id` (`applicant_id`),
  KEY `idx_lg_dorm_apply_bed_id` (`bed_id`),
  KEY `idx_lg_dorm_apply_approver_id` (`approver_id`),
  KEY `idx_lg_dorm_apply_created_at` (`created_at`),
  CONSTRAINT `fk_lg_dorm_apply_applicant_id` FOREIGN KEY (`applicant_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_apply_bed_id` FOREIGN KEY (`bed_id`) REFERENCES `lg_bed` (`bed_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_apply_approver_id` FOREIGN KEY (`approver_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='住宿/退宿申请 · 新增业务表';

-- ---------------------------------------------------------------
-- 32. 调换记录（lg_dorm_change）· 新增业务表 · 11 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_dorm_change` (
  `change_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '调换记录编号',
  `person_id` BIGINT NOT NULL COMMENT '人员编号',
  `old_bed_id` BIGINT NOT NULL COMMENT '原床位编号',
  `new_bed_id` BIGINT NOT NULL COMMENT '新床位编号',
  `apply_reason` VARCHAR(200) NOT NULL COMMENT '申请原因',
  `apply_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `approve_status` TINYINT NOT NULL DEFAULT 0 COMMENT '审批状态',
  `approver_id` BIGINT NULL DEFAULT NULL COMMENT '审批人编号',
  `approved_at` DATETIME NULL DEFAULT NULL COMMENT '审批时间',
  `change_date` DATE NULL DEFAULT NULL COMMENT '调换日期',
  `status` TINYINT NOT NULL DEFAULT 0 COMMENT '状态',
  PRIMARY KEY (`change_id`),
  KEY `idx_lg_dorm_change_person_id` (`person_id`),
  KEY `idx_lg_dorm_change_old_bed_id` (`old_bed_id`),
  KEY `idx_lg_dorm_change_new_bed_id` (`new_bed_id`),
  KEY `idx_lg_dorm_change_approver_id` (`approver_id`),
  CONSTRAINT `fk_lg_dorm_change_person_id` FOREIGN KEY (`person_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_change_old_bed_id` FOREIGN KEY (`old_bed_id`) REFERENCES `lg_bed` (`bed_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_change_new_bed_id` FOREIGN KEY (`new_bed_id`) REFERENCES `lg_bed` (`bed_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_change_approver_id` FOREIGN KEY (`approver_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='调换记录 · 新增业务表';

-- ---------------------------------------------------------------
-- 33. 投诉流转（lg_complaint_trace）· 新增业务表 · 8 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_complaint_trace` (
  `trace_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '流转编号',
  `complaint_id` BIGINT NOT NULL COMMENT '投诉工单编号',
  `action` VARCHAR(20) NOT NULL COMMENT '动作',
  `from_status` TINYINT NULL DEFAULT NULL COMMENT '原状态',
  `to_status` TINYINT NOT NULL COMMENT '新状态',
  `operator_id` BIGINT NOT NULL COMMENT '操作人编号',
  `opinion` VARCHAR(200) NULL DEFAULT NULL COMMENT '处理意见',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`trace_id`),
  KEY `idx_lg_complaint_trace_complaint_id` (`complaint_id`),
  KEY `idx_lg_complaint_trace_operator_id` (`operator_id`),
  KEY `idx_lg_complaint_trace_created_at` (`created_at`),
  CONSTRAINT `fk_lg_complaint_trace_complaint_id` FOREIGN KEY (`complaint_id`) REFERENCES `lg_complaint_order` (`complaint_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_complaint_trace_operator_id` FOREIGN KEY (`operator_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='投诉流转 · 新增业务表';

-- ---------------------------------------------------------------
-- 34. 入住记录（lg_dorm_checkin）· 新增业务表 · 9 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_dorm_checkin` (
  `checkin_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '入住记录编号',
  `apply_id` BIGINT NOT NULL COMMENT '申请编号',
  `person_id` BIGINT NOT NULL COMMENT '人员编号',
  `bed_id` BIGINT NOT NULL COMMENT '床位编号',
  `checkin_date` DATE NOT NULL COMMENT '入住日期',
  `operator_id` BIGINT NOT NULL COMMENT '办理人编号',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`checkin_id`),
  KEY `idx_lg_dorm_checkin_apply_id` (`apply_id`),
  KEY `idx_lg_dorm_checkin_person_id` (`person_id`),
  KEY `idx_lg_dorm_checkin_bed_id` (`bed_id`),
  KEY `idx_lg_dorm_checkin_operator_id` (`operator_id`),
  KEY `idx_lg_dorm_checkin_created_at` (`created_at`),
  CONSTRAINT `fk_lg_dorm_checkin_apply_id` FOREIGN KEY (`apply_id`) REFERENCES `lg_dorm_apply` (`apply_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_checkin_person_id` FOREIGN KEY (`person_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_checkin_bed_id` FOREIGN KEY (`bed_id`) REFERENCES `lg_bed` (`bed_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_checkin_operator_id` FOREIGN KEY (`operator_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='入住记录 · 新增业务表';

-- ---------------------------------------------------------------
-- 35. 退宿记录（lg_dorm_checkout）· 新增业务表 · 11 个字段
-- ---------------------------------------------------------------
CREATE TABLE `lg_dorm_checkout` (
  `checkout_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '退宿记录编号',
  `person_id` BIGINT NOT NULL COMMENT '人员编号',
  `bed_id` BIGINT NOT NULL COMMENT '床位编号',
  `apply_id` BIGINT NOT NULL COMMENT '申请编号',
  `item_check_result` TINYINT NOT NULL DEFAULT 0 COMMENT '物品交还核验',
  `settlement_amount` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT '结算金额',
  `checkout_date` DATE NULL DEFAULT NULL COMMENT '退宿日期',
  `operator_id` BIGINT NOT NULL COMMENT '办理人编号',
  `status` TINYINT NOT NULL DEFAULT 0 COMMENT '状态',
  `remark` VARCHAR(200) NULL DEFAULT NULL COMMENT '备注',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`checkout_id`),
  KEY `idx_lg_dorm_checkout_person_id` (`person_id`),
  KEY `idx_lg_dorm_checkout_bed_id` (`bed_id`),
  KEY `idx_lg_dorm_checkout_apply_id` (`apply_id`),
  KEY `idx_lg_dorm_checkout_operator_id` (`operator_id`),
  KEY `idx_lg_dorm_checkout_created_at` (`created_at`),
  CONSTRAINT `fk_lg_dorm_checkout_person_id` FOREIGN KEY (`person_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_checkout_bed_id` FOREIGN KEY (`bed_id`) REFERENCES `lg_bed` (`bed_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_checkout_apply_id` FOREIGN KEY (`apply_id`) REFERENCES `lg_dorm_apply` (`apply_id`) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT `fk_lg_dorm_checkout_operator_id` FOREIGN KEY (`operator_id`) REFERENCES `lg_person` (`person_id`) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='退宿记录 · 新增业务表';

SET FOREIGN_KEY_CHECKS = 1;

-- 校验：应返回 35 行
-- SELECT COUNT(*) FROM information_schema.TABLES
--  WHERE TABLE_SCHEMA = 'logistics_mgmt';
