-- 12 组校医院表结构。请在独立的 MySQL 8 测试库执行。
/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_account_state` (
  `account` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `deleted` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`account`),
  CONSTRAINT `fk_hos_account_state_0` FOREIGN KEY (`account`) REFERENCES `hos_portal_account` (`account`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号注销/停用状态';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actor` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `action` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统审计日志';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_business_code` (
  `entity` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `object_key` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `code` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '验证码（导出时脱敏）',
  `legacy` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `archived` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`entity`,`object_key`),
  UNIQUE KEY `uk_hos_business_code_1` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='患者、职工、药品等业务编码映射';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_code_sequence` (
  `scope` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `value` bigint NOT NULL,
  PRIMARY KEY (`scope`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='业务编码流水计数器';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_drug` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `drug_group` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `specification` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `unit` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `price` bigint NOT NULL COMMENT '金额（分）',
  `threshold` bigint NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='药品目录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_encounter` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `schedule_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `sequence` bigint NOT NULL,
  `status` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `complaint` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `diagnosis` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_hos_encounter_1` (`schedule_id`,`sequence`),
  KEY `fk_hos_encounter_1` (`patient_id`),
  CONSTRAINT `fk_hos_encounter_0` FOREIGN KEY (`schedule_id`) REFERENCES `hos_schedule` (`id`),
  CONSTRAINT `fk_hos_encounter_1` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='门诊就诊记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_feature_migration` (
  `name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='功能升级记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_health_record` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `kind` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `notes` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `result` text COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_hos_health_record_0` (`patient_id`),
  CONSTRAINT `fk_hos_health_record_0` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='健康检查/随访记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_patient` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `campus_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `student_id` char(20) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci DEFAULT NULL,
  `emp_id` char(10) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci DEFAULT NULL,
  `external_source` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '外部身份来源表',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_hos_patient_1` (`campus_id`),
  UNIQUE KEY `uk_patient_student` (`student_id`),
  UNIQUE KEY `uk_patient_emp` (`emp_id`),
  KEY `idx_patient_external` (`external_source`),
  CONSTRAINT `fk_patient_emp` FOREIGN KEY (`emp_id`) REFERENCES `faculty_mgmt`.`t_employee` (`emp_id`) ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT `fk_patient_student` FOREIGN KEY (`student_id`) REFERENCES `student_status_mgmt`.`student` (`student_id`) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='患者基本信息';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_patient_identity` (
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `identity_type` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`patient_id`),
  CONSTRAINT `fk_hos_patient_identity_0` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='患者身份类型（学生/教职工/校外）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_account` (
  `account` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `password` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '登录密码哈希（导出时脱敏）',
  `role` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `unified_login` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL,
  `business_id` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'account.account.business_id',
  PRIMARY KEY (`account`),
  UNIQUE KEY `uk_hos_portal_account_1` (`patient_id`),
  KEY `idx_portal_unified` (`unified_login`),
  CONSTRAINT `fk_hos_portal_account_0` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='门户账号';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_bill` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `encounter_id` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `department` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `item` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `amount` bigint NOT NULL COMMENT '金额（分）',
  `status` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_hos_portal_bill_0` (`encounter_id`),
  KEY `fk_hos_portal_bill_1` (`patient_id`),
  CONSTRAINT `fk_hos_portal_bill_0` FOREIGN KEY (`encounter_id`) REFERENCES `hos_encounter` (`id`),
  CONSTRAINT `fk_hos_portal_bill_1` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='费用明细';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_consult` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `department` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `question` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `answer` text COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_hos_portal_consult_0` (`patient_id`),
  CONSTRAINT `fk_hos_portal_consult_0` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='在线咨询';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_exam` (
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `details` text COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'JSON 明细',
  `conclusion` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `advice` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `completed` bigint NOT NULL DEFAULT '0',
  `package` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `exam_no` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `doctor` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `auditor` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `created_at` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `updated_at` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `printed_at` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `print_count` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`patient_id`,`day`),
  CONSTRAINT `fk_hos_portal_exam_0` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='体检记录（含体检表 JSON）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_exam_seq` (
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `seq` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`day`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='体检编号日序列';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_notification` (
  `account` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `seen` text COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`account`),
  CONSTRAINT `fk_hos_portal_notification_0` FOREIGN KEY (`account`) REFERENCES `hos_portal_account` (`account`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知已读状态';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_profile` (
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `details` text COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'JSON 明细',
  PRIMARY KEY (`patient_id`),
  CONSTRAINT `fk_hos_portal_profile_0` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学生健康档案（JSON）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_quota` (
  `schedule_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `frozen` bigint NOT NULL DEFAULT '0',
  `demo_booked` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`schedule_id`),
  CONSTRAINT `fk_hos_portal_quota_0` FOREIGN KEY (`schedule_id`) REFERENCES `hos_schedule` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='预约号源配额';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_quota_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `schedule_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `action` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `quantity` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_hos_portal_quota_log_0` (`schedule_id`),
  CONSTRAINT `fk_hos_portal_quota_log_0` FOREIGN KEY (`schedule_id`) REFERENCES `hos_schedule` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='号源变更日志';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_quota_request` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `schedule_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_hos_portal_quota_request_0` (`schedule_id`),
  CONSTRAINT `fk_hos_portal_quota_request_0` FOREIGN KEY (`schedule_id`) REFERENCES `hos_schedule` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='号源申请';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_receipt` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `method` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `channel` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `amount` bigint NOT NULL COMMENT '金额（分）',
  `insurance` bigint NOT NULL COMMENT '金额（分）',
  PRIMARY KEY (`id`),
  KEY `fk_hos_portal_receipt_0` (`patient_id`),
  CONSTRAINT `fk_hos_portal_receipt_0` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='收费凭证';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_receipt_item` (
  `bill_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `receipt_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`bill_id`),
  KEY `fk_hos_portal_receipt_item_0` (`receipt_id`),
  CONSTRAINT `fk_hos_portal_receipt_item_0` FOREIGN KEY (`receipt_id`) REFERENCES `hos_portal_receipt` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='凭证与费用关联';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_record` (
  `encounter_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `history` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `diagnosis` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `plan` text COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`encounter_id`),
  CONSTRAINT `fk_hos_portal_record_0` FOREIGN KEY (`encounter_id`) REFERENCES `hos_encounter` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='门诊病历（主诉/诊断/方案）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_recovery` (
  `account` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `code` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '验证码（导出时脱敏）',
  `expires` bigint NOT NULL COMMENT '时间戳（毫秒）',
  PRIMARY KEY (`account`),
  CONSTRAINT `fk_hos_portal_recovery_0` FOREIGN KEY (`account`) REFERENCES `hos_portal_account` (`account`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='找回密码验证码';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_report` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `encounter_id` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `department` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `result` text COLLATE utf8mb4_unicode_ci,
  `remark` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `viewed` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `fk_hos_portal_report_0` (`encounter_id`),
  KEY `fk_hos_portal_report_1` (`patient_id`),
  CONSTRAINT `fk_hos_portal_report_0` FOREIGN KEY (`encounter_id`) REFERENCES `hos_encounter` (`id`),
  CONSTRAINT `fk_hos_portal_report_1` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='检验检查报告';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_session` (
  `token` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '会话令牌（导出时脱敏）',
  `account` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `expires` bigint NOT NULL COMMENT '时间戳（毫秒）',
  PRIMARY KEY (`token`),
  KEY `fk_hos_portal_session_0` (`account`),
  CONSTRAINT `fk_hos_portal_session_0` FOREIGN KEY (`account`) REFERENCES `hos_portal_account` (`account`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='登录会话';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_portal_vaccination` (
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `vaccine_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  PRIMARY KEY (`patient_id`,`vaccine_id`),
  CONSTRAINT `fk_hos_portal_vaccination_0` FOREIGN KEY (`patient_id`) REFERENCES `hos_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='疫苗接种记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_prescription` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `encounter_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  `paid_at` bigint DEFAULT NULL COMMENT '时间戳（毫秒）',
  `dispensed_at` bigint DEFAULT NULL COMMENT '时间戳（毫秒）',
  `duplicate_ack` bigint DEFAULT '0',
  `review_note` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '药师审方意见',
  `reviewed_by` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '审核人账号',
  `reviewed_at` bigint DEFAULT NULL COMMENT '审核时间戳',
  PRIMARY KEY (`id`),
  KEY `fk_hos_prescription_0` (`encounter_id`),
  CONSTRAINT `fk_hos_prescription_0` FOREIGN KEY (`encounter_id`) REFERENCES `hos_encounter` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='处方主记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_prescription_item` (
  `prescription_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `drug_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `drug_group` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `quantity` bigint NOT NULL,
  `days` bigint NOT NULL,
  `instructions` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `unit_price` bigint NOT NULL COMMENT '金额（分）',
  PRIMARY KEY (`prescription_id`,`drug_id`),
  UNIQUE KEY `uk_hos_prescription_item_1` (`prescription_id`,`drug_group`),
  KEY `fk_hos_prescription_item_0` (`drug_id`),
  CONSTRAINT `fk_hos_prescription_item_0` FOREIGN KEY (`drug_id`) REFERENCES `hos_drug` (`id`),
  CONSTRAINT `fk_hos_prescription_item_1` FOREIGN KEY (`prescription_id`) REFERENCES `hos_prescription` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='处方药品明细';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_prescription_supply` (
  `prescription_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `marked_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  `refund_requested_at` bigint DEFAULT NULL COMMENT '时间戳（毫秒）',
  PRIMARY KEY (`prescription_id`),
  CONSTRAINT `fk_hos_prescription_supply_0` FOREIGN KEY (`prescription_id`) REFERENCES `hos_prescription` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='处方供应/退费标记';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_purchase_receipt` (
  `request_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `purchase_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`request_id`),
  UNIQUE KEY `uk_hos_purchase_receipt_1` (`purchase_id`),
  CONSTRAINT `fk_hos_purchase_receipt_0` FOREIGN KEY (`purchase_id`) REFERENCES `hos_staff_purchase` (`id`),
  CONSTRAINT `fk_hos_purchase_receipt_1` FOREIGN KEY (`request_id`) REFERENCES `hos_stock_flow` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='采购入库与流水关联';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_schedule` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `shift` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `department` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `doctor` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `capacity` bigint NOT NULL,
  `closed` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_hos_schedule_1` (`day`,`shift`,`doctor`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='医生排班与号源';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_staff_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `staff_role` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `action` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `detail` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `outcome` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ok',
  `reviewed` bigint NOT NULL DEFAULT '0',
  `created_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作人员操作审计';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_staff_permission` (
  `account` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `permission` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `granted_by` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  PRIMARY KEY (`account`,`permission`),
  CONSTRAINT `fk_hos_staff_permission_0` FOREIGN KEY (`account`) REFERENCES `hos_portal_account` (`account`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作人员权限';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_staff_permission_request` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `account` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `permission` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `reason` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  `decided_at` bigint DEFAULT NULL COMMENT '时间戳（毫秒）',
  `decided_by` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `decision_note` text COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_hos_staff_permission_request_0` (`account`),
  CONSTRAINT `fk_hos_staff_permission_request_0` FOREIGN KEY (`account`) REFERENCES `hos_portal_account` (`account`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='权限申请';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_staff_purchase` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `drug_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `quantity` bigint NOT NULL,
  `supplier` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `note` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `status` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  `created_by` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `received_at` bigint DEFAULT NULL COMMENT '时间戳（毫秒）',
  PRIMARY KEY (`id`),
  KEY `fk_hos_staff_purchase_0` (`drug_id`),
  CONSTRAINT `fk_hos_staff_purchase_0` FOREIGN KEY (`drug_id`) REFERENCES `hos_drug` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='药品采购申请';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_staff_role` (
  `account` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `staff_role` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `department` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `title` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `emp_id` char(10) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci DEFAULT NULL,
  PRIMARY KEY (`account`),
  KEY `idx_staff_emp` (`emp_id`),
  CONSTRAINT `fk_hos_staff_role_0` FOREIGN KEY (`account`) REFERENCES `hos_portal_account` (`account`),
  CONSTRAINT `fk_staff_emp` FOREIGN KEY (`emp_id`) REFERENCES `faculty_mgmt`.`t_employee` (`emp_id`) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作人员角色';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_stock` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `drug_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `batch` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `expiry` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `quantity` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_hos_stock_1` (`drug_id`,`batch`,`expiry`),
  CONSTRAINT `fk_hos_stock_0` FOREIGN KEY (`drug_id`) REFERENCES `hos_drug` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='药品库存批次';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_stock_flow` (
  `id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `stock_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `prescription_id` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `quantity` bigint NOT NULL,
  `created_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  PRIMARY KEY (`id`),
  KEY `fk_hos_stock_flow_0` (`prescription_id`),
  KEY `fk_hos_stock_flow_1` (`stock_id`),
  CONSTRAINT `fk_hos_stock_flow_0` FOREIGN KEY (`prescription_id`) REFERENCES `hos_prescription` (`id`),
  CONSTRAINT `fk_hos_stock_flow_1` FOREIGN KEY (`stock_id`) REFERENCES `hos_stock` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='库存出入库流水';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `hos_vaccination_completion` (
  `patient_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `vaccine_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `day` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '日期 YYYY-MM-DD',
  `completed_at` bigint NOT NULL COMMENT '时间戳（毫秒）',
  `completed_by` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`patient_id`,`vaccine_id`),
  CONSTRAINT `fk_hos_vaccination_completion_0` FOREIGN KEY (`patient_id`, `vaccine_id`) REFERENCES `hos_portal_vaccination` (`patient_id`, `vaccine_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='疫苗接种完成记录';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;
