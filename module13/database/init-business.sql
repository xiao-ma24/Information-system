-- 仅用于经确认的新建独立数据库；请先选定目标库。不用于旧库升级。
SET NAMES utf8mb4;


-- SOURCE: m1/001-academic-activity.sql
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



-- SOURCE: m1/002-academic-submission.sql
-- 学术活动、期刊论文、会议论文共用申报流程；不会改动原活动事实表。
-- 来源：business-academic-classified.svg；用户2026-11-25指定的导师审核、管理端确认流程。
-- 在云业务库执行001后执行本文件，可重复执行；原记录迁为草稿，不伪造审核结果。
CREATE TABLE IF NOT EXISTS m1_academic_submission (
    submission_id VARCHAR(32) PRIMARY KEY,
    student_id CHAR(20) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    category VARCHAR(40) NOT NULL,
    title VARCHAR(300) NOT NULL,
    content_json TEXT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    recognized_activity BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_submission_student (student_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_academic_material (
    material_id VARCHAR(36) PRIMARY KEY,
    submission_id VARCHAR(32) NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    media_type VARCHAR(80) NOT NULL,
    file_size INT NOT NULL,
    file_content LONGBLOB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_material_submission (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_academic_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_academic_review (
    review_id VARCHAR(36) PRIMARY KEY,
    review_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
    submission_id VARCHAR(32) NOT NULL,
    actor_id VARCHAR(80) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    action_code VARCHAR(40) NOT NULL,
    opinion VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_review_submission (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_academic_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO m1_academic_submission
 (submission_id, student_id, unit_id, batch_id, category, title, content_json, created_at, updated_at)
SELECT a.activity_record_id, a.student_id, a.unit_id, a.batch_id, 'ACTIVITY', a.activity_title,
 JSON_OBJECT('category','ACTIVITY','title',a.activity_title,'occurredOn',DATE_FORMAT(a.activity_date,'%Y-%m-%d'),
 'summary',a.record_text,'activityType',a.activity_type,'participationRole',a.participation_role,
 'languageCode',COALESCE(a.language_code,'UNKNOWN')),
 a.created_at, a.updated_at FROM academic_activity_record a
WHERE NOT EXISTS (SELECT 1 FROM m1_academic_submission s WHERE s.submission_id = a.activity_record_id);



-- SOURCE: m1/003-supervisor-public-profile.sql
-- M1导师公开资料快照；只提供查询，不维护教师档案、招生资格或指导关系。
-- 来源：docs/03-week3-implementation/三端角色权限与业务分工.md，M1及公开信息边界。
-- 在postgraduate_mgmt中经确认后手动执行；不自动运行，不修改其他组表。
CREATE TABLE IF NOT EXISTS m1_supervisor_public_profile (
    teacher_id VARCHAR(80) PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    department VARCHAR(100) NOT NULL,
    major VARCHAR(100) NOT NULL,
    title VARCHAR(40) NOT NULL,
    supervisor_type VARCHAR(40) NOT NULL,
    research_directions VARCHAR(500) NOT NULL,
    email VARCHAR(120) NOT NULL,
    phone VARCHAR(40) NOT NULL,
    office VARCHAR(120) NOT NULL,
    introduction TEXT NOT NULL,
    published BOOLEAN NOT NULL DEFAULT FALSE,
    source VARCHAR(80) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_supervisor_published (published, teacher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m1/005-supervisor-selection.sql
-- 经确认后在postgraduate_mgmt执行。导师选择与申请历史；不改student_mentor共享表。
-- student_mentor的mentor_user_id尚未对接统一身份，不把工号写进该字段。
-- 已有本地课堂指导关系保留；本流程确认的新关系存云库，并供公共指导权限查询复用。
CREATE TABLE IF NOT EXISTS m1_supervisor_selection (
    student_id VARCHAR(80) PRIMARY KEY,
    teacher_id VARCHAR(80),
    confirmed_at TIMESTAMP NULL,
    INDEX idx_selection_teacher (teacher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS m1_supervisor_application (
    application_id VARCHAR(32) PRIMARY KEY,
    student_id VARCHAR(80) NOT NULL,
    student_name VARCHAR(80) NOT NULL,
    department VARCHAR(100) NOT NULL,
    major VARCHAR(100) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    teacher_id VARCHAR(80) NOT NULL,
    teacher_name VARCHAR(80) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    status VARCHAR(16) NOT NULL,
    opinion VARCHAR(1000) NOT NULL DEFAULT '',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP NULL,
    INDEX idx_supervisor_application_teacher (teacher_id, status),
    INDEX idx_supervisor_application_student (student_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m1/006-professional-practice.sql
-- 经人工确认后在 postgraduate_mgmt 执行；不修改共享 practice_record 或已有业务记录。
-- 来源：docs/modules/m1/week1/diagrams/business-practice.svg；M1系统设计报告第2、3.2、3.5节。
-- 用户2026-11-26要求三端联动：学生提交多段实践和报告/证明，导师初审，管理员登记整体考核结论。
CREATE TABLE IF NOT EXISTS m1_business_sequence (
    business_code VARCHAR(8) NOT NULL,
    business_year INT NOT NULL,
    current_value INT NOT NULL,
    PRIMARY KEY (business_code, business_year)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS m1_practice_submission (
    submission_id VARCHAR(32) PRIMARY KEY,
    student_id CHAR(20) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    title VARCHAR(300) NOT NULL,
    content_json MEDIUMTEXT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_practice_student (student_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_practice_material (
    material_id VARCHAR(36) PRIMARY KEY,
    submission_id VARCHAR(32) NOT NULL,
    material_kind VARCHAR(16) NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    media_type VARCHAR(80) NOT NULL,
    file_size INT NOT NULL,
    file_content LONGBLOB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_practice_material (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_practice_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_practice_review (
    review_id VARCHAR(36) PRIMARY KEY,
    review_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
    submission_id VARCHAR(32) NOT NULL,
    actor_id VARCHAR(80) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    action_code VARCHAR(40) NOT NULL,
    opinion VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_practice_review (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_practice_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m1/007-research-assessment.sql
-- 经人工确认后在 postgraduate_mgmt 执行；不修改共享表和已有业务。
-- 来源：business-research.svg；M1系统设计报告 BP03/BP04、2.3、4.3、5节。
-- 两阶段各自保存材料、导师意见及培养单位结论；M103开题、M104中期。
CREATE TABLE IF NOT EXISTS m1_business_sequence (
    business_code VARCHAR(8) NOT NULL,
    business_year INT NOT NULL,
    current_value INT NOT NULL,
    PRIMARY KEY (business_code, business_year)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS m1_assessment_submission (
    submission_id VARCHAR(32) PRIMARY KEY,
    stage VARCHAR(16) NOT NULL,
    student_id CHAR(20) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    title VARCHAR(300) NOT NULL,
    content_json MEDIUMTEXT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    assessed_on DATE NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_assessment_student (stage, student_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_assessment_material (
    material_id VARCHAR(36) PRIMARY KEY,
    submission_id VARCHAR(32) NOT NULL,
    material_kind VARCHAR(16) NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    media_type VARCHAR(80) NOT NULL,
    file_size INT NOT NULL,
    file_content LONGBLOB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_assessment_material (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_assessment_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_assessment_review (
    review_id VARCHAR(36) PRIMARY KEY,
    review_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
    submission_id VARCHAR(32) NOT NULL,
    actor_id VARCHAR(80) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    action_code VARCHAR(40) NOT NULL,
    opinion VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_assessment_review (submission_id),
    FOREIGN KEY (submission_id) REFERENCES m1_assessment_submission(submission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m1/008-assessment-review-details.sql
-- 人工确认后，在已执行007脚本的 postgraduate_mgmt 中仅执行一次。
-- 新增可空审查明细，不更改已有申报、材料和办理意见。旧历史明细为空。
-- 来源：研究生手册印刷页11、37—38、119—120、136、149—152、325（PDF页码各加8）。
-- 逐项清单是依据手册整理的课堂实施项，并非学校统一评分表。
ALTER TABLE m1_assessment_review ADD COLUMN details_json MEDIUMTEXT NULL;



-- SOURCE: m1/009-training-plans.sql
-- 用户2026-11-28授权：仅M1独立表；不改共享课程、学籍、选课或成绩表。
-- business-mainline.svg；M1系统设计报告§4.2、§5.4；手册印刷16页第12/14条、33页课程设置。
CREATE TABLE IF NOT EXISTS m1_training_scheme (
    scheme_id VARCHAR(32) PRIMARY KEY,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    major VARCHAR(100) NOT NULL,
    degree_level VARCHAR(20) NOT NULL,
    degree_type VARCHAR(20) NOT NULL,
    version_label VARCHAR(40) NOT NULL,
    content_json LONGTEXT NOT NULL,
    created_by VARCHAR(80) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_training_scheme_version (unit_id,batch_id,major,degree_level,degree_type,version_label)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_plan_student_context (
    student_id VARCHAR(80) PRIMARY KEY,
    degree_level VARCHAR(20),
    degree_type VARCHAR(20),
    verified_by VARCHAR(80),
    verified_at TIMESTAMP NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_personal_training_plan (
    plan_id VARCHAR(32) PRIMARY KEY,
    student_id VARCHAR(80) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    teacher_id VARCHAR(80) NOT NULL,
    scheme_id VARCHAR(32) NOT NULL,
    version_no INT NOT NULL,
    revision INT NOT NULL DEFAULT 0,
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    content_json LONGTEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_personal_plan_version (student_id,version_no),
    INDEX idx_personal_plan_student (student_id,status),
    FOREIGN KEY (scheme_id) REFERENCES m1_training_scheme(scheme_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_plan_history (
    history_id VARCHAR(36) PRIMARY KEY,
    history_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
    plan_id VARCHAR(32) NOT NULL,
    actor_id VARCHAR(80) NOT NULL,
    actor_role VARCHAR(20) NOT NULL,
    action_code VARCHAR(30) NOT NULL,
    opinion VARCHAR(2000) NOT NULL,
    content_json LONGTEXT NOT NULL,
    revision INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (plan_id) REFERENCES m1_personal_training_plan(plan_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_business_sequence (
    business_code VARCHAR(8) NOT NULL,
    business_year INT NOT NULL,
    current_value INT NOT NULL,
    PRIMARY KEY (business_code,business_year)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m1/011-training-progress.sql
-- 用户授权的M1增量；来源business-progress、dfd-progress及M1系统设计报告§4.4。
-- 独立保存核对快照和补正，不改成绩、计划、考核原始事实。可重复执行。
CREATE TABLE IF NOT EXISTS m1_progress_rule (
 rule_id VARCHAR(36) PRIMARY KEY, scheme_id VARCHAR(36) NOT NULL,
 content_json MEDIUMTEXT NOT NULL, created_by VARCHAR(80) NOT NULL,
 rule_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_progress_rule (scheme_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_course_evidence (
 evidence_id VARCHAR(36) PRIMARY KEY, student_id CHAR(20) NOT NULL,
 unit_id VARCHAR(80) NOT NULL, batch_id VARCHAR(80) NOT NULL,
 content_json MEDIUMTEXT NOT NULL, created_by VARCHAR(80) NOT NULL,
 evidence_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_progress_evidence (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_check (
 check_id VARCHAR(32) PRIMARY KEY, student_id CHAR(20) NOT NULL,
 unit_id VARCHAR(80) NOT NULL, batch_id VARCHAR(80) NOT NULL,
 version_no INT NOT NULL, revision INT NOT NULL DEFAULT 0,
 previous_id VARCHAR(32) NULL, status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
 fingerprint VARCHAR(64) NOT NULL, content_json MEDIUMTEXT NOT NULL,
 review_json MEDIUMTEXT NULL, created_by VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_progress_version (student_id,version_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_correction (
 correction_id VARCHAR(36) PRIMARY KEY, check_id VARCHAR(32) NOT NULL,
 item_code VARCHAR(100) NOT NULL, explanation VARCHAR(4000) NOT NULL,
 status VARCHAR(24) NOT NULL DEFAULT 'DRAFT', revision INT NOT NULL DEFAULT 0,
 created_by VARCHAR(80) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (check_id) REFERENCES m1_progress_check(check_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_material (
 material_id VARCHAR(36) PRIMARY KEY, correction_id VARCHAR(36) NOT NULL,
 file_name VARCHAR(180) NOT NULL, media_type VARCHAR(80) NOT NULL,
 file_size INT NOT NULL, file_content LONGBLOB NOT NULL,
 FOREIGN KEY (correction_id) REFERENCES m1_progress_correction(correction_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m1_progress_event (
 event_id VARCHAR(36) PRIMARY KEY, check_id VARCHAR(32) NOT NULL,
 correction_id VARCHAR(36) NULL, actor_id VARCHAR(80) NOT NULL,
 actor_role VARCHAR(20) NOT NULL, action_code VARCHAR(32) NOT NULL,
 opinion VARCHAR(4000) NOT NULL, event_order BIGINT NOT NULL AUTO_INCREMENT UNIQUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (check_id) REFERENCES m1_progress_check(check_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m1/013-supervisor-resume.sql
-- 在 postgraduate_mgmt 执行：导师选择申请简历。保留既有申请文字、结果和指导关系。
CREATE TABLE IF NOT EXISTS m1_supervisor_resume (
    application_id VARCHAR(32) PRIMARY KEY,
    file_name VARCHAR(180) NOT NULL,
    media_type VARCHAR(100) NOT NULL,
    file_size INT NOT NULL,
    file_content LONGBLOB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_supervisor_resume_application FOREIGN KEY (application_id)
        REFERENCES m1_supervisor_application(application_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m1/014-progress-degree-handoff.sql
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



-- SOURCE: m2/001-degree.sql
-- M2 学位管理，MySQL 8.0.16+。在已选业务库中初始化。
-- 来源：统一版字典 G13 第123–142、228–326、453–468行；主键顺序取表归属总索引。
-- 共享申请、审批、学生、账号和附件仅保留引用字段。已有同名表时先核对结构。

CREATE TABLE IF NOT EXISTS `grad_thesis_case` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '阶段申请标识；关联 application.application_id；二期补充',
  `attachment_id` VARCHAR(50) NULL COMMENT '当前论文附件；关联统一附件服务 attachment_id；文件版本由附件服务管理。',
  `case_title` VARCHAR(500) NOT NULL COMMENT '论文题目；论文题目；保留学生提交的题名快照。',
  `stage` VARCHAR(50) NOT NULL COMMENT '业务阶段；业务阶段；使用dictionary_item，dictionary_code=thesis_case.stage；制度码待本校提供，不允许任意文本。送审 修改 答辩 上会 授位；二期补充',
  `student_id` CHAR(20) NOT NULL COMMENT '学生标识；引用第1组 student.student_id（学号）；本组仅维护当前业务记录，不维护学生主档。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；本表唯一标识，后端生成32位UUID；一学生可保留历史阶段记录。',
  PRIMARY KEY (`thesis_id`),
  KEY `ix_ref_1` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文阶段主记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_meeting` (
  `actual_count` INT NULL COMMENT '实到人数；保存实到人数，用于核对票数与有效表决条件。',
  `expected_count` INT NULL COMMENT '应到人数；保存会议应到人数，用于核对实到人数。',
  `meeting_at` DATETIME NULL COMMENT '会议时间；保存评定会议举行时间，供会议记录查询。',
  `meeting_id` VARCHAR(50) NOT NULL COMMENT '会议标识；本组生成32位唯一标识。',
  `meeting_notes` TEXT NULL COMMENT '会议情况；记录会议情况、议题和需留档的审议事项。',
  `meeting_session_no` VARCHAR(200) NULL COMMENT '会议届次；记录会议届次，供会议检索和决定文件核对。',
  PRIMARY KEY (`meeting_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学位评定会议表';

CREATE TABLE IF NOT EXISTS `grad_defense_record` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '答辩申请；关联 application.application_id；二期补充',
  `assessment_score` DECIMAL(5,2) NULL COMMENT '答辩成绩；保存委员会给出的答辩成绩，供结论登记和材料审核。',
  `defense_at` DATETIME NULL COMMENT '答辩时间；答辩时间；二期补充',
  `defense_id` VARCHAR(50) NOT NULL COMMENT '答辩标识；本表唯一标识，后端生成32位UUID；二期补充',
  `minutes_attachment_id` VARCHAR(50) NULL COMMENT '答辩纪要附件；关联统一附件服务 attachment_id；答辩纪要文件由附件服务管理。',
  `modification_opinion` TEXT NOT NULL COMMENT '答辩修改意见；保存委员会的修改要求，答辩结论要求修改时提供给学生。',
  `registered_at` DATETIME NOT NULL COMMENT '登记时间；服务器记录实际发生时间。',
  `registered_by` VARCHAR(50) NOT NULL COMMENT '登记人员；引用统一身份服务 user_id；不重复建立人员主档。',
  `result` VARCHAR(500) NULL COMMENT '答辩结论；答辩结论；结论码值待本校确认。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；关联 thesis_case.thesis_id；答辩针对当前论文阶段记录。',
  `venue` VARCHAR(255) NOT NULL COMMENT '答辩地点；保存本场答辩地点，随答辩安排通知学生和委员。',
  PRIMARY KEY (`defense_id`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文答辩记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_intake` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '送审申请标识；引用 application.application_id。 联合唯一：application_id+round_no。',
  `batch_code` VARCHAR(200) NOT NULL COMMENT '送审批次；学位办受理时确定送审批次，按批次汇总已受理论文和送审名单。',
  `decision` VARCHAR(50) NOT NULL COMMENT '受理结果；记录学位办的受理、退回或暂缓决定，对应 m2_intake.decision。',
  `handled_at` DATETIME NULL COMMENT '办理时间；由服务端记录受理操作时间，供排序及回执展示。',
  `handled_by` VARCHAR(50) NOT NULL COMMENT '办理人员；从登录身份记录受理经办人，供按批次查询及追溯。',
  `intake_id` VARCHAR(50) NOT NULL COMMENT '送审受理标识；本组生成32位唯一标识。',
  `round_no` INT NOT NULL COMMENT '受理轮次；同一 application_id+round_no 仅一条受理记录。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。',
  PRIMARY KEY (`intake_id`),
  UNIQUE KEY `uq_1` (`application_id`, `round_no`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文送审受理表';

CREATE TABLE IF NOT EXISTS `grad_m2_predefense` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '前置申请标识；引用 application.application_id。',
  `attachment_id` VARCHAR(50) NULL COMMENT '预答辩附件；关联预答辩结论及相关文档，对应 m2_predefense.attachment_id。',
  `conclusion` VARCHAR(255) NOT NULL COMMENT '预答辩结论；记录博士预答辩结论，决定能否继续办理送审或需要修改复核。',
  `defense_at` DATETIME NULL COMMENT '预答辩时间；记录博士预答辩举行时间，随预答辩结论归档。',
  `opinion` TEXT NULL COMMENT '预答辩意见；记录预答辩评议和修改要求，供学生修改与复核。',
  `predefense_id` VARCHAR(50) NOT NULL COMMENT '预答辩标识；本组生成32位唯一标识。',
  `predefense_score` DECIMAL(5,2) NULL COMMENT '预答辩成绩或评价；记录预答辩评分，随本轮预答辩结论展示。',
  `predefense_venue` VARCHAR(255) NULL COMMENT '预答辩地点；记录预答辩地点，随预答辩安排展示。',
  `recorded_at` DATETIME NULL COMMENT '录入时间；由服务端记录预答辩结论录入时间。',
  `round_no` INT NOT NULL COMMENT '申请轮次；材料复用 application_material，按本申请、本轮次关联；不保存 predefense_materials 集合列。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。',
  PRIMARY KEY (`predefense_id`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='博士预答辩记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_review_summary` (
  `approval_id` VARCHAR(50) NOT NULL COMMENT '汇总办理记录；引用 approval_record.approval_id；后续处理意见、经办人及时间由该记录取得，须属于本论文的当前汇总节点。',
  `review_round` INT NOT NULL COMMENT '评阅轮次；同一 thesis_id+review_round 仅一条汇总处理记录。',
  `route` VARCHAR(50) NOT NULL COMMENT '评阅汇总结果；记录同轮评阅汇总的去向，供后续办理判断进入下一环节、论文修改或复评。',
  `summary_id` VARCHAR(50) NOT NULL COMMENT '评阅汇总标识；本组生成32位唯一标识。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。 联合唯一：thesis_id+review_round。',
  PRIMARY KEY (`summary_id`),
  UNIQUE KEY `uq_1` (`thesis_id`, `review_round`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文评阅轮次汇总表';

CREATE TABLE IF NOT EXISTS `grad_m2_revision` (
  `advisor_approval_id` VARCHAR(50) NULL COMMENT '本轮导师处理记录；引用 approval_record.approval_id；须属于本申请、本轮导师节点。逐项回应核对意见复用该记录。',
  `application_id` VARCHAR(50) NOT NULL COMMENT '修改申请标识；引用 application.application_id；原 revision_application_id 统一用本字段。首次正式提交前的草稿复核仍走原申请。 联合唯一：application_id+round_no。',
  `feedback` TEXT NULL COMMENT '总体修改反馈；记录学生对修改内容的说明，与当次修改稿一同提交。',
  `new_attachment_id` VARCHAR(50) NOT NULL COMMENT '修改稿固定版本附件；保存本轮修改稿的固定附件版本标识；替代原 revised_version_id，不再重复保存同一附件标识。',
  `original_attachment_id` VARCHAR(50) NOT NULL COMMENT '原论文版本标识；引用本轮对照的正式提交材料或上一轮正式修改稿。',
  `revision_id` VARCHAR(50) NOT NULL COMMENT '修改记录标识；本组生成32位唯一标识。',
  `revision_reason` TEXT NULL COMMENT '修改理由；记录学生修改原因，供导师和办理人员核对原意见及修改范围。',
  `round_no` INT NOT NULL COMMENT '修改申请轮次；application_id+round_no 联合唯一；退回重提重新取得本轮导师意见。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。 联合唯一：thesis_id+version_no。',
  `verification_approval_id` VARCHAR(50) NULL COMMENT '本轮核验处理记录；引用 approval_record.approval_id；须属于本申请、本轮核验节点。处理决定、意见及人员时间均读取该记录；通过前核对同轮导师同意。',
  `version_no` VARCHAR(40) NOT NULL COMMENT '正式修改版本号；同一 thesis_id+version_no 联合唯一；仅正式提交后记录。',
  PRIMARY KEY (`revision_id`),
  UNIQUE KEY `uq_1` (`application_id`, `round_no`),
  UNIQUE KEY `uq_2` (`thesis_id`, `version_no`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文正式修改记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_thesis_submission` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '业务申请标识；引用 application.application_id。',
  `attachment_id` VARCHAR(50) NOT NULL COMMENT '本轮论文附件；引用附件服务的固定版本；本轮申请材料通过 application_material 按申请及轮次关联。',
  `round_no` INT NOT NULL COMMENT '提交轮次；application_id+round_no 联合唯一；退回重提新增轮次，不覆盖旧材料。',
  `submitted_at` DATETIME NOT NULL COMMENT '本轮提交时间；服务器记录实际发生时间。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；引用 thesis_case.thesis_id。',
  `thesis_type_code` VARCHAR(100) NOT NULL COMMENT '论文类型；学生选择论文类型，系统按代码保存到正式答辩申请快照。',
  `title_en` VARCHAR(500) NULL COMMENT '英文题目；记录论文英文题名，随送审或答辩申请材料快照保存，供审核人查看。',
  `topic_source_code` VARCHAR(100) NOT NULL COMMENT '选题来源；学生选择论文选题来源，审核时读取提交轮次的记录。',
  PRIMARY KEY (`application_id`, `round_no`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文申请轮次快照表';

CREATE TABLE IF NOT EXISTS `grad_thesis_review` (
  `conclusion_attachment_id` VARCHAR(50) NULL COMMENT '评阅结论附件；关联专家提交的正式评阅结论附件，供评阅归档与授权查看。',
  `expert_group_code` VARCHAR(100) NULL COMMENT '专家分组代码；记录该专家本轮任务所属分组；不把专家名单存成集合列。',
  `expert_user_id` VARCHAR(50) NOT NULL COMMENT '专家用户标识；关联统一身份服务 user_id；外部专家账号由统一身份服务受控管理。',
  `opinion` TEXT NULL COMMENT '评阅意见；评阅意见；二期补充',
  `result` VARCHAR(500) NULL COMMENT '评阅结论；分配任务时可空；专家提交评阅意见时填写。结论码按本轮评阅规则选择。',
  `review_id` VARCHAR(50) NOT NULL COMMENT '评阅任务及意见标识；分配专家时生成；原 task_id 复用本字段。提交意见沿用同一标识。',
  `review_round` INT NOT NULL COMMENT '评阅轮次；评阅轮次；唯一约束：thesis_id+expert_user_id+review_round。',
  `reviewed_at` DATETIME NULL COMMENT '评阅时间；评阅完成时间。',
  `thesis_id` VARCHAR(50) NOT NULL COMMENT '论文标识；关联 thesis_case.thesis_id；同一论文按专家和评阅轮次保留历史。',
  `total_score` DECIMAL(5,2) NULL COMMENT '总评分；记录专家对该论文的总评分，供评阅结果汇总。',
  PRIMARY KEY (`review_id`),
  UNIQUE KEY `uq_1` (`thesis_id`, `expert_user_id`, `review_round`),
  FOREIGN KEY (`thesis_id`) REFERENCES `grad_thesis_case` (`thesis_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文评阅意见表';

CREATE TABLE IF NOT EXISTS `grad_m2_defense_committee` (
  `committee_user_id` VARCHAR(50) NOT NULL COMMENT '委员用户标识；引用统一身份服务 user_id；不重复建立人员主档。',
  `defense_id` VARCHAR(50) NOT NULL COMMENT '答辩标识；引用 defense_record.defense_id。',
  `duty_code` VARCHAR(100) NULL COMMENT '委员身份或职务；记录委员在该场答辩中的职务代码。',
  PRIMARY KEY (`defense_id`, `committee_user_id`),
  FOREIGN KEY (`defense_id`) REFERENCES `grad_defense_record` (`defense_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='答辩委员关联表';

CREATE TABLE IF NOT EXISTS `grad_m2_degree_candidate` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '学位评定申请标识；引用 application.application_id。',
  `assessment_batch_code` VARCHAR(200) NULL COMMENT '评定批次；按批次组织学位评定候选材料和上会名单。',
  `candidate_id` VARCHAR(50) NOT NULL COMMENT '候选事项标识；本组生成32位唯一标识。',
  `candidate_review_result` VARCHAR(50) NULL COMMENT '审核结果；记录候选材料审核结果，决定列入上会名单、补充材料或暂缓。',
  `college_approval_id` VARCHAR(50) NULL COMMENT '学院审核记录；引用 approval_record.approval_id；学院审核意见取该记录，须与候选事项的申请及轮次一致。',
  `defense_id` VARCHAR(50) NOT NULL COMMENT '答辩依据标识；引用 defense_record.defense_id。',
  `degree_category_code` VARCHAR(100) NULL COMMENT '学位类别；引用本次办理的学位类别，供评定、授予及报盘核对。',
  `material_attachment_id` VARCHAR(50) NULL COMMENT '评定材料附件；引用附件服务的固定材料版本；材料须属于本学生本轮评定申请，上会时不得被后续上传覆盖。',
  `round_no` INT NOT NULL COMMENT '申请轮次；',
  `student_id` CHAR(20) NOT NULL COMMENT '学生标识；引用第1组 student.student_id（学号）。 联合唯一：student_id+assessment_batch_code。',
  PRIMARY KEY (`candidate_id`),
  UNIQUE KEY `uq_1` (`student_id`, `assessment_batch_code`),
  KEY `ix_ref_1` (`student_id`),
  FOREIGN KEY (`defense_id`) REFERENCES `grad_defense_record` (`defense_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学位评定候选事项表';

CREATE TABLE IF NOT EXISTS `grad_m2_predefense_expert` (
  `predefense_expert_user_id` VARCHAR(50) NOT NULL COMMENT '专家用户标识；引用统一身份服务 user_id；不重复建立人员主档。',
  `predefense_id` VARCHAR(50) NOT NULL COMMENT '预答辩标识；引用 m2_predefense.predefense_id。',
  PRIMARY KEY (`predefense_id`, `predefense_expert_user_id`),
  FOREIGN KEY (`predefense_id`) REFERENCES `grad_m2_predefense` (`predefense_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='预答辩专家关联表';

CREATE TABLE IF NOT EXISTS `grad_m2_thesis_keyword` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '业务申请标识；与 round_no 共同引用 m2_thesis_submission(application_id,round_no)。 联合唯一：application_id+round_no+keyword。',
  `keyword` VARCHAR(200) NOT NULL COMMENT '关键词；一行一个关键词；同一申请轮次内去重，不新增 keywords 集合列。',
  `keyword_no` INT NOT NULL COMMENT '关键词序号；',
  `round_no` INT NOT NULL COMMENT '提交轮次；',
  PRIMARY KEY (`application_id`, `round_no`, `keyword_no`),
  UNIQUE KEY `uq_1` (`application_id`, `round_no`, `keyword`),
  FOREIGN KEY (`application_id`, `round_no`) REFERENCES `grad_m2_thesis_submission` (`application_id`, `round_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文申请关键词表';

CREATE TABLE IF NOT EXISTS `grad_m2_review_item` (
  `item_code` VARCHAR(100) NOT NULL COMMENT '评阅项目代码；与 review_id 联合唯一；评分范围按本轮量表核验。',
  `item_id` VARCHAR(50) NOT NULL COMMENT '评阅分项标识；本组生成32位唯一标识。',
  `opinion` TEXT NULL COMMENT '分项意见；记录专家对单个评价项目的意见，对应 m2_review_item.opinion。',
  `review_id` VARCHAR(50) NOT NULL COMMENT '评阅标识；引用 thesis_review.review_id。 联合唯一：review_id+item_code。',
  `score` DECIMAL(5,2) NULL COMMENT '分项评分；记录单个评价项目的评分，保存前按本轮评分规则校验。',
  PRIMARY KEY (`item_id`),
  UNIQUE KEY `uq_1` (`review_id`, `item_code`),
  FOREIGN KEY (`review_id`) REFERENCES `grad_thesis_review` (`review_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文评阅分项表';

CREATE TABLE IF NOT EXISTS `grad_m2_meeting_vote` (
  `abstain_count` INT NOT NULL COMMENT '弃权票数；记录该生弃权票数，与同意、反对票一并校验。',
  `against_count` INT NOT NULL COMMENT '反对票数；记录该生反对票数，供审议结果核对。',
  `agree_count` INT NOT NULL COMMENT '同意票数；与反对票、弃权票合计不得超过所关联会议的 actual_count。',
  `candidate_id` VARCHAR(50) NOT NULL COMMENT '候选事项标识；引用 m2_degree_candidate.candidate_id；学生及材料由候选事项取得。同场会议同一学生仅一条表决记录。',
  `decision` VARCHAR(50) NOT NULL COMMENT '会议评定结论；记录会议对该候选事项作出的结论；票数不能直接替代有效会议决定，授位登记引用本记录。',
  `meeting_id` VARCHAR(50) NOT NULL COMMENT '会议标识；引用 m2_meeting.meeting_id。 联合唯一：meeting_id+candidate_id。',
  `vote_id` VARCHAR(50) NOT NULL COMMENT '表决记录标识；本组生成32位唯一标识。',
  PRIMARY KEY (`vote_id`),
  UNIQUE KEY `uq_1` (`meeting_id`, `candidate_id`),
  FOREIGN KEY (`candidate_id`) REFERENCES `grad_m2_degree_candidate` (`candidate_id`),
  FOREIGN KEY (`meeting_id`) REFERENCES `grad_m2_meeting` (`meeting_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='会议学生表决记录表';

CREATE TABLE IF NOT EXISTS `grad_m2_revision_response` (
  `change_location` TEXT NOT NULL COMMENT '修改位置；记录修改稿页码、章节或段落。',
  `defense_id` VARCHAR(50) NULL COMMENT '原答辩意见标识；回应答辩修改要求时填写；与另外三个来源标识四选一。',
  `item_id` VARCHAR(50) NULL COMMENT '原评阅分项标识；逐项回应分项意见时填写；与 review_id、defense_id、predefense_id 四选一。',
  `predefense_id` VARCHAR(50) NULL COMMENT '原预答辩意见标识；回应预答辩修改要求时填写；与另外三个来源标识四选一。不再使用来源不明的 source_opinion_id。',
  `response_id` VARCHAR(50) NOT NULL COMMENT '逐项回应标识；本组生成32位唯一标识。',
  `response_text` TEXT NOT NULL COMMENT '逐项回应内容；记录针对该条原意见的修改说明。',
  `review_id` VARCHAR(50) NULL COMMENT '原评阅意见标识；与 item_id、defense_id、predefense_id 四选一；原意见必须属于本次修改的同一论文。',
  `revision_id` VARCHAR(50) NOT NULL COMMENT '修改记录标识；引用 m2_revision.revision_id。',
  `source_opinion_locator` TEXT NOT NULL COMMENT '原意见位置；标明所引用记录内的意见序号或段落。',
  PRIMARY KEY (`response_id`),
  FOREIGN KEY (`defense_id`) REFERENCES `grad_defense_record` (`defense_id`),
  FOREIGN KEY (`item_id`) REFERENCES `grad_m2_review_item` (`item_id`),
  FOREIGN KEY (`predefense_id`) REFERENCES `grad_m2_predefense` (`predefense_id`),
  FOREIGN KEY (`review_id`) REFERENCES `grad_thesis_review` (`review_id`),
  FOREIGN KEY (`revision_id`) REFERENCES `grad_m2_revision` (`revision_id`),
  CHECK ((review_id IS NOT NULL) + (item_id IS NOT NULL) + (defense_id IS NOT NULL) + (predefense_id IS NOT NULL) = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='论文修改逐项回应表';

CREATE TABLE IF NOT EXISTS `grad_degree_decision` (
  `decided_at` DATETIME NOT NULL COMMENT '决定时间；决定时间；二期补充',
  `decision` VARCHAR(50) NOT NULL COMMENT '授位结论；授位结论；二期补充',
  `defense_id` VARCHAR(50) NOT NULL COMMENT '答辩标识；关联 defense_record.defense_id；二期补充',
  `degree_decision_id` VARCHAR(50) NOT NULL COMMENT '授位结论标识；本表唯一标识，后端生成32位UUID；二期补充',
  `document_attachment_id` VARCHAR(50) NOT NULL COMMENT '决定文件附件；关联统一附件服务 attachment_id；授位决定文件由附件服务管理。',
  `registered_at` DATETIME NOT NULL COMMENT '登记时间；实际录入时间；正式决定时间仍使用 decided_at，二者不互相替代。',
  `registered_by` VARCHAR(50) NOT NULL COMMENT '登记人员；引用统一身份服务 user_id；不重复建立人员主档。',
  `student_id` CHAR(20) NOT NULL COMMENT '学生标识；引用第1组 student.student_id（学号）；本组仅维护当前业务记录，不维护学生主档。',
  `vote_id` VARCHAR(50) NULL COMMENT '采用的会议表决记录；引用 m2_meeting_vote.vote_id；须与本表学生及答辩记录属于同一候选事项。',
  PRIMARY KEY (`degree_decision_id`),
  KEY `ix_ref_1` (`student_id`),
  FOREIGN KEY (`defense_id`) REFERENCES `grad_defense_record` (`defense_id`),
  FOREIGN KEY (`vote_id`) REFERENCES `grad_m2_meeting_vote` (`vote_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学位授予结论表';

CREATE TABLE IF NOT EXISTS `grad_m2_reporting` (
  `application_id` VARCHAR(50) NOT NULL COMMENT '报盘流程申请标识；引用 application.application_id。 联合唯一：application_id。',
  `degree_decision_id` VARCHAR(50) NOT NULL COMMENT '授位结论标识；引用 degree_decision.degree_decision_id；同一授予决定一份报盘记录。学生及学位类别通过该决定的关联依据取得。 联合唯一：degree_decision_id。',
  `payload` JSON NULL COMMENT '报盘填报信息；保存报盘草稿的业务载荷；正式提交时复制至本轮提交快照，不复制学生、成绩等权威主档。',
  `report_id` VARCHAR(50) NOT NULL COMMENT '报盘申请标识；本组生成32位唯一标识。',
  `saved_at` DATETIME NULL COMMENT '保存时间；记录报盘草稿最后一次保存时间，供学生继续编辑。',
  PRIMARY KEY (`report_id`),
  UNIQUE KEY `uq_1` (`application_id`),
  UNIQUE KEY `uq_2` (`degree_decision_id`),
  FOREIGN KEY (`degree_decision_id`) REFERENCES `grad_degree_decision` (`degree_decision_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学位报盘草稿表';

CREATE TABLE IF NOT EXISTS `grad_m2_reporting_submission` (
  `confirmation_approval_id` VARCHAR(50) NULL COMMENT '本轮确认处理记录；引用 approval_record.approval_id；须为该报盘申请同轮确认节点。确认结果、意见、人员及时间均从该记录读取。',
  `report_id` VARCHAR(50) NOT NULL COMMENT '报盘申请标识；引用 m2_reporting.report_id。',
  `round_no` INT NOT NULL COMMENT '报盘提交轮次；',
  `submitted_at` DATETIME NOT NULL COMMENT '本轮提交时间；服务器记录实际发生时间。',
  `submitted_snapshot` JSON NOT NULL COMMENT '提交信息快照；固化本轮报盘载荷和采用的权威数据；退回后重提新增轮次，原快照保留。',
  PRIMARY KEY (`report_id`, `round_no`),
  FOREIGN KEY (`report_id`) REFERENCES `grad_m2_reporting` (`report_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报盘提交版本表';



-- SOURCE: m2/002-workflow.sql
-- M2 本地办理轨迹，供共享审批接口接通前使用。
CREATE TABLE IF NOT EXISTS grad_m2_action (
  action_id VARCHAR(50) PRIMARY KEY,
  thesis_id VARCHAR(50) NOT NULL,
  action_code VARCHAR(50) NOT NULL,
  stage_after VARCHAR(50) NOT NULL,
  operator_id VARCHAR(50) NOT NULL,
  opinion TEXT NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY ix_case_time (thesis_id, created_at),
  FOREIGN KEY (thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;



-- SOURCE: m2/003-current-thesis.sql
-- 一个学号对应一份毕业论文。旧课堂数据保留原始记录，只指定学生端入口。
CREATE TABLE IF NOT EXISTS grad_m2_student_thesis (
    student_id CHAR(20) PRIMARY KEY,
    thesis_id VARCHAR(50) NOT NULL UNIQUE,
    FOREIGN KEY (thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO grad_m2_student_thesis(student_id, thesis_id)
SELECT ranked.student_id, ranked.thesis_id FROM (
    SELECT c.student_id,c.thesis_id,ROW_NUMBER() OVER (
        PARTITION BY c.student_id
        ORDER BY (c.stage IN ('不授予','答辩未通过','已确认')),
                 (SELECT MAX(a.created_at) FROM grad_m2_action a WHERE a.thesis_id=c.thesis_id) DESC,c.thesis_id
    ) AS preference
    FROM grad_thesis_case c
) ranked
WHERE ranked.preference=1
ON DUPLICATE KEY UPDATE student_id=grad_m2_student_thesis.student_id;



-- SOURCE: m2/004-submission-files.sql
CREATE TABLE IF NOT EXISTS grad_m2_submission_file (
    file_id VARCHAR(50) PRIMARY KEY,
    thesis_id VARCHAR(50) NOT NULL,
    purpose VARCHAR(30) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    media_type VARCHAR(100) NOT NULL,
    size_bytes INT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    submitted_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    submitted_by VARCHAR(80) NOT NULL,
    file_content MEDIUMBLOB NOT NULL,
    KEY ix_file_case (thesis_id, submitted_at),
    FOREIGN KEY (thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;



-- SOURCE: m2/005-application-form.sql
-- 为每次申请保存当时的中文题目、事项和补充材料；英文题目、类型、来源及关键词复用 001 中的轮次表。
CREATE TABLE IF NOT EXISTS grad_m2_form_header (
    application_id VARCHAR(50) NOT NULL,
    round_no INT NOT NULL,
    form_kind VARCHAR(30) NOT NULL,
    filed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    title_zh VARCHAR(500) NOT NULL,
    degree_level VARCHAR(10),
    supplement_id VARCHAR(50),
    PRIMARY KEY(application_id,round_no),
    FOREIGN KEY(application_id,round_no) REFERENCES grad_m2_thesis_submission(application_id,round_no),
    FOREIGN KEY(supplement_id) REFERENCES grad_m2_submission_file(file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS grad_m2_form_draft (
    student_id CHAR(20) NOT NULL,
    scope_key VARCHAR(150) NOT NULL,
    form_data JSON NOT NULL,
    saved_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY(student_id,scope_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;



-- SOURCE: m2/006-workflow-materials.sql
-- 依据第一周分析报告 §2.2.1、§2.2.4，按正式申请轮次和修改轮次归档。
CREATE TABLE IF NOT EXISTS grad_m2_recommendation (
    application_id VARCHAR(50) NOT NULL,
    round_no INT NOT NULL,
    batch_code VARCHAR(200) NOT NULL,
    recommended_by VARCHAR(80) NOT NULL,
    opinion TEXT NOT NULL,
    recommended_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (application_id, round_no),
    FOREIGN KEY (application_id, round_no) REFERENCES grad_m2_thesis_submission(application_id, round_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS grad_m2_revision_feedback_file (
    revision_id VARCHAR(50) PRIMARY KEY,
    file_id VARCHAR(50) NOT NULL UNIQUE,
    FOREIGN KEY (revision_id) REFERENCES grad_m2_revision(revision_id),
    FOREIGN KEY (file_id) REFERENCES grad_m2_submission_file(file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;



-- SOURCE: m2/007-degree-audit.sql
CREATE TABLE IF NOT EXISTS grad_m2_qualification (
  thesis_id VARCHAR(50) PRIMARY KEY,
  training_evidence VARCHAR(500) NOT NULL,
  credit_evidence VARCHAR(500) NOT NULL,
  checked_by VARCHAR(80) NOT NULL,
  checked_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  FOREIGN KEY(thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS grad_m2_meeting_batch (
  batch_code VARCHAR(200) NOT NULL,
  session_no VARCHAR(200) NOT NULL,
  meeting_id VARCHAR(50) NOT NULL UNIQUE,
  PRIMARY KEY(batch_code,session_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS grad_m2_award_date (
  degree_decision_id VARCHAR(50) PRIMARY KEY,
  award_date DATE NOT NULL,
  FOREIGN KEY(degree_decision_id) REFERENCES grad_degree_decision(degree_decision_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS grad_m2_expert_check (
  thesis_id VARCHAR(50) NOT NULL,
  review_round INT NOT NULL,
  evidence VARCHAR(1000) NOT NULL,
  checked_by VARCHAR(80) NOT NULL,
  PRIMARY KEY(thesis_id,review_round),
  FOREIGN KEY(thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;



-- SOURCE: m2/008-application-attachments.sql
-- 保留原申请轮次的 supplement_id；新申请按件关联到提交快照。
CREATE TABLE IF NOT EXISTS grad_m2_application_attachment (
    application_id VARCHAR(50) NOT NULL,
    round_no INT NOT NULL,
    position_no INT NOT NULL,
    file_id VARCHAR(50) NOT NULL UNIQUE,
    PRIMARY KEY (application_id, round_no, position_no),
    FOREIGN KEY (application_id, round_no) REFERENCES grad_m2_form_header(application_id, round_no),
    FOREIGN KEY (file_id) REFERENCES grad_m2_submission_file(file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;



-- SOURCE: m2/009-master-assessment.sql
-- 课程演示规则：已核实层次的硕士以论文和评阅结果上会，博士及已有答辩记录沿用答辩依据。
ALTER TABLE grad_m2_degree_candidate MODIFY defense_id VARCHAR(50) NULL;
ALTER TABLE grad_degree_decision MODIFY defense_id VARCHAR(50) NULL;

CREATE TABLE IF NOT EXISTS grad_m2_master_assessment (
  candidate_id VARCHAR(50) PRIMARY KEY,
  thesis_id VARCHAR(50) NOT NULL UNIQUE,
  FOREIGN KEY (candidate_id) REFERENCES grad_m2_degree_candidate(candidate_id),
  FOREIGN KEY (thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW grad_m2_candidate_case AS
SELECT c.*, COALESCE(d.thesis_id,m.thesis_id) AS thesis_id
FROM grad_m2_degree_candidate c
LEFT JOIN grad_defense_record d USING(defense_id)
LEFT JOIN grad_m2_master_assessment m USING(candidate_id);

CREATE OR REPLACE SQL SECURITY INVOKER VIEW grad_m2_decision_case AS
SELECT g.*, COALESCE(d.thesis_id,m.thesis_id) AS thesis_id
FROM grad_degree_decision g
LEFT JOIN grad_defense_record d USING(defense_id)
LEFT JOIN grad_m2_meeting_vote v ON v.vote_id=g.vote_id
LEFT JOIN grad_m2_master_assessment m ON m.candidate_id=v.candidate_id;

-- 只衔接已完成评阅、尚未安排答辩的在办硕士；已召开的会议和已归档结果保留原轨迹。
START TRANSACTION;
INSERT INTO grad_m2_action(action_id,thesis_id,action_code,stage_after,operator_id,opinion)
SELECT REPLACE(UUID(),'-',''), t.thesis_id,'MASTER_ROUTE_009','待上会','M2-MIGRATION','按课程演示规则转入学位评定'
FROM grad_thesis_case t WHERE t.stage IN ('待申请答辩','导师审核答辩','答辩资格审核')
  AND EXISTS (SELECT 1 FROM grad_m2_action a WHERE a.thesis_id=t.thesis_id AND a.action_code='MASTER_OK')
  AND NOT EXISTS (SELECT 1 FROM grad_defense_record d WHERE d.thesis_id=t.thesis_id);
UPDATE grad_thesis_case t JOIN grad_m2_action a ON a.thesis_id=t.thesis_id AND a.action_code='MASTER_ROUTE_009'
SET t.stage='待上会' WHERE t.stage IN ('待申请答辩','导师审核答辩','答辩资格审核');
COMMIT;



-- SOURCE: m3/001-m3-business.sql
-- M3 implementation only. Target: postgraduate_mgmt. Explicit execution, never automatic startup DDL.
-- Sources: M3系统设计报告 §§1,3,4; 三端角色权限与业务分工 §3 M3.
-- Module workflow records, not external student/award/payment master data. No existing tables altered.
CREATE TABLE IF NOT EXISTS m3_application (
 id VARCHAR(36) PRIMARY KEY, student_id VARCHAR(80) NOT NULL, unit_id VARCHAR(80) NOT NULL,
 batch_id VARCHAR(80) NOT NULL, category VARCHAR(20) NOT NULL, project VARCHAR(40) NOT NULL,
 period VARCHAR(80) NOT NULL, rule_ref VARCHAR(300) NOT NULL, statement TEXT NOT NULL,
 status VARCHAR(32) NOT NULL DEFAULT 'DRAFT', result_ref VARCHAR(300),
 test_data BOOLEAN NOT NULL DEFAULT FALSE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(student_id, project, period), CHECK (category IN ('SCHOLARSHIP','HONOR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_material (
 id VARCHAR(36) PRIMARY KEY, application_id VARCHAR(36) NOT NULL, file_name VARCHAR(180) NOT NULL,
 media_type VARCHAR(80) NOT NULL, file_size INT NOT NULL, file_content MEDIUMBLOB NOT NULL,
 active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(application_id) REFERENCES m3_application(id), CHECK (file_size > 0 AND file_size <= 5242880)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_review (
 sequence_no BIGINT AUTO_INCREMENT PRIMARY KEY, id VARCHAR(36) NOT NULL UNIQUE,
 application_id VARCHAR(36) NOT NULL, actor_id VARCHAR(80) NOT NULL, actor_role VARCHAR(16) NOT NULL,
 action VARCHAR(40) NOT NULL, opinion VARCHAR(2000) NOT NULL, evidence_ref VARCHAR(300) NOT NULL,
 snapshot_json TEXT NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(application_id,id), FOREIGN KEY(application_id) REFERENCES m3_application(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_publicity (
 id VARCHAR(36) PRIMARY KEY, period VARCHAR(80) NOT NULL, stage VARCHAR(16) NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, required_days INT NOT NULL,
 calendar_ref VARCHAR(300) NOT NULL, notice_ref VARCHAR(300) NOT NULL,
 calendar_json TEXT NOT NULL, closed BOOLEAN NOT NULL DEFAULT FALSE,
 closure_ref VARCHAR(300), actor_id VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CHECK(ends_on >= starts_on), CHECK(required_days >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_publicity_member (
 publicity_id VARCHAR(36) NOT NULL, application_id VARCHAR(36) NOT NULL, review_id VARCHAR(36) NOT NULL,
 PRIMARY KEY(publicity_id,application_id), FOREIGN KEY(publicity_id) REFERENCES m3_publicity(id),
 FOREIGN KEY(application_id,review_id) REFERENCES m3_review(application_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_handover (
 id VARCHAR(36) PRIMARY KEY, resource_type VARCHAR(20) NOT NULL,
 recipient VARCHAR(200) NOT NULL, channel VARCHAR(100) NOT NULL, evidence_ref VARCHAR(300) NOT NULL,
 actor_id VARCHAR(80) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_handover_member (
 handover_id VARCHAR(36) NOT NULL, resource_id VARCHAR(36) NOT NULL, basis_ref VARCHAR(300) NOT NULL,
 amount DECIMAL(12,2), PRIMARY KEY(handover_id,resource_id),
 FOREIGN KEY(handover_id) REFERENCES m3_handover(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_grant (
 id VARCHAR(36) PRIMARY KEY, student_id VARCHAR(80) NOT NULL, unit_id VARCHAR(80) NOT NULL,
 batch_id VARCHAR(80) NOT NULL, period VARCHAR(80) NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, amount DECIMAL(12,2),
 eligibility VARCHAR(20) NOT NULL, evidence_ref VARCHAR(300) NOT NULL, reason VARCHAR(2000) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', revision INT NOT NULL DEFAULT 1,
 test_data BOOLEAN NOT NULL DEFAULT FALSE, updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(student_id,period), CHECK(ends_on >= starts_on), CHECK(amount IS NULL OR amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_grant_change (
 sequence_no BIGINT AUTO_INCREMENT PRIMARY KEY, grant_id VARCHAR(36) NOT NULL,
 revision INT NOT NULL, snapshot_json TEXT NOT NULL, actor_id VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(grant_id,revision), FOREIGN KEY(grant_id) REFERENCES m3_grant(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_job (
 id VARCHAR(36) PRIMARY KEY, kind VARCHAR(16) NOT NULL, title VARCHAR(160) NOT NULL,
 owner_id VARCHAR(80) NOT NULL, unit_id VARCHAR(80) NOT NULL, batch_id VARCHAR(80) NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, capacity INT NOT NULL,
 requirements VARCHAR(2000) NOT NULL, source_ref VARCHAR(300) NOT NULL,
 open BOOLEAN NOT NULL DEFAULT TRUE, test_data BOOLEAN NOT NULL DEFAULT FALSE,
 CHECK(ends_on >= starts_on), CHECK(capacity > 0), CHECK(kind IN ('TEACHING','ADMIN','RESEARCH'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_appointment (
 id VARCHAR(36) PRIMARY KEY, job_id VARCHAR(36) NOT NULL,
 student_id VARCHAR(80) NOT NULL, unit_id VARCHAR(80) NOT NULL, batch_id VARCHAR(80) NOT NULL,
 attempt_no INT NOT NULL DEFAULT 1,
 statement VARCHAR(2000) NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'APPLIED',
 decision_opinion VARCHAR(2000), decision_ref VARCHAR(300), decision_actor VARCHAR(80),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT uq_m3_appointment_attempt UNIQUE(job_id,student_id,attempt_no),
 CHECK(attempt_no > 0), FOREIGN KEY(job_id) REFERENCES m3_job(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_assessment (
 id VARCHAR(36) PRIMARY KEY, appointment_id VARCHAR(36) NOT NULL, period VARCHAR(80) NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, passed BOOLEAN NOT NULL,
 opinion VARCHAR(2000) NOT NULL, evidence_ref VARCHAR(300) NOT NULL, actor_id VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(appointment_id,period), FOREIGN KEY(appointment_id) REFERENCES m3_appointment(id),
 CHECK(ends_on >= starts_on)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_allowance (
 id VARCHAR(36) PRIMARY KEY, assessment_id VARCHAR(36) NOT NULL UNIQUE,
 amount DECIMAL(12,2) NOT NULL, evidence_ref VARCHAR(300) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED', actor_id VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(assessment_id) REFERENCES m3_assessment(id), CHECK(amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_other_program (
 id VARCHAR(36) PRIMARY KEY, title VARCHAR(160) NOT NULL, unit_id VARCHAR(80) NOT NULL,
 batch_id VARCHAR(80) NOT NULL, period VARCHAR(80) NOT NULL, requirements VARCHAR(2000) NOT NULL,
 missing_rules VARCHAR(2000) NOT NULL, source_ref VARCHAR(300) NOT NULL,
 test_data BOOLEAN NOT NULL DEFAULT FALSE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS m3_other_result (
 id VARCHAR(36) PRIMARY KEY, program_id VARCHAR(36) NOT NULL, student_id VARCHAR(80) NOT NULL,
 result VARCHAR(2000) NOT NULL, source_ref VARCHAR(300) NOT NULL,
 test_data BOOLEAN NOT NULL DEFAULT FALSE, UNIQUE(program_id,student_id),
 FOREIGN KEY(program_id) REFERENCES m3_other_program(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- Payment is a source receipt reference, never generated by handover or allowance confirmation.
CREATE TABLE IF NOT EXISTS m3_payment_reference (
 id VARCHAR(36) PRIMARY KEY, resource_type VARCHAR(20) NOT NULL, resource_id VARCHAR(36) NOT NULL,
 basis_ref VARCHAR(300) NOT NULL, receipt_ref VARCHAR(300) NOT NULL UNIQUE, amount DECIMAL(12,2) NOT NULL,
 paid_on DATE NOT NULL, source_ref VARCHAR(300) NOT NULL, actor_id VARCHAR(80) NOT NULL,
 test_data BOOLEAN NOT NULL DEFAULT FALSE, CHECK(amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m4/001-master-first-retest.sql
-- M4 D02-D06 subset. Run in the selected MySQL business schema.
-- Source: docs/02-week2-design/database/system-er-review.sql (review model).
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS tutor_qualification (
    qualification_id BIGINT NOT NULL,
    tutor_id VARCHAR(32) NOT NULL,
    academic_title VARCHAR(16) NOT NULL,
    admission_year SMALLINT NOT NULL,
    training_unit_code VARCHAR(32) NOT NULL,
    major_code VARCHAR(32) NOT NULL,
    research_direction_code VARCHAR(32),
    education_level VARCHAR(16) NOT NULL,
    degree_type VARCHAR(16) NOT NULL,
    study_mode VARCHAR(16) NOT NULL,
    qualification_status VARCHAR(16) NOT NULL,
    post_grade INT NOT NULL,
    source_qualification_no VARCHAR(64) NOT NULL,
    source_version VARCHAR(32) NOT NULL,
    PRIMARY KEY (qualification_id),
    UNIQUE (source_qualification_no, source_version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS admission_catalog_entry (
    catalog_entry_id BIGINT NOT NULL,
    entry_code VARCHAR(64) NOT NULL,
    version_no INT NOT NULL,
    admission_year SMALLINT NOT NULL,
    training_unit_code VARCHAR(32) NOT NULL,
    major_code VARCHAR(32) NOT NULL,
    major_name VARCHAR(100) NOT NULL,
    research_direction_code VARCHAR(32),
    research_direction_name VARCHAR(100),
    education_level VARCHAR(16) NOT NULL,
    degree_type VARCHAR(16) NOT NULL,
    study_mode VARCHAR(16) NOT NULL,
    planned_quota INT,
    quota_owner_entry_id BIGINT,
    catalog_status VARCHAR(16) NOT NULL,
    PRIMARY KEY (catalog_entry_id),
    UNIQUE (entry_code, version_no),
    FOREIGN KEY (quota_owner_entry_id) REFERENCES admission_catalog_entry (catalog_entry_id),
    CHECK ((planned_quota IS NOT NULL AND planned_quota >= 0 AND quota_owner_entry_id IS NULL) OR (planned_quota IS NULL AND quota_owner_entry_id IS NOT NULL AND quota_owner_entry_id <> catalog_entry_id)),
    CHECK (version_no IS NULL OR version_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS annual_admission_reference (
    reference_id BIGINT NOT NULL,
    catalog_entry_id BIGINT NOT NULL,
    reference_version INT NOT NULL,
    publication_status VARCHAR(16) NOT NULL,
    published_by VARCHAR(32) NOT NULL,
    published_at DATETIME NOT NULL,
    PRIMARY KEY (reference_id),
    UNIQUE (catalog_entry_id, reference_version),
    FOREIGN KEY (catalog_entry_id) REFERENCES admission_catalog_entry (catalog_entry_id),
    CHECK (reference_version IS NULL OR reference_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS annual_reference_tutor (
    reference_id BIGINT NOT NULL,
    qualification_id BIGINT NOT NULL,
    PRIMARY KEY (reference_id, qualification_id),
    FOREIGN KEY (reference_id) REFERENCES annual_admission_reference (reference_id),
    FOREIGN KEY (qualification_id) REFERENCES tutor_qualification (qualification_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS master_retest_application (
    application_id BIGINT NOT NULL,
    source_system VARCHAR(32) NOT NULL,
    source_application_no VARCHAR(64) NOT NULL,
    admission_year SMALLINT NOT NULL,
    candidate_id VARCHAR(32) NOT NULL,
    selection_category VARCHAR(24) NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    catalog_entry_id BIGINT NOT NULL,
    retest_confirmed_at DATETIME,
    review_status VARCHAR(16) NOT NULL,
    reviewer_id VARCHAR(32),
    reviewed_at DATETIME,
    review_note VARCHAR(255),
    PRIMARY KEY (application_id),
    UNIQUE (admission_year, source_system, selection_category, batch_code, source_application_no),
    FOREIGN KEY (catalog_entry_id) REFERENCES admission_catalog_entry (catalog_entry_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS master_score_record (
    score_record_id BIGINT NOT NULL AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    score_version INT NOT NULL,
    initial_score DECIMAL(8,2),
    initial_score_ref VARCHAR(255),
    retest_score DECIMAL(8,2),
    retest_result VARCHAR(16) NOT NULL,
    verified_by VARCHAR(32),
    verified_at DATETIME,
    PRIMARY KEY (score_record_id),
    UNIQUE (application_id, score_version),
    UNIQUE (application_id, score_record_id),
    FOREIGN KEY (application_id) REFERENCES master_retest_application (application_id),
    CHECK (score_version IS NULL OR score_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m4/003-admission-workflow.sql
-- MySQL implementation of remaining M4 Week 2 relationships.
-- Apply after 001-master-first-retest.sql in the selected business schema.
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS catalog_entry_action (
    catalog_entry_id BIGINT NOT NULL,
    action_no INT NOT NULL,
    action_type VARCHAR(24) NOT NULL,
    actor_id VARCHAR(32) NOT NULL,
    acted_at DATETIME NOT NULL,
    document_ref VARCHAR(255),
    action_note VARCHAR(255),
    PRIMARY KEY (catalog_entry_id, action_no),
    FOREIGN KEY (catalog_entry_id) REFERENCES admission_catalog_entry (catalog_entry_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS master_retest_material (
    application_id BIGINT NOT NULL,
    material_code VARCHAR(32) NOT NULL,
    version_no INT NOT NULL,
    material_type VARCHAR(32) NOT NULL,
    material_ref VARCHAR(255) NOT NULL,
    submitted_at DATETIME NOT NULL,
    check_result VARCHAR(16) NOT NULL,
    PRIMARY KEY (application_id, material_code, version_no),
    FOREIGN KEY (application_id) REFERENCES master_retest_application (application_id),
    CHECK (version_no IS NULL OR version_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS master_score_component (
    score_record_id BIGINT NOT NULL,
    component_type VARCHAR(16) NOT NULL,
    component_code VARCHAR(32) NOT NULL,
    score DECIMAL(8,2),
    max_score DECIMAL(8,2),
    verification_status VARCHAR(16) NOT NULL,
    source_ref VARCHAR(255),
    PRIMARY KEY (score_record_id, component_type, component_code),
    FOREIGN KEY (score_record_id) REFERENCES master_score_record (score_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS admission_rule (
    rule_id BIGINT NOT NULL AUTO_INCREMENT,
    catalog_entry_id BIGINT NOT NULL,
    selection_category VARCHAR(24) NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    version_no INT NOT NULL,
    rule_parameters TEXT NOT NULL,
    rule_document_ref VARCHAR(255) NOT NULL,
    rule_status VARCHAR(16) NOT NULL,
    approved_by VARCHAR(32),
    approved_at DATETIME,
    PRIMARY KEY (rule_id),
    UNIQUE (catalog_entry_id, selection_category, batch_code, version_no),
    FOREIGN KEY (catalog_entry_id) REFERENCES admission_catalog_entry (catalog_entry_id),
    CHECK (version_no IS NULL OR version_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS master_nomination (
    nomination_id BIGINT NOT NULL AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    evaluation_version INT NOT NULL,
    score_record_id BIGINT NOT NULL,
    rule_id BIGINT NOT NULL,
    reference_id BIGINT NOT NULL,
    evaluation_score DECIMAL(10,4),
    ranking_group VARCHAR(64),
    rank_no INT,
    decision VARCHAR(16) NOT NULL,
    decided_by VARCHAR(32) NOT NULL,
    decided_at DATETIME NOT NULL,
    review_result VARCHAR(16) NOT NULL,
    reviewed_at DATETIME,
    publication_ref VARCHAR(255),
    PRIMARY KEY (nomination_id),
    UNIQUE (application_id, evaluation_version),
    FOREIGN KEY (application_id) REFERENCES master_retest_application (application_id),
    FOREIGN KEY (application_id, score_record_id) REFERENCES master_score_record (application_id, score_record_id),
    FOREIGN KEY (rule_id) REFERENCES admission_rule (rule_id),
    FOREIGN KEY (reference_id) REFERENCES annual_admission_reference (reference_id),
    CHECK (evaluation_version IS NULL OR evaluation_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS master_pending_admission_confirmation (
    confirmation_id BIGINT NOT NULL AUTO_INCREMENT,
    nomination_id BIGINT NOT NULL,
    source_system VARCHAR(32) NOT NULL,
    external_notice_no VARCHAR(64) NOT NULL,
    sent_at DATETIME NOT NULL,
    confirm_deadline DATETIME,
    response_status VARCHAR(16) NOT NULL,
    responded_at DATETIME,
    source_ref VARCHAR(255) NOT NULL,
    PRIMARY KEY (confirmation_id),
    UNIQUE (source_system, external_notice_no),
    FOREIGN KEY (nomination_id) REFERENCES master_nomination (nomination_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS doctoral_application (
    application_id BIGINT NOT NULL AUTO_INCREMENT,
    admission_year SMALLINT NOT NULL,
    source_system VARCHAR(32) NOT NULL,
    source_application_no VARCHAR(64) NOT NULL,
    candidate_id VARCHAR(32) NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    catalog_entry_id BIGINT NOT NULL,
    tutor_id VARCHAR(32),
    submitted_at DATETIME NOT NULL,
    PRIMARY KEY (application_id),
    UNIQUE (admission_year, source_system, source_application_no),
    FOREIGN KEY (catalog_entry_id) REFERENCES admission_catalog_entry (catalog_entry_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS doctoral_application_material (
    application_id BIGINT NOT NULL,
    material_batch_version INT NOT NULL,
    material_code VARCHAR(32) NOT NULL,
    material_type VARCHAR(32) NOT NULL,
    material_ref VARCHAR(255) NOT NULL,
    submitted_at DATETIME NOT NULL,
    PRIMARY KEY (application_id, material_batch_version, material_code),
    FOREIGN KEY (application_id) REFERENCES doctoral_application (application_id),
    CHECK (material_batch_version IS NULL OR material_batch_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS doctoral_screening_rule (
    screening_rule_id BIGINT NOT NULL AUTO_INCREMENT,
    catalog_entry_id BIGINT NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    version_no INT NOT NULL,
    minimum_review_score DECIMAL(8,2),
    max_shortlist_count INT,
    additional_conditions TEXT,
    condition_status VARCHAR(16) NOT NULL,
    confirmed_by VARCHAR(32),
    confirmed_at DATETIME,
    source_ref VARCHAR(255),
    PRIMARY KEY (screening_rule_id),
    UNIQUE (catalog_entry_id, batch_code, version_no),
    FOREIGN KEY (catalog_entry_id) REFERENCES admission_catalog_entry (catalog_entry_id),
    CHECK (version_no IS NULL OR version_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS doctoral_material_review (
    review_id BIGINT NOT NULL AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    review_version INT NOT NULL,
    material_batch_version INT NOT NULL,
    material_review_result VARCHAR(16) NOT NULL,
    review_score DECIMAL(8,2),
    reviewed_by VARCHAR(32),
    reviewed_at DATETIME,
    screening_rule_id BIGINT,
    shortlist_status VARCHAR(16) NOT NULL,
    shortlisted_at DATETIME,
    review_note VARCHAR(255),
    PRIMARY KEY (review_id),
    UNIQUE (application_id, review_version),
    FOREIGN KEY (application_id) REFERENCES doctoral_application (application_id),
    FOREIGN KEY (screening_rule_id) REFERENCES doctoral_screening_rule (screening_rule_id),
    CHECK (review_version IS NULL OR review_version > 0),
    CHECK (material_batch_version IS NULL OR material_batch_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS doctoral_assessment (
    assessment_id BIGINT NOT NULL AUTO_INCREMENT,
    review_id BIGINT NOT NULL,
    assessment_version INT NOT NULL,
    exam_batch_code VARCHAR(32) NOT NULL,
    scheme_ref VARCHAR(255) NOT NULL,
    assessment_score DECIMAL(8,2),
    assessment_result VARCHAR(16) NOT NULL,
    verified_by VARCHAR(32),
    verified_at DATETIME,
    PRIMARY KEY (assessment_id),
    UNIQUE (review_id, assessment_version),
    FOREIGN KEY (review_id) REFERENCES doctoral_material_review (review_id),
    CHECK (assessment_version IS NULL OR assessment_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS doctoral_assessment_component (
    assessment_id BIGINT NOT NULL,
    component_code VARCHAR(32) NOT NULL,
    score DECIMAL(8,2),
    max_score DECIMAL(8,2),
    component_result VARCHAR(16),
    PRIMARY KEY (assessment_id, component_code),
    FOREIGN KEY (assessment_id) REFERENCES doctoral_assessment (assessment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS doctoral_nomination (
    nomination_id BIGINT NOT NULL AUTO_INCREMENT,
    assessment_id BIGINT NOT NULL,
    evaluation_version INT NOT NULL,
    rule_id BIGINT NOT NULL,
    reference_id BIGINT NOT NULL,
    evaluation_score DECIMAL(10,4),
    ranking_group VARCHAR(64),
    rank_no INT,
    decision VARCHAR(16) NOT NULL,
    decided_by VARCHAR(32) NOT NULL,
    decided_at DATETIME NOT NULL,
    review_result VARCHAR(16) NOT NULL,
    reviewed_at DATETIME,
    publication_ref VARCHAR(255),
    PRIMARY KEY (nomination_id),
    UNIQUE (assessment_id, evaluation_version),
    FOREIGN KEY (assessment_id) REFERENCES doctoral_assessment (assessment_id),
    FOREIGN KEY (rule_id) REFERENCES admission_rule (rule_id),
    FOREIGN KEY (reference_id) REFERENCES annual_admission_reference (reference_id),
    CHECK (evaluation_version IS NULL OR evaluation_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS confirmed_admission (
    admission_id BIGINT NOT NULL AUTO_INCREMENT,
    admission_year SMALLINT NOT NULL,
    source_system VARCHAR(32) NOT NULL,
    source_admission_no VARCHAR(64) NOT NULL,
    list_batch_no VARCHAR(64) NOT NULL,
    list_version INT NOT NULL,
    master_nomination_id BIGINT,
    doctoral_nomination_id BIGINT,
    confirmation_id BIGINT,
    candidate_name VARCHAR(100) NOT NULL,
    admitted_tutor_id VARCHAR(32),
    admission_notice_no VARCHAR(64),
    confirmation_status VARCHAR(16) NOT NULL,
    confirmed_at DATETIME NOT NULL,
    source_ref VARCHAR(255) NOT NULL,
    PRIMARY KEY (admission_id),
    UNIQUE (admission_year, source_system, list_batch_no, list_version, source_admission_no),
    FOREIGN KEY (master_nomination_id) REFERENCES master_nomination (nomination_id),
    FOREIGN KEY (doctoral_nomination_id) REFERENCES doctoral_nomination (nomination_id),
    FOREIGN KEY (confirmation_id) REFERENCES master_pending_admission_confirmation (confirmation_id),
    CHECK ((master_nomination_id IS NOT NULL AND doctoral_nomination_id IS NULL) OR (master_nomination_id IS NULL AND doctoral_nomination_id IS NOT NULL)),
    CHECK (list_version IS NULL OR list_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS entry_verification (
    verification_id BIGINT NOT NULL AUTO_INCREMENT,
    admission_id BIGINT NOT NULL,
    verification_version INT NOT NULL,
    arrival_status VARCHAR(16) NOT NULL,
    reported_at DATETIME,
    identity_check_result VARCHAR(16),
    notice_check_result VARCHAR(16),
    preliminary_result VARCHAR(16) NOT NULL,
    check_ref VARCHAR(255),
    reviewer_id VARCHAR(32),
    reviewed_at DATETIME,
    review_note VARCHAR(255),
    PRIMARY KEY (verification_id),
    UNIQUE (admission_id, verification_version),
    FOREIGN KEY (admission_id) REFERENCES confirmed_admission (admission_id),
    CHECK (verification_version IS NULL OR verification_version > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS m4_scope_lock (
    unit_id VARCHAR(32) NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    PRIMARY KEY (unit_id, batch_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS m4_actual_plan (
    plan_id BIGINT NOT NULL AUTO_INCREMENT,
    catalog_entry_id BIGINT NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    plan_group VARCHAR(64) NOT NULL,
    version_no INT NOT NULL,
    capacity INT NOT NULL,
    source_ref VARCHAR(255) NOT NULL,
    PRIMARY KEY (plan_id),
    UNIQUE (catalog_entry_id, batch_code, plan_group, version_no),
    FOREIGN KEY (catalog_entry_id) REFERENCES admission_catalog_entry (catalog_entry_id),
    CHECK (version_no > 0 AND capacity >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS m4_nomination_evidence (
    nomination_level VARCHAR(8) NOT NULL,
    nomination_id BIGINT NOT NULL,
    action_code VARCHAR(32) NOT NULL,
    source_ref VARCHAR(255) NOT NULL,
    actor_id VARCHAR(32) NOT NULL,
    acted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (nomination_level, nomination_id, action_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS m4_nomination_plan (
    nomination_level VARCHAR(8) NOT NULL,
    nomination_id BIGINT NOT NULL,
    plan_id BIGINT NOT NULL,
    PRIMARY KEY (nomination_level, nomination_id),
    FOREIGN KEY (plan_id) REFERENCES m4_actual_plan (plan_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS m4_official_record (
    record_id BIGINT NOT NULL AUTO_INCREMENT,
    unit_id VARCHAR(32) NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    admission_year SMALLINT NOT NULL,
    nomination_level VARCHAR(8) NOT NULL,
    candidate_id VARCHAR(32) NOT NULL,
    source_system VARCHAR(32) NOT NULL,
    source_admission_no VARCHAR(64) NOT NULL,
    current_admission_id BIGINT,
    PRIMARY KEY (record_id),
    UNIQUE (admission_year, nomination_level, candidate_id),
    UNIQUE (admission_year, source_system, source_admission_no),
    FOREIGN KEY (current_admission_id) REFERENCES confirmed_admission (admission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS m4_handoff_batch (
    handoff_id BIGINT NOT NULL AUTO_INCREMENT,
    unit_id VARCHAR(32) NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    output_mode VARCHAR(16) NOT NULL,
    handoff_status VARCHAR(16) NOT NULL,
    created_by VARCHAR(32) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    frozen_at DATETIME,
    downloaded_at DATETIME,
    PRIMARY KEY (handoff_id),
    CHECK (output_mode IN ('FORMAL', 'COURSE_MOCK')),
    CHECK (handoff_status IN ('PREVIEW', 'FROZEN', 'VOID', 'NEEDS_CORRECTION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS m4_handoff_member (
    handoff_id BIGINT NOT NULL,
    record_id BIGINT NOT NULL,
    admission_id BIGINT NOT NULL,
    verification_id BIGINT NOT NULL,
    candidate_name VARCHAR(100) NOT NULL,
    notice_no VARCHAR(64) NOT NULL,
    online_code CHAR(6),
    PRIMARY KEY (handoff_id, record_id),
    FOREIGN KEY (handoff_id) REFERENCES m4_handoff_batch (handoff_id),
    FOREIGN KEY (record_id) REFERENCES m4_official_record (record_id),
    FOREIGN KEY (admission_id) REFERENCES confirmed_admission (admission_id),
    FOREIGN KEY (verification_id) REFERENCES entry_verification (verification_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS m4_handoff_action (
    action_id BIGINT NOT NULL AUTO_INCREMENT,
    handoff_id BIGINT NOT NULL,
    action_code VARCHAR(24) NOT NULL,
    actor_id VARCHAR(32) NOT NULL,
    acted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (action_id),
    FOREIGN KEY (handoff_id) REFERENCES m4_handoff_batch (handoff_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS m4_mock_online_code (
    record_id BIGINT NOT NULL,
    online_code CHAR(6) NOT NULL,
    PRIMARY KEY (record_id),
    UNIQUE (online_code),
    FOREIGN KEY (record_id) REFERENCES m4_official_record (record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS m4_catalog_scope (
    catalog_entry_id BIGINT NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    PRIMARY KEY (catalog_entry_id),
    FOREIGN KEY (catalog_entry_id) REFERENCES admission_catalog_entry (catalog_entry_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS m4_doctoral_track (
    application_id BIGINT NOT NULL,
    plan_group VARCHAR(64) NOT NULL,
    PRIMARY KEY (application_id),
    FOREIGN KEY (application_id) REFERENCES doctoral_application (application_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS m4_artifact_id (
    artifact_id BIGINT NOT NULL AUTO_INCREMENT,
    PRIMARY KEY (artifact_id)
) ENGINE=InnoDB AUTO_INCREMENT=1000000000;

CREATE TABLE IF NOT EXISTS m4_qualification_scope (
    qualification_id BIGINT NOT NULL,
    batch_code VARCHAR(32) NOT NULL,
    source_qualification_no VARCHAR(64) NOT NULL,
    revision_no INT NOT NULL,
    PRIMARY KEY (qualification_id),
    KEY m4_qscope_history (batch_code, source_qualification_no, revision_no),
    FOREIGN KEY (qualification_id) REFERENCES tutor_qualification (qualification_id),
    CHECK (revision_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS m4_master_eligibility_history (
    history_id BIGINT NOT NULL AUTO_INCREMENT,
    application_id BIGINT NOT NULL,
    review_status VARCHAR(16) NOT NULL,
    review_note VARCHAR(255) NOT NULL,
    reviewer_id VARCHAR(32) NOT NULL,
    reviewed_at DATETIME NOT NULL,
    PRIMARY KEY (history_id),
    FOREIGN KEY (application_id) REFERENCES master_retest_application (application_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

CREATE TABLE IF NOT EXISTS m4_doctoral_shortlist_evidence (
    review_id BIGINT NOT NULL,
    source_ref VARCHAR(255) NOT NULL,
    actor_id VARCHAR(32) NOT NULL,
    PRIMARY KEY (review_id),
    FOREIGN KEY (review_id) REFERENCES doctoral_material_review (review_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;



-- SOURCE: m4/005-operation-grants.sql
-- Apply to the authorized M4 business schema. Existing data remains in place.
CREATE TABLE IF NOT EXISTS m4_operation_grant (
    actor_id VARCHAR(80) COLLATE utf8mb4_bin NOT NULL,
    unit_id VARCHAR(80) COLLATE utf8mb4_bin NOT NULL,
    batch_code VARCHAR(80) COLLATE utf8mb4_bin NOT NULL,
    operation_code VARCHAR(48) COLLATE utf8mb4_bin NOT NULL,
    PRIMARY KEY (actor_id, unit_id, batch_code, operation_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m4/007-master-submitted-materials.sql
-- One row per master's retest application and material version. Each document has its own unique number.
-- Apply after 003-admission-workflow.sql in the selected M4 business schema.
CREATE TABLE IF NOT EXISTS m4_master_submitted_material (
    application_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    package_material_code VARCHAR(32) NOT NULL DEFAULT 'ELIGIBILITY',
    retest_application_no VARCHAR(64),
    retest_application_description VARCHAR(255),
    identity_material_no VARCHAR(64),
    identity_material_description VARCHAR(255),
    enrollment_proof_no VARCHAR(64),
    enrollment_proof_description VARCHAR(255),
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (application_id, version_no),
    UNIQUE KEY uq_m4_retest_application_no (retest_application_no),
    UNIQUE KEY uq_m4_identity_material_no (identity_material_no),
    UNIQUE KEY uq_m4_enrollment_proof_no (enrollment_proof_no),
    FOREIGN KEY (application_id, package_material_code, version_no)
        REFERENCES master_retest_material (application_id, material_code, version_no),
    CHECK (package_material_code = 'ELIGIBILITY'),
    CHECK (retest_application_no IS NOT NULL OR identity_material_no IS NOT NULL OR enrollment_proof_no IS NOT NULL),
    CHECK (retest_application_no IS NOT NULL OR retest_application_description IS NULL),
    CHECK (identity_material_no IS NOT NULL OR identity_material_description IS NULL),
    CHECK (enrollment_proof_no IS NOT NULL OR enrollment_proof_description IS NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;



-- SOURCE: m4/008-unified-handoff.sql
-- Run with the M4 application stopped, in the selected business database.
-- Incomplete historical snapshots retain their members and audit history.
START TRANSACTION;

INSERT INTO m4_handoff_action (handoff_id, action_code, actor_id)
SELECT batch.handoff_id, 'FORMAT_UPDATED', 'schema-migration'
FROM m4_handoff_batch AS batch
WHERE batch.handoff_status IN ('PREVIEW', 'FROZEN')
  AND EXISTS (SELECT 1 FROM m4_handoff_member AS member
              WHERE member.handoff_id = batch.handoff_id AND member.online_code IS NULL);

UPDATE m4_handoff_batch AS batch
SET batch.handoff_status = IF(batch.downloaded_at IS NULL, 'VOID', 'NEEDS_CORRECTION')
WHERE batch.handoff_status IN ('PREVIEW', 'FROZEN')
  AND EXISTS (SELECT 1 FROM m4_handoff_member AS member
              WHERE member.handoff_id = batch.handoff_id AND member.online_code IS NULL);

INSERT IGNORE INTO m4_operation_grant (actor_id, unit_id, batch_code, operation_code)
SELECT actor_id, unit_id, batch_code, 'ONLINE_CODE_RECEIVE'
FROM m4_operation_grant
WHERE operation_code = 'MOCK_CODE_RECEIVE';

DELETE FROM m4_operation_grant WHERE operation_code = 'MOCK_CODE_RECEIVE';
COMMIT;

SET @old_mode_check = (
    SELECT tc.constraint_name
    FROM information_schema.table_constraints AS tc
    JOIN information_schema.check_constraints AS cc
      ON cc.constraint_schema = tc.constraint_schema AND cc.constraint_name = tc.constraint_name
    WHERE tc.table_schema = DATABASE() AND tc.table_name = 'm4_handoff_batch'
      AND cc.check_clause LIKE '%output_mode%'
);
SET @handoff_ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'm4_handoff_batch' AND column_name = 'output_mode'
), CONCAT('ALTER TABLE m4_handoff_batch ',
          IF(@old_mode_check IS NULL, '', CONCAT('DROP CHECK `', @old_mode_check, '`, ')),
          'DROP COLUMN output_mode'), 'DO 0');
PREPARE m4_handoff_ddl FROM @handoff_ddl;
EXECUTE m4_handoff_ddl;
DEALLOCATE PREPARE m4_handoff_ddl;

SET @handoff_ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'm4_mock_online_code'
), 'RENAME TABLE m4_mock_online_code TO m4_online_checkin_code', 'DO 0');
PREPARE m4_handoff_ddl FROM @handoff_ddl;
EXECUTE m4_handoff_ddl;
DEALLOCATE PREPARE m4_handoff_ddl;

SET @handoff_ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'm4_online_checkin_code'
      AND constraint_name = 'chk_m4_online_checkin_code'
), 'DO 0', 'ALTER TABLE m4_online_checkin_code ADD CONSTRAINT chk_m4_online_checkin_code CHECK (REGEXP_LIKE(online_code, ''^[A-Z][0-9]{5}$'', ''c''))');
PREPARE m4_handoff_ddl FROM @handoff_ddl;
EXECUTE m4_handoff_ddl;
DEALLOCATE PREPARE m4_handoff_ddl;

DROP TRIGGER IF EXISTS m4_handoff_member_require_code;
DELIMITER //
CREATE TRIGGER m4_handoff_member_require_code
BEFORE INSERT ON m4_handoff_member FOR EACH ROW
BEGIN
    IF NEW.online_code IS NULL OR NOT REGEXP_LIKE(NEW.online_code, '^[A-Z][0-9]{5}$', 'c') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A valid online check-in code is required';
    END IF;
END//
DELIMITER ;



-- SOURCE: m4/009-handoff-admission-major.sql
-- Stop the M4 application before upgrading. Keep previously issued snapshots for audit.
SET @handoff_major_ddl = IF(EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'm4_handoff_member' AND column_name = 'admission_major'
), 'DO 0', 'ALTER TABLE m4_handoff_member ADD COLUMN admission_major VARCHAR(100) AFTER candidate_name');
PREPARE m4_handoff_major_ddl FROM @handoff_major_ddl;
EXECUTE m4_handoff_major_ddl;
DEALLOCATE PREPARE m4_handoff_major_ddl;

START TRANSACTION;

INSERT INTO m4_handoff_action (handoff_id, action_code, actor_id)
SELECT batch.handoff_id, 'MAJOR_FIELD_ADDED', 'schema-migration'
FROM m4_handoff_batch AS batch
WHERE batch.handoff_status IN ('PREVIEW', 'FROZEN')
  AND EXISTS (SELECT 1 FROM m4_handoff_member AS member
              WHERE member.handoff_id = batch.handoff_id AND (member.admission_major IS NULL OR CHAR_LENGTH(TRIM(member.admission_major)) = 0));

UPDATE m4_handoff_batch AS batch
SET batch.handoff_status = IF(batch.downloaded_at IS NULL, 'VOID', 'NEEDS_CORRECTION')
WHERE batch.handoff_status IN ('PREVIEW', 'FROZEN')
  AND EXISTS (SELECT 1 FROM m4_handoff_member AS member
              WHERE member.handoff_id = batch.handoff_id AND (member.admission_major IS NULL OR CHAR_LENGTH(TRIM(member.admission_major)) = 0));

COMMIT;

DROP TRIGGER IF EXISTS m4_handoff_member_require_major;
DELIMITER //
CREATE TRIGGER m4_handoff_member_require_major
BEFORE INSERT ON m4_handoff_member FOR EACH ROW
BEGIN
    IF NEW.admission_major IS NULL OR CHAR_LENGTH(TRIM(NEW.admission_major)) = 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A valid admission major is required';
    END IF;
END//
DELIMITER ;
