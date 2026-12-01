-- 目标：第13组云业务库 postgraduate_mgmt；手工执行，不在应用启动时建表。
-- 来源：数据库关系与字段目录“活动逐次事实”、M1系统设计报告3.2.2及3.5.6。
-- 8个业务字段沿用数据字典；unit_id/batch_id为登记时的数据范围快照，时间戳便于查看修改时间。
-- 第一版活动事实表；完整申报、材料和审核表接着执行002-academic-submission.sql。
CREATE TABLE academic_activity_record (
    activity_record_id VARCHAR(32) PRIMARY KEY,
    student_id CHAR(20) NOT NULL,
    activity_title VARCHAR(300) NOT NULL,
    activity_type VARCHAR(40) NOT NULL,
    activity_date DATE NOT NULL,
    participation_role VARCHAR(40) NOT NULL,
    language_code VARCHAR(40),
    record_text TEXT NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_activity_student_date (student_id, activity_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 事务内锁定计数行，生成M105+登记年份+6位流水号；同年同业务共用，允许删除后留号。
CREATE TABLE m1_business_sequence (
    business_code VARCHAR(8) NOT NULL,
    business_year INT NOT NULL,
    current_value INT NOT NULL,
    PRIMARY KEY (business_code, business_year)
) ENGINE=InnoDB;
