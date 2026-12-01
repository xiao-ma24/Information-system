-- 对外交流管理子系统 建表脚本
-- 数据库：external_exchange_mgmt
-- 依据：系统数据字典统一版 v1.3(1) G15_对外交流管理_数据库字典
-- 说明：仅创建「业务表（本组创建）」与「公共主数据表」；外部引用契约表不建


-- ============ 国内交流生录取名单表 ============
CREATE TABLE IF NOT EXISTS `exg_admission` (
  `admission_id` CHAR(40) COMMENT '录取编号',
  `admission_status` CHAR(2) NOT NULL COMMENT '录取状态',
  `admission_time` DATE NOT NULL COMMENT '录取时间',
  `apply_id` VARCHAR(40) NOT NULL COMMENT '关联申请编号',
  UNIQUE KEY `uq_apply_id` (`apply_id`),
  `approver_name` VARCHAR(50) NOT NULL COMMENT '审批人',
  `college_name` VARCHAR(100) NOT NULL COMMENT '录取学院',
  `interview_score` DECIMAL(5,2) NOT NULL COMMENT '面试成绩',
  `major_name` VARCHAR(100) NOT NULL COMMENT '录取专业',
  `person_id` CHAR(20) NOT NULL COMMENT '关联ID（新增）',
  `student_name` VARCHAR(50) NOT NULL COMMENT '学生姓名',
  `term` CHAR(11) NOT NULL COMMENT '交流学期',
  PRIMARY KEY (`admission_id`),
  KEY `idx_person_id` (`person_id`),
  KEY `idx_term` (`term`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国内交流生录取名单表';

-- ============ 国内交流生申请表（外校生填写） ============
CREATE TABLE IF NOT EXISTS `exg_application` (
  `apply_college_name` VARCHAR(100) NOT NULL COMMENT '申请学院',
  `apply_id` VARCHAR(40) COMMENT '申请编号',
  `apply_major_name` VARCHAR(100) NOT NULL COMMENT '申请专业',
  `apply_status` CHAR(2) NOT NULL COMMENT '申请状态',
  `apply_term` VARCHAR(20) NOT NULL COMMENT '申请学期',
  `contact_email` VARCHAR(100) COMMENT '联系邮箱',
  `home_school` VARCHAR(100) NOT NULL COMMENT '派出学校',
  `home_student_no` VARCHAR(20) NOT NULL COMMENT '派出校学号',
  UNIQUE KEY `uq_home_student_no` (`home_student_no`),
  `id_card_no` CHAR(18) NOT NULL COMMENT '身份证号',
  UNIQUE KEY `uq_id_card_no` (`id_card_no`),
  `person_id` CHAR(20) NOT NULL COMMENT '关联ID（新增）',
  `student_name` VARCHAR(50) NOT NULL COMMENT '学生姓名',
  `submitted_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后修改时间',
  PRIMARY KEY (`apply_id`),
  KEY `idx_person_id` (`person_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国内交流生申请表（外校生填写）';

-- ============ 国内交流生归档信息表 ============
CREATE TABLE IF NOT EXISTS `exg_archive` (
  `archive_id` CHAR(40) COMMENT '归档编号',
  `archive_status` CHAR(2) NOT NULL COMMENT '档案状态',
  `archive_time` DATE NOT NULL COMMENT '归档时间',
  `archivist_name` VARCHAR(50) NOT NULL COMMENT '归档人',
  `material_list` TEXT NOT NULL COMMENT '归档材料清单',
  `remark` VARCHAR(500) COMMENT '备注',
  `storage_path` VARCHAR(255) COMMENT '档案存储位置',
  `temp_student_id` CHAR(20) NOT NULL COMMENT '关联临时学号',
  PRIMARY KEY (`archive_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国内交流生归档信息表';

-- ============ 国内访学归档台账 ============
CREATE TABLE IF NOT EXISTS `exg_dv_archive` (
  `archive_date` DATE NOT NULL COMMENT '归档日期',
  `archive_dept` VARCHAR(100) NOT NULL COMMENT '归档部门',
  `archive_id` CHAR(40) COMMENT '归档编号',
  `filing_id` CHAR(40) NOT NULL COMMENT '访学备案编号',
  `material_list` TEXT NOT NULL COMMENT '归档材料清单',
  `retention_period` VARCHAR(20) NOT NULL COMMENT '保管期限',
  `storage_location` VARCHAR(100) COMMENT '存放位置',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`archive_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国内访学归档台账';

-- ============ 学生国内外出访学登记备案 ============
CREATE TABLE IF NOT EXISTS `exg_dv_filing` (
  `filing_date` DATE NOT NULL COMMENT '备案日期',
  `filing_id` CHAR(40) COMMENT '访学备案编号',
  `filing_status` CHAR(2) NOT NULL COMMENT '备案状态',
  `host_school` VARCHAR(200) NOT NULL COMMENT '访学院校',
  `planned_return_date` DATE NOT NULL COMMENT '计划返校日期',
  `start_date` DATE NOT NULL COMMENT '访学开始日期',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  `visit_location` VARCHAR(100) NOT NULL COMMENT '访学地点',
  `visit_reason` VARCHAR(500) COMMENT '访学事由',
  PRIMARY KEY (`filing_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生国内外出访学登记备案';

-- ============ 国内访学未按时返校预警台账 ============
CREATE TABLE IF NOT EXISTS `exg_dv_overdue` (
  `filing_id` CHAR(40) NOT NULL COMMENT '访学备案编号',
  `handle_note` VARCHAR(500) COMMENT '处理说明',
  `overdue_days` INT NOT NULL COMMENT '逾期天数',
  `planned_return_date` DATE NOT NULL COMMENT '计划返校日期',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  `warning_date` DATE NOT NULL COMMENT '预警日期',
  `warning_id` CHAR(40) COMMENT '预警编号',
  `warning_status` CHAR(2) NOT NULL COMMENT '预警状态',
  PRIMARY KEY (`warning_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国内访学未按时返校预警台账';

-- ============ 确认返校（国内）学生学籍信息 ============
CREATE TABLE IF NOT EXISTS `exg_dv_return_confirm` (
  `confirm_date` DATE NOT NULL COMMENT '返校确认日期',
  `confirm_dept` VARCHAR(50) NOT NULL COMMENT '确认部门',
  `confirmer` VARCHAR(50) NOT NULL COMMENT '确认人',
  `student_id` CHAR(20) COMMENT '学号',
  `student_name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `student_status` CHAR(2) NOT NULL COMMENT '学籍状态',
  PRIMARY KEY (`student_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='确认返校（国内）学生学籍信息';

-- ============ 国内访学学生返校登记备案 ============
CREATE TABLE IF NOT EXISTS `exg_dv_return_filing` (
  `actual_return_date` DATE NOT NULL COMMENT '实际返校日期',
  `filer` VARCHAR(50) NOT NULL COMMENT '备案人',
  `filing_date` DATE NOT NULL COMMENT '备案日期',
  `filing_status` CHAR(2) NOT NULL COMMENT '备案状态',
  `report_id` VARCHAR(50) NOT NULL COMMENT '报到编号',
  `return_filing_id` CHAR(20) COMMENT '返校备案编号',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`return_filing_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国内访学学生返校登记备案';

-- ============ 国内访学学生返校报到信息 ============
CREATE TABLE IF NOT EXISTS `exg_dv_return_report` (
  `actual_return_date` DATE NOT NULL COMMENT '实际返校日期',
  `filing_id` CHAR(40) NOT NULL COMMENT '访学备案编号',
  `report_date` DATE NOT NULL COMMENT '报到日期',
  `report_id` VARCHAR(50) COMMENT '报到编号',
  `report_note` VARCHAR(500) COMMENT '报到说明',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`report_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国内访学学生返校报到信息';

-- ============ 国内交流学生临时学籍信息 ============
CREATE TABLE IF NOT EXISTS `exg_dv_student` (
  `class_name` VARCHAR(50) NOT NULL COMMENT '班级',
  `college_name` VARCHAR(100) NOT NULL COMMENT '学院',
  `end_date` DATE NOT NULL COMMENT '失效日期',
  `major_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `major_name` VARCHAR(100) NOT NULL COMMENT '专业',
  `org_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `start_date` DATE NOT NULL COMMENT '生效日期',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  UNIQUE KEY `uq_student_id` (`student_id`),
  `student_name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `temp_status` CHAR(2) NOT NULL COMMENT '临时学籍状态',
  `temp_student_id` CHAR(20) COMMENT '临时学籍编号',
  PRIMARY KEY (`temp_student_id`),
  KEY `idx_major_id` (`major_id`),
  KEY `idx_org_id` (`org_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国内交流学生临时学籍信息';

-- ============ 外教归档台账 ============
CREATE TABLE IF NOT EXISTS `exg_ft_archive` (
  `archive_date` DATE NOT NULL COMMENT '归档日期',
  `archive_dept` VARCHAR(100) NOT NULL COMMENT '归档部门',
  `archive_id` CHAR(40) COMMENT '归档编号',
  `emp_id` CHAR(10) NOT NULL COMMENT '工号',
  `filing_id` CHAR(40) NOT NULL COMMENT '备案编号',
  `material_list` TEXT NOT NULL COMMENT '归档材料清单',
  `retention_period` VARCHAR(20) NOT NULL COMMENT '保管期限',
  `storage_location` VARCHAR(100) COMMENT '存放位置',
  PRIMARY KEY (`archive_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='外教归档台账';

-- ============ 外教登记备案材料 ============
CREATE TABLE IF NOT EXISTS `exg_ft_filing_material` (
  `criminal_record_file` VARCHAR(255) NOT NULL COMMENT '无犯罪记录证明',
  `degree_file` VARCHAR(255) NOT NULL COMMENT '学历证明',
  `emp_id` CHAR(10) NOT NULL COMMENT '工号',
  `filing_id` CHAR(40) COMMENT '备案编号',
  `health_file` VARCHAR(255) NOT NULL COMMENT '健康证明',
  `material_status` CHAR(2) NOT NULL COMMENT '材料完整性状态',
  `passport_file` VARCHAR(255) NOT NULL COMMENT '护照扫描件',
  `recommendation_file` VARCHAR(255) COMMENT '推荐信',
  `resume_file` VARCHAR(255) COMMENT '简历',
  `submit_date` DATE NOT NULL COMMENT '提交日期',
  PRIMARY KEY (`filing_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='外教登记备案材料';

-- ============ 外教工号信息 ============
CREATE TABLE IF NOT EXISTS `exg_ft_teacher` (
  `emp_id` CHAR(10) COMMENT '工号',
  `emp_name` VARCHAR(50) NOT NULL COMMENT '外教姓名',
  `employ_status` CHAR(2) NOT NULL COMMENT '聘用状态',
  `org_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `org_name` VARCHAR(100) NOT NULL COMMENT '所属部门',
  PRIMARY KEY (`emp_id`),
  KEY `idx_emp_id` (`emp_id`),
  KEY `idx_org_id` (`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='外教工号信息';

-- ============ 录取通知书及来华留学签证申请表 ============
CREATE TABLE IF NOT EXISTS `exg_is_admission` (
  `admission_date` DATE NOT NULL COMMENT '录取日期',
  `admission_id` CHAR(40) COMMENT '录取编号',
  `admitted_college_major` VARCHAR(200) NOT NULL COMMENT '录取学院及专业',
  `apply_id` VARCHAR(40) NOT NULL COMMENT '申请编号',
  UNIQUE KEY `uq_apply_id` (`apply_id`),
  `degree_level` VARCHAR(20) NOT NULL COMMENT '培养层次',
  `jw_no` CHAR(20) COMMENT 'JW表编号',
  UNIQUE KEY `uq_jw_no` (`jw_no`),
  `jw_type` VARCHAR(20) NOT NULL COMMENT 'JW表类型',
  `notice_no` CHAR(24) NOT NULL COMMENT '录取通知书编号',
  UNIQUE KEY `uq_notice_no` (`notice_no`),
  `passport_no` VARCHAR(40) NOT NULL COMMENT '护照号',
  `register_deadline` DATE NOT NULL COMMENT '报到期限',
  `scholarship_program` VARCHAR(50) NOT NULL COMMENT '奖学金项目',
  `study_period` VARCHAR(30) NOT NULL COMMENT '学习期限',
  PRIMARY KEY (`admission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='录取通知书及来华留学签证申请表';

-- ============ 年度评审 ============
CREATE TABLE IF NOT EXISTS `exg_is_annual_review` (
  `academic_year` CHAR(9) NOT NULL COMMENT '学年',
  `follow_up_result` VARCHAR(200) COMMENT '后续处理结果',
  `review_conclusion` VARCHAR(20) NOT NULL COMMENT '年审结论',
  `review_date` DATE NOT NULL COMMENT '年审日期',
  `review_id` VARCHAR(50) COMMENT '年审编号',
  `review_materials` VARCHAR(500) NOT NULL COMMENT '评审材料清单',
  `reviewer` VARCHAR(50) NOT NULL COMMENT '评审人',
  `scholarship_program` VARCHAR(50) NOT NULL COMMENT '奖学金项目',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`review_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='年度评审';

-- ============ 申请信息 ============
CREATE TABLE IF NOT EXISTS `exg_is_application` (
  `apply_college_major` VARCHAR(200) NOT NULL COMMENT '申请学院及专业',
  `apply_date` DATE NOT NULL COMMENT '申请日期',
  `apply_id` VARCHAR(40) COMMENT '申请编号',
  `apply_status` CHAR(2) NOT NULL COMMENT '申请状态',
  `birth_date` DATE NOT NULL COMMENT '出生日期',
  `contact_info` VARCHAR(100) NOT NULL COMMENT '联系方式',
  `degree_level` VARCHAR(20) NOT NULL COMMENT '培养层次',
  `gender` CHAR(2) NOT NULL COMMENT '性别',
  `name_cn` VARCHAR(100) NOT NULL COMMENT '中文姓名',
  `name_en` VARCHAR(100) NOT NULL COMMENT '英文姓名',
  `nationality` VARCHAR(50) NOT NULL COMMENT '国籍',
  `passport_expiry` DATE NOT NULL COMMENT '护照有效期',
  `passport_no` VARCHAR(40) NOT NULL COMMENT '护照号',
  UNIQUE KEY `uq_passport_no` (`passport_no`),
  `scholarship_program` VARCHAR(50) NOT NULL COMMENT '奖学金项目',
  `student_category` VARCHAR(30) NOT NULL COMMENT '学生类别',
  `study_period` VARCHAR(30) NOT NULL COMMENT '学习期限',
  PRIMARY KEY (`apply_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='申请信息';

-- ============ 电子档案 ============
CREATE TABLE IF NOT EXISTS `exg_is_archive` (
  `archive_date` DATE NOT NULL COMMENT '归档日期',
  `archive_id` CHAR(40) COMMENT '档案编号',
  `archivist` VARCHAR(50) NOT NULL COMMENT '归档人',
  `file_count` INT NOT NULL COMMENT '文件数量',
  `material_list` TEXT NOT NULL COMMENT '材料清单',
  `storage_path` VARCHAR(255) NOT NULL COMMENT '存储路径',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  UNIQUE KEY `uq_student_id` (`student_id`),
  PRIMARY KEY (`archive_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='电子档案';

-- ============ 离校单及销户记录 ============
CREATE TABLE IF NOT EXISTS `exg_is_departure` (
  `departure_conclusion` VARCHAR(20) NOT NULL COMMENT '离校结论',
  `departure_id` CHAR(20) COMMENT '离校单编号',
  `handle_date` DATE NOT NULL COMMENT '办理日期',
  `handler` VARCHAR(50) NOT NULL COMMENT '经办人',
  `hsk_id` CHAR(20) COMMENT 'HSK记录编号',
  `hsk_verify_result` VARCHAR(20) NOT NULL COMMENT 'HSK核验结果',
  `status_update_result` VARCHAR(20) NOT NULL COMMENT '学籍状态更新结果',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  UNIQUE KEY `uq_student_id` (`student_id`),
  `updated_status` CHAR(2) COMMENT '更新后学籍状态',
  PRIMARY KEY (`departure_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='离校单及销户记录';

-- ============ 汉语水平考试成绩单 ============
CREATE TABLE IF NOT EXISTS `exg_is_hsk` (
  `cert_no` CHAR(24) NOT NULL COMMENT '证书编号',
  UNIQUE KEY `uq_cert_no` (`cert_no`),
  `delay_graduation_flag` TINYINT NOT NULL COMMENT '是否延期毕业',
  `exam_date` DATE NOT NULL COMMENT '考试日期',
  `hsk_id` CHAR(20) COMMENT 'HSK记录编号',
  `hsk_level` VARCHAR(20) NOT NULL COMMENT 'HSK等级',
  `listening_score` DECIMAL(5,2) NOT NULL COMMENT '听力成绩',
  `reading_score` DECIMAL(5,2) NOT NULL COMMENT '阅读成绩',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  `total_score` DECIMAL(5,2) NOT NULL COMMENT '总成绩',
  `verify_info` VARCHAR(100) NOT NULL COMMENT '核验日期及经办人',
  `verify_result` VARCHAR(40) NOT NULL COMMENT '核验结果',
  `writing_score` DECIMAL(5,2) NOT NULL COMMENT '写作成绩',
  PRIMARY KEY (`hsk_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='汉语水平考试成绩单';

-- ============ 申请材料 ============
CREATE TABLE IF NOT EXISTS `exg_is_material` (
  `apply_id` VARCHAR(40) NOT NULL COMMENT '申请编号',
  `audit_opinion` VARCHAR(500) COMMENT '审核意见',
  `audit_status` CHAR(2) NOT NULL COMMENT '审核状态',
  `file_format` VARCHAR(20) NOT NULL COMMENT '文件格式',
  `material_id` CHAR(20) COMMENT '材料编号',
  `material_name` VARCHAR(100) NOT NULL COMMENT '材料名称',
  `material_type` VARCHAR(50) NOT NULL COMMENT '材料类型',
  `upload_date` DATE NOT NULL COMMENT '上传日期',
  PRIMARY KEY (`material_id`),
  KEY `idx_material_id` (`material_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='申请材料';

-- ============ 选课及成绩记录 ============
CREATE TABLE IF NOT EXISTS `exg_is_score` (
  `course_id` CHAR(10) NOT NULL COMMENT '课程代码',
  `course_name` VARCHAR(100) NOT NULL COMMENT '课程名称',
  `course_type` CHAR(2) NOT NULL COMMENT '课程性质',
  `credit` DECIMAL(5,1) NOT NULL COMMENT '课程学分',
  `earned_credit` DECIMAL(5,1) COMMENT '获得学分',
  `final_score` DECIMAL(5,2) COMMENT '总评成绩',
  `pass_flag` TINYINT COMMENT '是否及格',
  `retake_info` VARCHAR(100) COMMENT '补考或重修信息',
  `score_id` DECIMAL(5,2) COMMENT '成绩记录编号',
  `score_system` DECIMAL(5,2) NOT NULL COMMENT '成绩制式',
  `select_status` CHAR(2) NOT NULL COMMENT '选课状态',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  `sync_date` DATE NOT NULL COMMENT '同步日期',
  `tc_id` CHAR(20) COMMENT '教学班编号',
  `term` CHAR(11) NOT NULL COMMENT '学期',
  PRIMARY KEY (`score_id`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_student_id` (`student_id`),
  KEY `idx_tc_id` (`tc_id`),
  KEY `idx_term` (`term`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='选课及成绩记录';

-- ============ 学籍异动结果 ============
CREATE TABLE IF NOT EXISTS `exg_is_status_change` (
  `adjusted_graduation_date` DATE COMMENT '调整后预计毕业日期',
  `change_id` CHAR(40) COMMENT '异动记录编号',
  `change_note` VARCHAR(500) COMMENT '变更说明',
  `change_reason` VARCHAR(500) COMMENT '异动原因',
  `change_type` VARCHAR(40) NOT NULL COMMENT '异动类型',
  `data_source` VARCHAR(40) NOT NULL COMMENT '数据来源',
  `expected_resume_date` DATE COMMENT '预计复学日期',
  `handler` VARCHAR(50) COMMENT '经办人',
  `receive_time` DATE NOT NULL COMMENT '接收时间',
  `source_change_id` CHAR(20) COMMENT '来源系统异动编号',
  UNIQUE KEY `uq_source_change_id` (`source_change_id`),
  `source_update_time` DATE NOT NULL COMMENT '来源系统更新时间',
  `status_after` VARCHAR(20) NOT NULL COMMENT '异动后状态',
  `status_before` VARCHAR(20) NOT NULL COMMENT '异动前状态',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  `sync_status` CHAR(2) NOT NULL COMMENT '同步状态',
  `valid_from` DATE NOT NULL COMMENT '生效日期',
  PRIMARY KEY (`change_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学籍异动结果';

-- ============ 学籍信息 ============
CREATE TABLE IF NOT EXISTS `exg_is_student` (
  `class_name` VARCHAR(50) NOT NULL COMMENT '班级',
  `college_name` VARCHAR(100) NOT NULL COMMENT '学院',
  `degree_level` VARCHAR(20) NOT NULL COMMENT '培养层次',
  `enroll_date` DATE NOT NULL COMMENT '入学日期',
  `expected_graduation_date` DATE NOT NULL COMMENT '预计毕业日期',
  `major_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `major_name` VARCHAR(100) NOT NULL COMMENT '专业',
  `nationality` VARCHAR(50) NOT NULL COMMENT '国籍',
  `org_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `passport_no` VARCHAR(40) NOT NULL COMMENT '护照号',
  UNIQUE KEY `uq_passport_no` (`passport_no`),
  `person_name` VARCHAR(100) NOT NULL COMMENT '姓名',
  `register_status` CHAR(2) NOT NULL COMMENT '注册状态',
  `scholarship_program` VARCHAR(50) NOT NULL COMMENT '奖学金项目',
  `student_id` CHAR(20) COMMENT '学号',
  `student_status` CHAR(2) NOT NULL COMMENT '学籍状态',
  PRIMARY KEY (`student_id`),
  KEY `idx_major_id` (`major_id`),
  KEY `idx_org_id` (`org_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学籍信息';

-- ============ 证件信息 ============
CREATE TABLE IF NOT EXISTS `exg_is_visa` (
  `entry_date` DATE COMMENT '入境日期',
  `passport_expiry` DATE NOT NULL COMMENT '护照有效期止',
  `passport_issue_date` DATE COMMENT '护照签发日期',
  `passport_no` VARCHAR(40) NOT NULL COMMENT '护照号',
  `register_info` VARCHAR(100) NOT NULL COMMENT '登记日期及经办人',
  `residence_permit_expiry` DATE COMMENT '居留许可有效期止',
  `residence_permit_no` VARCHAR(20) COMMENT '居留许可号码',
  `student_or_apply_no` CHAR(20) NOT NULL COMMENT '学号或申请编号',
  `visa_id` CHAR(20) COMMENT '证件记录编号',
  `visa_no` VARCHAR(40) NOT NULL COMMENT '签证号码',
  `visa_type` VARCHAR(40) NOT NULL COMMENT '签证类型',
  PRIMARY KEY (`visa_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='证件信息';

-- ============ 因公外派申请表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_application` (
  `application_title` VARCHAR(20) NOT NULL COMMENT '职称',
  `apply_id` VARCHAR(40) COMMENT '申请编号',
  `apply_times` INT NOT NULL COMMENT '申请次数',
  `apply_type` VARCHAR(40) NOT NULL COMMENT '申请类别',
  `birth_date` DATE NOT NULL COMMENT '出生日期',
  `csc_project_id` CHAR(20) NOT NULL COMMENT '项目编号',
  `current_status` CHAR(2) NOT NULL COMMENT '当前状态',
  `email` VARCHAR(100) NOT NULL COMMENT '电子邮箱',
  `emp_id` CHAR(10) NOT NULL COMMENT '教师编号',
  `emp_name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `funding_source` DECIMAL(18,2) NOT NULL COMMENT '经费来源',
  `gender` CHAR(2) NOT NULL COMMENT '性别',
  `has_invitation` TINYINT NOT NULL COMMENT '是否已取得邀请函',
  `host_country` VARCHAR(50) NOT NULL COMMENT '出访国家/地区',
  `host_institution` VARCHAR(200) NOT NULL COMMENT '邀请单位',
  `language_cert_type` VARCHAR(30) COMMENT '外语水平证明类型',
  `language_score` DECIMAL(5,2) COMMENT '外语成绩',
  `mission_plan` VARCHAR(1000) NOT NULL COMMENT '出访任务/研修计划',
  `org_name` VARCHAR(100) NOT NULL COMMENT '所在单位',
  `phone` VARCHAR(20) NOT NULL COMMENT '联系电话',
  `planned_days` INT NOT NULL COMMENT '拟在外天数',
  `planned_departure_date` DATE NOT NULL COMMENT '拟出国日期',
  `planned_return_date` DATE NOT NULL COMMENT '拟回国日期',
  `position` VARCHAR(50) COMMENT '职务',
  `project_id` CHAR(12) COMMENT '经费项目号',
  `submitted_at` DATETIME NOT NULL COMMENT '申请提交时间',
  PRIMARY KEY (`apply_id`),
  KEY `idx_emp_id` (`emp_id`),
  KEY `idx_project_id` (`project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='因公外派申请表';

-- ============ 审批记录表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_approval` (
  `apply_id` VARCHAR(40) NOT NULL COMMENT '申请编号',
  `approval_dept` VARCHAR(100) NOT NULL COMMENT '审批部门',
  `approval_id` VARCHAR(50) COMMENT '审批编号',
  `approval_node` VARCHAR(30) NOT NULL COMMENT '审批节点',
  `approval_opinion` VARCHAR(500) COMMENT '审批意见',
  `approval_result` VARCHAR(20) NOT NULL COMMENT '审批结果',
  `approval_seq` INT NOT NULL COMMENT '审批序号',
  UNIQUE KEY `uq_approval_seq` (`approval_seq`),
  `approved_at` DATE NOT NULL COMMENT '审批时间',
  `approver_name` VARCHAR(50) NOT NULL COMMENT '审批人姓名',
  `csc_admission_no` VARCHAR(50) COMMENT 'CSC 录取文号',
  `emp_id` CHAR(10) NOT NULL COMMENT '审批人编号',
  `forward_csc_time` DATE COMMENT '转报 CSC 时间',
  `is_final` TINYINT NOT NULL COMMENT '是否终审',
  PRIMARY KEY (`approval_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批记录表';

-- ============ 归档表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_archive` (
  `ach_archive_flag` TINYINT NOT NULL COMMENT '是否含科研成果归档',
  `apply_id` VARCHAR(40) NOT NULL COMMENT '申请编号',
  UNIQUE KEY `uq_apply_id` (`apply_id`),
  `archive_date` DATE NOT NULL COMMENT '归档日期',
  `archive_dept` VARCHAR(100) NOT NULL COMMENT '归档部门',
  `archive_id` CHAR(40) COMMENT '归档编号',
  `archive_status` CHAR(2) NOT NULL COMMENT '档案状态',
  `archivist` VARCHAR(50) NOT NULL COMMENT '归档人',
  `box_no` VARCHAR(30) COMMENT '档案盒号',
  `emp_id` CHAR(10) NOT NULL COMMENT '教师编号',
  `material_count` INT NOT NULL COMMENT '材料份数',
  `material_list` TEXT NOT NULL COMMENT '归档材料清单',
  `retention_period` VARCHAR(20) NOT NULL COMMENT '保管期限',
  PRIMARY KEY (`archive_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='归档表';

-- ============ 国家留学基金委项目信息表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_csc_project` (
  `accepting_dept` VARCHAR(100) NOT NULL COMMENT '受理部门',
  `announcement_url` VARCHAR(255) COMMENT '公告链接',
  `annual_quota` DECIMAL(18,2) NOT NULL COMMENT '年度名额',
  `apply_end_date` DATE NOT NULL COMMENT '申报截止日期',
  `apply_start_date` DATE NOT NULL COMMENT '申报开始日期',
  `csc_project_id` CHAR(20) COMMENT 'D15-项目编号',
  `dispatch_channel` VARCHAR(20) NOT NULL COMMENT '选派渠道',
  `dispatch_months` INT NOT NULL COMMENT '派出期限（月）',
  `funding_content` DECIMAL(18,2) COMMENT '资助内容',
  `funding_standard` DECIMAL(18,2) COMMENT '资助标准（元/月）',
  `language_requirement` VARCHAR(100) COMMENT '外语合格标准',
  `project_category` CHAR(2) NOT NULL COMMENT '项目类别',
  `project_name` VARCHAR(200) NOT NULL COMMENT '项目名称',
  `publish_status` CHAR(2) NOT NULL COMMENT '发布状态',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`csc_project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国家留学基金委项目信息表';

-- ============ 经费核销表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_expense_claim` (
  `accommodation_fee` DECIMAL(18,2) NOT NULL COMMENT '住宿费',
  `audit_opinion` VARCHAR(500) COMMENT '审核意见',
  `audit_status` CHAR(2) NOT NULL COMMENT '审核状态',
  `auditor` VARCHAR(30) COMMENT '审核人',
  `claim_id` CHAR(24) COMMENT '核销编号',
  `claim_time` DATE NOT NULL COMMENT '核销申请时间',
  `emp_id` CHAR(10) NOT NULL COMMENT '教师编号',
  `finance_approve_date` DATE COMMENT '财务审核通过日期',
  `intl_travel_fee` DECIMAL(18,2) NOT NULL COMMENT '国际旅费',
  `living_fee` DECIMAL(18,2) NOT NULL COMMENT '生活费',
  `other_fee` DECIMAL(18,2) NOT NULL COMMENT '其他费用',
  `project_id` CHAR(12) COMMENT '经费项目号',
  `receipt_count` INT NOT NULL COMMENT '票据张数',
  `self_paid_amount` DECIMAL(18,2) NOT NULL COMMENT '自付金额',
  `total_fee` DECIMAL(18,2) NOT NULL COMMENT '费用合计',
  `total_funding` DECIMAL(18,2) NOT NULL COMMENT '资助总额',
  `trip_id` CHAR(24) NOT NULL COMMENT '出访编号',
  UNIQUE KEY `uq_trip_id` (`trip_id`),
  `visa_insurance_fee` DECIMAL(18,2) NOT NULL COMMENT '签证/保险费',
  `voucher_no` VARCHAR(100) COMMENT '财务凭证号',
  PRIMARY KEY (`claim_id`),
  KEY `idx_emp_id` (`emp_id`),
  KEY `idx_project_id` (`project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='经费核销表';

-- ============ 立项备案表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_filing` (
  `apply_id` VARCHAR(40) NOT NULL COMMENT '申请编号',
  UNIQUE KEY `uq_apply_id` (`apply_id`),
  `approve_date` DATE NOT NULL COMMENT '立项批准日期',
  `approved_departure_date` DATE NOT NULL COMMENT '批准出国日期',
  `approved_months` INT NOT NULL COMMENT '批准派出期限（月）',
  `approved_return_date` DATE NOT NULL COMMENT '批准回国日期',
  `archive_dept` VARCHAR(100) NOT NULL COMMENT '归档部门',
  `change_reason` VARCHAR(500) COMMENT '变更原因',
  `emp_id` CHAR(10) NOT NULL COMMENT '教师编号',
  `filing_dept` VARCHAR(100) NOT NULL COMMENT '备案部门',
  `filing_handler` VARCHAR(30) NOT NULL COMMENT '备案经办人',
  `filing_id` CHAR(40) COMMENT '备案编号',
  `filing_status` CHAR(2) NOT NULL COMMENT '立项备案状态',
  PRIMARY KEY (`filing_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='立项备案表';

-- ============ 逾期未归预警表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_overdue_warning` (
  `close_time` VARCHAR(40) COMMENT '关闭时间',
  `emp_id` CHAR(10) NOT NULL COMMENT '教师编号',
  `handle_measure` VARCHAR(500) COMMENT '处理措施',
  `handle_result` VARCHAR(500) COMMENT '处理结果',
  `handler` VARCHAR(50) COMMENT '处理人',
  `notify_method` VARCHAR(50) NOT NULL COMMENT '通知方式',
  `notify_target` VARCHAR(100) NOT NULL COMMENT '通知对象',
  `overdue_days` INT NOT NULL COMMENT '逾期天数',
  `report_school_flag` TINYINT NOT NULL COMMENT '是否上报学校',
  `trigger_rule` VARCHAR(100) NOT NULL COMMENT '触发规则',
  `trigger_time` DATE NOT NULL COMMENT '预警触发时间',
  `trip_id` CHAR(24) NOT NULL COMMENT '出访编号',
  UNIQUE KEY `uq_trip_id` (`trip_id`),
  `warning_id` CHAR(40) COMMENT '预警编号',
  `warning_level` VARCHAR(20) NOT NULL COMMENT '预警级别',
  PRIMARY KEY (`warning_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='逾期未归预警表';

-- ============ 行前确认与证照表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_pre_departure` (
  `commitment_flag` TINYINT NOT NULL COMMENT '承诺书签署',
  `confirm_time` DATE NOT NULL COMMENT '确认时间',
  `emp_id` CHAR(10) NOT NULL COMMENT '教师编号',
  `filing_id` CHAR(40) NOT NULL COMMENT '备案编号',
  `handler` VARCHAR(50) NOT NULL COMMENT '经办人',
  `passport_expiry` DATE NOT NULL COMMENT '护照有效期至',
  `passport_no` VARCHAR(40) NOT NULL COMMENT '护照号码',
  UNIQUE KEY `uq_passport_no` (`passport_no`),
  `passport_receive_date` DATE COMMENT '护照领取日期',
  `passport_return_date` DATE COMMENT '护照归还日期',
  `passport_status` CHAR(2) NOT NULL COMMENT '证照状态',
  `passport_type` VARCHAR(20) NOT NULL COMMENT '护照类型',
  `pre_edu_flag` TINYINT NOT NULL COMMENT '行前教育完成',
  `precheck_id` CHAR(24) COMMENT '行前确认编号',
  `task_approval_no` VARCHAR(30) COMMENT '任务批件号',
  PRIMARY KEY (`precheck_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='行前确认与证照表';

-- ============ 总结与成果表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_summary` (
  `ach_no` CHAR(16) COMMENT '科研成果编号',
  `audit_opinion` VARCHAR(500) COMMENT '审核意见',
  `audit_result` VARCHAR(40) NOT NULL COMMENT '审核结果',
  `course_count` INT NOT NULL COMMENT '课程/教材建设数',
  `csc_ack_flag` TINYINT NOT NULL COMMENT '成果是否标注 CSC 资助',
  `emp_id` CHAR(10) NOT NULL COMMENT '教师编号',
  `on_time_flag` TINYINT NOT NULL COMMENT '是否按期提交',
  `outcome_brief` VARCHAR(500) COMMENT '研修成果简介',
  `paper_count` INT NOT NULL COMMENT '发表论文数',
  `patent_count` INT NOT NULL COMMENT '专利/软著数',
  `report_title` VARCHAR(200) NOT NULL COMMENT '总结报告标题',
  `submitted_at` DATETIME NOT NULL COMMENT '提交时间',
  `summary_id` VARCHAR(50) COMMENT '总结编号',
  `trip_id` CHAR(24) NOT NULL COMMENT '出访编号',
  UNIQUE KEY `uq_trip_id` (`trip_id`),
  PRIMARY KEY (`summary_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='总结与成果表';

-- ============ 教师在校状态表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_teacher_status` (
  `current_status` CHAR(2) NOT NULL COMMENT '当前状态',
  `effective_time` DATE NOT NULL COMMENT '状态生效时间',
  `emp_id` CHAR(10) NOT NULL COMMENT '教师编号',
  `end_at` VARCHAR(40) COMMENT '状态结束时间',
  `status_id` VARCHAR(40) COMMENT '状态编号',
  `sync_error` VARCHAR(500) COMMENT '同步失败原因',
  `sync_status` CHAR(2) NOT NULL COMMENT '同步师资管理',
  `sync_time` DATE COMMENT '同步时间',
  `trip_id` CHAR(24) COMMENT '出访编号',
  PRIMARY KEY (`status_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教师在校状态表';

-- ============ 出访与回国记录表 ============
CREATE TABLE IF NOT EXISTS `exg_ob_trip_record` (
  `actual_days` INT COMMENT '实际在外天数',
  `actual_departure_date` DATE NOT NULL COMMENT '实际出境日期',
  `actual_return_date` DATE COMMENT '实际入境日期',
  `data_source` VARCHAR(40) NOT NULL COMMENT '数据来源',
  `departure_port` VARCHAR(30) COMMENT '出境口岸',
  `emp_id` CHAR(10) NOT NULL COMMENT '教师编号',
  `filing_id` CHAR(40) NOT NULL COMMENT '备案编号',
  UNIQUE KEY `uq_filing_id` (`filing_id`),
  `flight_no` VARCHAR(20) COMMENT '航班号',
  `host_country` VARCHAR(50) NOT NULL COMMENT '目的国家/地区',
  `on_time_flag` TINYINT NOT NULL COMMENT '是否按期回国',
  `overdue_days` INT NOT NULL COMMENT '逾期天数',
  `return_port` VARCHAR(30) COMMENT '入境口岸',
  `return_register_time` DATE COMMENT '回国登记时间',
  `trip_id` CHAR(24) COMMENT '出访编号',
  `trip_status` CHAR(2) NOT NULL COMMENT '出访状态',
  PRIMARY KEY (`trip_id`),
  KEY `idx_emp_id` (`emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='出访与回国记录表';

-- ============ 交流院校机构主数据 ============
CREATE TABLE IF NOT EXISTS `exg_partner_inst` (
  `agreement_no` VARCHAR(40) COMMENT '协议编号',
  `country_code` CHAR(3) COMMENT '国别码',
  `partner_id` CHAR(12) COMMENT '机构ID',
  `partner_name` VARCHAR(100) NOT NULL COMMENT '机构名称',
  `partner_status` CHAR(2) NOT NULL COMMENT '机构状态',
  `partner_type` CHAR(2) NOT NULL COMMENT '机构类型',
  PRIMARY KEY (`partner_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交流院校机构主数据';

-- ============ 各学院交流生名额表（教务处统一发布） ============
CREATE TABLE IF NOT EXISTS `exg_quota` (
  `available_quota` INT NOT NULL COMMENT '可用名额',
  `college_name` VARCHAR(100) NOT NULL COMMENT '学院名称',
  `major_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `major_name` VARCHAR(100) NOT NULL COMMENT '专业名称',
  `org_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `person_id` CHAR(20) NOT NULL COMMENT '关联ID（新增）',
  `published_at` DATE NOT NULL COMMENT '发布时间',
  `publisher_name` VARCHAR(50) NOT NULL COMMENT '发布人',
  `quota_id` VARCHAR(40) COMMENT '名额编号',
  `term` CHAR(11) NOT NULL COMMENT '学年学期',
  `used_quota` INT NOT NULL COMMENT '已用名额',
  PRIMARY KEY (`quota_id`),
  KEY `idx_major_id` (`major_id`),
  KEY `idx_org_id` (`org_id`),
  KEY `idx_person_id` (`person_id`),
  KEY `idx_term` (`term`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='各学院交流生名额表（教务处统一发布）';

-- ============ 外校推荐材料表（派出高校提交） ============
CREATE TABLE IF NOT EXISTS `exg_recommend_material` (
  `apply_id` VARCHAR(40) NOT NULL COMMENT '关联申请编号',
  UNIQUE KEY `uq_apply_id` (`apply_id`),
  `enrollment_cert_path` VARCHAR(255) NOT NULL COMMENT '在读证明附件',
  `handler_name` VARCHAR(50) NOT NULL COMMENT '经办人',
  `home_school_office` VARCHAR(100) NOT NULL COMMENT '派出学校教务处',
  `official_opinion` VARCHAR(500) NOT NULL COMMENT '官方推荐意见',
  `rec_date` DATE NOT NULL COMMENT '推荐日期',
  `rec_id` VARCHAR(40) COMMENT '推荐编号',
  `transcript_path` DECIMAL(5,2) NOT NULL COMMENT '官方成绩单附件',
  PRIMARY KEY (`rec_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='外校推荐材料表（派出高校提交）';

-- ============ 交流生成绩记录表（选课及成绩管理生成） ============
CREATE TABLE IF NOT EXISTS `exg_score_record` (
  `course_id` CHAR(10) NOT NULL COMMENT '课程代码',
  `course_name` VARCHAR(100) NOT NULL COMMENT '课程名称',
  `credit` DECIMAL(5,1) NOT NULL COMMENT '学分',
  `entry_emp_name` VARCHAR(30) NOT NULL COMMENT '录入人',
  `entry_time` DATE NOT NULL COMMENT '录入时间',
  `exam_score` DECIMAL(5,2) NOT NULL COMMENT '考核成绩',
  `grade_level` VARCHAR(20) COMMENT '成绩等级',
  `score_id` DECIMAL(5,2) COMMENT '成绩记录编号',
  `temp_student_id` CHAR(20) NOT NULL COMMENT '关联临时学号',
  `term` CHAR(11) NOT NULL COMMENT '学期',
  PRIMARY KEY (`score_id`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_term` (`term`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交流生成绩记录表（选课及成绩管理生成）';

-- ============ 导师接收意见表（各学院出具） ============
CREATE TABLE IF NOT EXISTS `exg_supervisor_opinion` (
  `accept_opinion` VARCHAR(500) NOT NULL COMMENT '接收意见',
  `apply_id` VARCHAR(40) NOT NULL COMMENT '关联申请编号',
  `college_name` VARCHAR(100) NOT NULL COMMENT '所属学院',
  `course_plan` VARCHAR(500) COMMENT '拟修读课程方案',
  `emp_id` CHAR(10) NOT NULL COMMENT '接收导师工号',
  `emp_name` VARCHAR(50) NOT NULL COMMENT '导师姓名',
  `opinion_id` CHAR(20) COMMENT '意见编号',
  `org_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `submitted_at` DATETIME NOT NULL COMMENT '提交时间',
  PRIMARY KEY (`opinion_id`),
  KEY `idx_emp_id` (`emp_id`),
  KEY `idx_org_id` (`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='导师接收意见表（各学院出具）';

-- ============ 交流生临时学籍信息表（学籍管理生成） ============
CREATE TABLE IF NOT EXISTS `exg_temp_student` (
  `admission_id` CHAR(40) NOT NULL COMMENT '关联录取编号',
  UNIQUE KEY `uq_admission_id` (`admission_id`),
  `college_name` VARCHAR(100) NOT NULL COMMENT '所属学院',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `creator_name` VARCHAR(50) NOT NULL COMMENT '创建人',
  `end_date` DATE NOT NULL COMMENT '交流结束日期',
  `id_card_no` CHAR(18) NOT NULL COMMENT '身份证号',
  UNIQUE KEY `uq_id_card_no` (`id_card_no`),
  `major_name` VARCHAR(100) NOT NULL COMMENT '所学专业',
  `org_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `person_id` CHAR(20) NOT NULL COMMENT '关联ID（新增）',
  `start_date` DATE NOT NULL COMMENT '交流开始日期',
  `student_name` VARCHAR(50) NOT NULL COMMENT '学生姓名',
  `student_status` CHAR(2) NOT NULL COMMENT '学籍状态',
  `temp_student_id` CHAR(20) COMMENT '临时学号',
  PRIMARY KEY (`temp_student_id`),
  KEY `idx_org_id` (`org_id`),
  KEY `idx_person_id` (`person_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交流生临时学籍信息表（学籍管理生成）';

-- ============ 国际访学申请材料 ============
CREATE TABLE IF NOT EXISTS `exg_vst_application` (
  `abroad_apply_file` VARCHAR(255) NOT NULL COMMENT '境外交流申请表',
  `apply_date` DATE NOT NULL COMMENT '申请日期',
  `apply_id` VARCHAR(40) COMMENT '申请编号',
  `apply_status` CHAR(2) NOT NULL COMMENT '申请状态',
  `commitment_file` VARCHAR(255) COMMENT '承诺书',
  `course_plan_file` VARCHAR(255) COMMENT '国际院校意向选课清单',
  `language_cert_file` VARCHAR(255) COMMENT '语言证书',
  `project_id` CHAR(12) NOT NULL COMMENT '项目编号',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`apply_id`),
  KEY `idx_project_id` (`project_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国际访学申请材料';

-- ============ 国际访学材料归档台账 ============
CREATE TABLE IF NOT EXISTS `exg_vst_archive` (
  `apply_id` VARCHAR(40) NOT NULL COMMENT '申请编号',
  `archive_date` DATE NOT NULL COMMENT '归档日期',
  `archive_dept` VARCHAR(100) NOT NULL COMMENT '归档部门',
  `archive_id` CHAR(40) COMMENT '归档编号',
  `material_list` TEXT NOT NULL COMMENT '归档材料清单',
  `retention_period` VARCHAR(20) NOT NULL COMMENT '保管期限',
  `storage_location` VARCHAR(100) COMMENT '存放位置',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`archive_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国际访学材料归档台账';

-- ============ 学分换算与成绩录入记录 ============
CREATE TABLE IF NOT EXISTS `exg_vst_credit_convert` (
  `convert_id` CHAR(40) COMMENT '换算录入编号',
  `converted_score` DECIMAL(5,2) NOT NULL COMMENT '换算后成绩',
  `course_id` CHAR(10) NOT NULL COMMENT '本校课程代码',
  `course_name` VARCHAR(100) NOT NULL COMMENT '本校课程名称',
  `entry_date` DATE NOT NULL COMMENT '录入日期',
  `entry_user` VARCHAR(50) NOT NULL COMMENT '录入人',
  `foreign_course_id` CHAR(30) NOT NULL COMMENT '外校课程代码',
  `foreign_course_name` VARCHAR(100) NOT NULL COMMENT '外校课程名称',
  `foreign_credit` DECIMAL(5,1) NOT NULL COMMENT '外校学分',
  `foreign_score` DECIMAL(5,2) NOT NULL COMMENT '外校成绩',
  `foreign_transcript_id` DECIMAL(5,2) NOT NULL COMMENT '外校成绩单编号',
  `recognized_credit` DECIMAL(5,1) NOT NULL COMMENT '认定学分',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`convert_id`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学分换算与成绩录入记录';

-- ============ 学生出境信息台账 ============
CREATE TABLE IF NOT EXISTS `exg_vst_departure` (
  `actual_return_date` DATE COMMENT '实际返校日期',
  `apply_id` VARCHAR(40) NOT NULL COMMENT '申请编号',
  `departure_date` DATE NOT NULL COMMENT '出境日期',
  `departure_id` CHAR(20) COMMENT '出境登记编号',
  `host_country` VARCHAR(50) NOT NULL COMMENT '目的地国家或地区',
  `partner_school` VARCHAR(100) NOT NULL COMMENT '合作院校',
  `planned_return_date` DATE NOT NULL COMMENT '计划返校日期',
  `return_status` CHAR(2) NOT NULL COMMENT '返校状态',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`departure_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生出境信息台账';

-- ============ 外校成绩单 ============
CREATE TABLE IF NOT EXISTS `exg_vst_foreign_transcript` (
  `foreign_course_id` CHAR(30) NOT NULL COMMENT '外校课程代码',
  `foreign_course_name` VARCHAR(100) NOT NULL COMMENT '外校课程名称',
  `foreign_credit` DECIMAL(5,1) NOT NULL COMMENT '外校学分',
  `foreign_score` DECIMAL(5,2) NOT NULL COMMENT '外校成绩',
  `foreign_transcript_id` DECIMAL(5,2) COMMENT '外校成绩单编号',
  `issue_date` DATE NOT NULL COMMENT '出具日期',
  `partner_school` VARCHAR(100) NOT NULL COMMENT '合作院校',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  `study_term` VARCHAR(30) NOT NULL COMMENT '修读学期',
  PRIMARY KEY (`foreign_transcript_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='外校成绩单';

-- ============ 国际访学助学金申请表 ============
CREATE TABLE IF NOT EXISTS `exg_vst_grant` (
  `apply_amount` DECIMAL(18,2) NOT NULL COMMENT '申请金额',
  `apply_date` DATE NOT NULL COMMENT '申请日期',
  `apply_id` VARCHAR(40) NOT NULL COMMENT '访学申请编号',
  `apply_reason` VARCHAR(500) NOT NULL COMMENT '申请理由',
  `approved_amount` DECIMAL(18,2) COMMENT '批准金额',
  `audit_opinion` VARCHAR(500) COMMENT '审核意见',
  `funding_approve_result` DECIMAL(18,2) COMMENT '经费审批结果',
  `grant_apply_file` VARCHAR(255) NOT NULL COMMENT '助学金申请表',
  `grant_date` DATE COMMENT '拨款日期',
  `grant_id` CHAR(20) COMMENT '助学金申请编号',
  `grant_status` CHAR(2) NOT NULL COMMENT '拨款状态',
  `material_audit_result` VARCHAR(20) NOT NULL COMMENT '材料审核结果',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`grant_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国际访学助学金申请表';

-- ============ 国际访学未按时返校预警台账 ============
CREATE TABLE IF NOT EXISTS `exg_vst_overdue` (
  `departure_id` CHAR(20) NOT NULL COMMENT '出境登记编号',
  `handle_note` VARCHAR(500) COMMENT '处理说明',
  `overdue_days` INT NOT NULL COMMENT '逾期天数',
  `planned_return_date` DATE NOT NULL COMMENT '计划返校日期',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  `warning_date` DATE NOT NULL COMMENT '预警日期',
  `warning_id` CHAR(40) COMMENT '预警编号',
  `warning_status` CHAR(2) NOT NULL COMMENT '预警状态',
  PRIMARY KEY (`warning_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国际访学未按时返校预警台账';

-- ============ 护照签证信息 ============
CREATE TABLE IF NOT EXISTS `exg_vst_passport` (
  `doc_id` CHAR(20) COMMENT '证件信息编号',
  `passport_expiry` DATE NOT NULL COMMENT '护照有效期至',
  `passport_no` VARCHAR(40) NOT NULL COMMENT '护照号码',
  UNIQUE KEY `uq_passport_no` (`passport_no`),
  `scan_file` VARCHAR(255) COMMENT '护照签证扫描件',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  `visa_expiry` DATE COMMENT '签证有效期至',
  `visa_no` VARCHAR(40) COMMENT '签证号码',
  `visa_type` VARCHAR(40) COMMENT '签证类型',
  PRIMARY KEY (`doc_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='护照签证信息';

-- ============ 国际访学项目公告 ============
CREATE TABLE IF NOT EXISTS `exg_vst_project` (
  `announcement_content` TEXT NOT NULL COMMENT '公告内容',
  `apply_condition` VARCHAR(500) NOT NULL COMMENT '申请条件',
  `apply_end_date` DATE NOT NULL COMMENT '申请截止日期',
  `apply_start_date` DATE NOT NULL COMMENT '申请开始日期',
  `host_country` VARCHAR(50) NOT NULL COMMENT '目标国家或地区',
  `partner_school` VARCHAR(100) NOT NULL COMMENT '合作院校',
  `project_id` CHAR(12) COMMENT '项目编号',
  `project_name` VARCHAR(200) NOT NULL COMMENT '项目名称',
  `publish_dept` VARCHAR(50) NOT NULL COMMENT '发布单位',
  `published_at` DATE NOT NULL COMMENT '发布日期',
  `visit_end_date` DATE NOT NULL COMMENT '访学结束日期',
  `visit_start_date` DATE NOT NULL COMMENT '访学开始日期',
  PRIMARY KEY (`project_id`),
  KEY `idx_project_id` (`project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国际访学项目公告';

-- ============ 确认返校（国际）学生学籍信息 ============
CREATE TABLE IF NOT EXISTS `exg_vst_return_confirm` (
  `confirm_date` DATE NOT NULL COMMENT '返校确认日期',
  `confirm_dept` VARCHAR(50) NOT NULL COMMENT '确认部门',
  `confirmer` VARCHAR(50) NOT NULL COMMENT '确认人',
  `student_id` CHAR(20) COMMENT '学号',
  `student_name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `student_status` CHAR(2) NOT NULL COMMENT '学籍状态',
  PRIMARY KEY (`student_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='确认返校（国际）学生学籍信息';

-- ============ 国际访学返校备案登记 ============
CREATE TABLE IF NOT EXISTS `exg_vst_return_filing` (
  `actual_return_date` DATE NOT NULL COMMENT '实际返校日期',
  `filer` VARCHAR(50) NOT NULL COMMENT '备案人',
  `filing_date` DATE NOT NULL COMMENT '备案日期',
  `filing_status` CHAR(2) NOT NULL COMMENT '备案状态',
  `report_id` VARCHAR(50) NOT NULL COMMENT '报到编号',
  `return_filing_id` CHAR(20) COMMENT '返校备案编号',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`return_filing_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国际访学返校备案登记';

-- ============ 国际访学返校报到材料 ============
CREATE TABLE IF NOT EXISTS `exg_vst_return_report` (
  `actual_return_date` DATE NOT NULL COMMENT '实际返校日期',
  `departure_id` CHAR(20) NOT NULL COMMENT '出境登记编号',
  `partner_transcript_file` DECIMAL(5,2) COMMENT '合作院校成绩单',
  `report_date` DATE NOT NULL COMMENT '报到日期',
  `report_id` VARCHAR(50) COMMENT '报到编号',
  `report_note` VARCHAR(500) COMMENT '报到说明',
  `return_apply_file` VARCHAR(255) NOT NULL COMMENT '返校报到申请表',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  PRIMARY KEY (`report_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国际访学返校报到材料';

-- ============ 备案审核结果 ============
CREATE TABLE IF NOT EXISTS `exg_vst_review` (
  `apply_id` VARCHAR(40) NOT NULL COMMENT '申请编号',
  `person_id` CHAR(20) NOT NULL COMMENT '关联ID（新增）',
  `review_date` DATE NOT NULL COMMENT '审核日期',
  `review_dept` VARCHAR(50) NOT NULL COMMENT '审核部门',
  `review_id` VARCHAR(50) COMMENT '审核编号',
  `review_opinion` VARCHAR(500) COMMENT '审核意见',
  `review_result` CHAR(2) NOT NULL COMMENT '审核结果',
  `reviewer` VARCHAR(50) NOT NULL COMMENT '审核人',
  PRIMARY KEY (`review_id`),
  KEY `idx_person_id` (`person_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='备案审核结果';

-- ============ 国际交流学生学籍信息 ============
CREATE TABLE IF NOT EXISTS `exg_vst_student` (
  `class_name` VARCHAR(50) NOT NULL COMMENT '班级',
  `college_name` VARCHAR(100) NOT NULL COMMENT '学院',
  `email` VARCHAR(100) COMMENT '电子邮箱',
  `gender` CHAR(2) NOT NULL COMMENT '性别',
  `major_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `major_name` VARCHAR(100) NOT NULL COMMENT '专业',
  `org_id` CHAR(6) NOT NULL COMMENT '关联ID（新增）',
  `phone` VARCHAR(20) COMMENT '联系电话',
  `student_id` CHAR(20) COMMENT '学号',
  `student_name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `student_status` CHAR(2) NOT NULL COMMENT '学籍状态',
  PRIMARY KEY (`student_id`),
  KEY `idx_major_id` (`major_id`),
  KEY `idx_org_id` (`org_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国际交流学生学籍信息';

-- ============ 学生成绩单 ============
CREATE TABLE IF NOT EXISTS `exg_vst_transcript` (
  `course_id` CHAR(10) NOT NULL COMMENT '课程代码',
  `course_name` VARCHAR(100) NOT NULL COMMENT '课程名称',
  `course_score` DECIMAL(5,2) NOT NULL COMMENT '课程成绩',
  `credit` DECIMAL(5,1) NOT NULL COMMENT '课程学分',
  `issue_date` DATE NOT NULL COMMENT '出具日期',
  `student_id` CHAR(20) NOT NULL COMMENT '学号',
  `term` CHAR(11) NOT NULL COMMENT '学期',
  `transcript_id` DECIMAL(5,2) COMMENT '成绩单编号',
  PRIMARY KEY (`transcript_id`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_student_id` (`student_id`),
  KEY `idx_term` (`term`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生成绩单';
