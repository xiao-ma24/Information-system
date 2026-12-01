-- 仅用于经确认的新建独立数据库；请先选定目标库。不用于旧库升级。
SET NAMES utf8mb4;


-- SOURCE: m1/004-supervisor-public-seed.sql
-- 只补充不存在的记录；已有业务内容不覆盖。
INSERT IGNORE INTO `m1_supervisor_public_profile` (`teacher_id`,`name`,`department`,`major`,`title`,`supervisor_type`,`research_directions`,`email`,`phone`,`office`,`introduction`,`published`,`source`,`updated_at`) VALUES ('E202600001','李华老师','经济管理学院','管理科学与工程','教授','博士生、硕士生导师','信息系统与数字化管理；数据驱动决策','lihua@example.org','010-5550-2001','经管楼501室','围绕企业数字化转型开展研究，关注信息系统建设、业务流程优化与数据驱动决策。指导学生运用系统分析、数据分析和实证研究方法解决管理问题。',1,'CLASSROOM','2026-11-26 14:31:15');
INSERT IGNORE INTO `m1_supervisor_public_profile` (`teacher_id`,`name`,`department`,`major`,`title`,`supervisor_type`,`research_directions`,`email`,`phone`,`office`,`introduction`,`published`,`source`,`updated_at`) VALUES ('E202600003','王芳老师','经济管理学院','管理科学与工程','副教授','硕士生导师','供应链管理；运营优化','wangfang@example.org','010-5550-2002','经管楼506室','主要研究供应链协同、库存管理与运营优化，关注数字技术在生产与服务管理中的应用。指导学生开展数学建模、仿真分析和案例研究。',1,'CLASSROOM','2026-11-26 14:31:15');
INSERT IGNORE INTO `m1_supervisor_public_profile` (`teacher_id`,`name`,`department`,`major`,`title`,`supervisor_type`,`research_directions`,`email`,`phone`,`office`,`introduction`,`published`,`source`,`updated_at`) VALUES ('E202600004','陈晨老师','经济管理学院','管理科学与工程','教授','博士生、硕士生导师','项目管理；风险分析与决策','chenchen@example.org','010-5550-2003','经管楼508室','主要研究复杂项目管理、风险分析与决策方法，关注工程项目中的组织协同和资源配置。指导学生结合实际案例进行定量分析与管理研究。',1,'CLASSROOM','2026-11-26 14:31:15');



-- SOURCE: m1/010-training-plan-demo.sql
-- 只补充不存在的记录；已有业务内容不覆盖。
INSERT IGNORE INTO `m1_training_scheme` (`scheme_id`,`unit_id`,`batch_id`,`major`,`degree_level`,`degree_type`,`version_label`,`content_json`,`created_by`,`created_at`) VALUES ('m1-demo-sem-2024-academic-v1','SEM','2024','管理科学与工程','MASTER','ACADEMIC','2024-v1','{\"title\":\"管理科学与工程硕士培养方案\",\"unitId\":\"SEM\",\"batchId\":\"2024\",\"major\":\"管理科学与工程\",\"degreeLevel\":\"MASTER\",\"degreeType\":\"ACADEMIC\",\"versionLabel\":\"2024-v1\",\"source\":\"\",\"demonstration\":true,\"minimumCredits\":12,\"minimumDegreeCredits\":10,\"maxSemester\":6,\"courses\":[{\"code\":\"DEMO-P01\",\"name\":\"思想政治理论\",\"category\":\"公共课程\",\"credits\":2,\"required\":true,\"degreeCourse\":true},{\"code\":\"DEMO-L01\",\"name\":\"学术英语\",\"category\":\"公共课程\",\"credits\":2,\"required\":true,\"degreeCourse\":true},{\"code\":\"DEMO-B01\",\"name\":\"管理研究方法\",\"category\":\"学科基础\",\"credits\":3,\"required\":true,\"degreeCourse\":true},{\"code\":\"DEMO-B02\",\"name\":\"运筹与决策\",\"category\":\"专业课程\",\"credits\":3,\"required\":true,\"degreeCourse\":true},{\"code\":\"DEMO-E01\",\"name\":\"信息系统专题\",\"category\":\"专业选修\",\"credits\":2,\"required\":false,\"degreeCourse\":false},{\"code\":\"DEMO-E02\",\"name\":\"数据分析专题\",\"category\":\"专业选修\",\"credits\":2,\"required\":false,\"degreeCourse\":false}],\"milestones\":[{\"code\":\"PROPOSAL\",\"name\":\"开题报告\",\"required\":true},{\"code\":\"MIDTERM\",\"name\":\"中期考核\",\"required\":true},{\"code\":\"ACADEMIC\",\"name\":\"学术活动\",\"required\":true}]}','CLASSROOM_DEMO','2026-11-28 12:03:33');
INSERT IGNORE INTO `m1_plan_student_context` (`student_id`,`degree_level`,`degree_type`,`verified_by`,`verified_at`) VALUES ('M202441093','MASTER','ACADEMIC','E202600002','2026-11-28 12:30:57');
INSERT IGNORE INTO `m1_plan_student_context` (`student_id`,`degree_level`,`degree_type`,`verified_by`,`verified_at`) VALUES ('M202441094','MASTER','ACADEMIC','CLASSROOM_DEMO','2026-11-28 12:03:33');
INSERT IGNORE INTO `m1_plan_student_context` (`student_id`,`degree_level`,`degree_type`,`verified_by`,`verified_at`) VALUES ('M202441095','MASTER','ACADEMIC','CLASSROOM_DEMO','2026-11-28 12:03:33');



-- SOURCE: m1/012-training-progress-demo.sql
-- 只补充不存在的记录；已有业务内容不覆盖。
INSERT IGNORE INTO `m1_progress_rule` (`rule_id`,`scheme_id`,`content_json`,`created_by`,`rule_order`,`created_at`) VALUES ('m1-demo-progress-rule-v1','m1-demo-sem-2024-academic-v1','{\"schemeId\":\"m1-demo-sem-2024-academic-v1\",\"source\":\"活动次数要求\",\"minimumActivities\":2,\"minimumForeignActivities\":1,\"demonstration\":true}','CLASSROOM_DEMO',1,'2026-11-28 14:56:19');
INSERT IGNORE INTO `m1_progress_course_evidence` (`evidence_id`,`student_id`,`unit_id`,`batch_id`,`content_json`,`created_by`,`evidence_order`,`created_at`) VALUES ('m1-demo-progress-grades-v1','M202441093','SEM','2024','{\"source\":\"成绩清单-20261128\",\"asOf\":\"2026-11-28\",\"coverage\":\"COMPLETE\",\"demonstration\":true,\"courses\":[{\"code\":\"DEMO-P01\",\"result\":\"PASSED\"},{\"code\":\"DEMO-L01\",\"result\":\"PASSED\"},{\"code\":\"DEMO-B01\",\"result\":\"PASSED\"},{\"code\":\"DEMO-B02\",\"result\":\"FAILED\"},{\"code\":\"DEMO-E01\",\"result\":\"PASSED\"}]}','CLASSROOM_DEMO',1,'2026-11-28 14:56:19');



-- SOURCE: m3/002-m3-test-data.sql
-- Fictional classroom fixtures only; not school standards, actual decisions, awards or payments.
-- Explicit opt-in after 001. Repeat-safe: never updates existing business records.
-- Identities are the existing LOCAL_TEST classroom accounts. No credentials or personal master data.
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-NATIONAL-A','M202441093','SEM','2024','SCHOLARSHIP','NATIONAL','TEST-2026','TEST-M3-NATIONAL-RULE','虚构国奖申请：请补充测试材料后按导师、单位、学校流程办理。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441093' AND project='NATIONAL' AND period='TEST-2026');
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-NATIONAL-B','M202441094','SEM','2024','SCHOLARSHIP','NATIONAL','TEST-2026','TEST-M3-NATIONAL-RULE','虚构第二位学生申请，用于验证本人和导师数据隔离。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441094' AND project='NATIONAL' AND period='TEST-2026');
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-HONOR-EXCELLENT','M202441093','SEM','2024','HONOR','EXCELLENT','TEST-2026','TEST-M3-EXCELLENT-RULE','虚构优秀三好研究生申请，按具体荣誉通知核验。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441093' AND project='EXCELLENT' AND period='TEST-2026');
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-HONOR-MERIT','M202441093','SEM','2024','HONOR','MERIT','TEST-2026','TEST-M3-MERIT-RULE','虚构三好研究生申请，不套用国奖名额或公示天数。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441093' AND project='MERIT' AND period='TEST-2026');
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-HONOR-CADRE','M202441093','SEM','2024','HONOR','CADRE','TEST-2026','TEST-M3-CADRE-RULE','虚构优秀研究生干部申请：专项工作证明为教学测试材料。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441093' AND project='CADRE' AND period='TEST-2026');
INSERT INTO m3_grant (id,student_id,unit_id,batch_id,period,starts_on,ends_on,amount,eligibility,evidence_ref,reason,status,test_data)
SELECT 'M3-TEST-GRANT-A','M202441093','SEM','2024','TEST-2026-11','2026-11-01','2026-11-30',500.00,'ELIGIBLE','TEST-M3-GRANT-AMOUNT','仅供测试的500元金额，不代表学校现行标准；未交接、无付款回执。','CONFIRMED',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_grant WHERE student_id='M202441093' AND period='TEST-2026-11');
INSERT INTO m3_grant (id,student_id,unit_id,batch_id,period,starts_on,ends_on,amount,eligibility,evidence_ref,reason,test_data)
SELECT 'M3-TEST-GRANT-B','M202441094','SEM','2024','TEST-2026-11','2026-11-01','2026-11-30',NULL,'PENDING','TEST-M3-GRANT-PENDING','虚构待核资格，未知金额留空，不允许交接。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_grant WHERE student_id='M202441094' AND period='TEST-2026-11');
INSERT INTO m3_job (id,kind,title,owner_id,unit_id,batch_id,starts_on,ends_on,capacity,requirements,source_ref,test_data)
SELECT 'M3-TEST-JOB-RESEARCH','RESEARCH','教学测试：助研岗位','E202600001','SEM','2024','2026-09-01','2027-08-31',2,'虚构岗位职责：协助整理研究资料。李华负责岗位，不要求申请人是其指导学生。','TEST-M3-RESEARCH-JOB',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_job WHERE id='M3-TEST-JOB-RESEARCH');
INSERT INTO m3_job (id,kind,title,owner_id,unit_id,batch_id,starts_on,ends_on,capacity,requirements,source_ref,test_data)
SELECT 'M3-TEST-JOB-TEACHING','TEACHING','教学测试：助教岗位','E202600001','SEM','2024','2026-09-01','2027-08-31',1,'虚构助教岗位：协助课程资料整理，由李华老师审批申请，管理端登记考评依据。','TEST-M3-TEACHING-JOB',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_job WHERE id='M3-TEST-JOB-TEACHING');
INSERT INTO m3_job (id,kind,title,owner_id,unit_id,batch_id,starts_on,ends_on,capacity,requirements,source_ref,test_data)
SELECT 'M3-TEST-JOB-ADMIN','ADMIN','教学测试：助管岗位','E202600003','SEM','2024','2026-09-01','2027-08-31',1,'虚构助管岗位：协助活动管理，由王芳老师审批申请，津贴标准必须另有实际依据。','TEST-M3-ADMIN-JOB',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_job WHERE id='M3-TEST-JOB-ADMIN');
INSERT INTO m3_appointment (id,job_id,student_id,unit_id,batch_id,statement)
SELECT 'M3-TEST-APPOINTMENT-B','M3-TEST-JOB-RESEARCH','M202441094','SEM','2024','虚构岗位申请：小红申请李华的助研岗位，用于验证按岗位职责授权。'
WHERE EXISTS(SELECT 1 FROM m3_job WHERE id='M3-TEST-JOB-RESEARCH' AND test_data=TRUE)
AND NOT EXISTS(SELECT 1 FROM m3_appointment WHERE job_id='M3-TEST-JOB-RESEARCH' AND student_id='M202441094');
INSERT INTO m3_other_program (id,title,unit_id,batch_id,period,requirements,missing_rules,source_ref,test_data)
SELECT 'M3-TEST-OTHER-PROGRAM','教学测试：专项奖学金','SEM','2024','TEST-2026','虚构专项要求；仅查询来源要求与已有结果。','具体名额、兼得规则及金额标准待核实，不启用国奖评审流程。','TEST-M3-OTHER-NOTICE',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_other_program WHERE id='M3-TEST-OTHER-PROGRAM');
INSERT INTO m3_other_result (id,program_id,student_id,result,source_ref,test_data)
SELECT 'M3-TEST-OTHER-RESULT-A','M3-TEST-OTHER-PROGRAM','M202441093','虚构来源结果，仅用于本人查询测试。','TEST-M3-OTHER-RESULT',TRUE
WHERE EXISTS(SELECT 1 FROM m3_other_program WHERE id='M3-TEST-OTHER-PROGRAM' AND test_data=TRUE)
AND NOT EXISTS(SELECT 1 FROM m3_other_result WHERE program_id='M3-TEST-OTHER-PROGRAM' AND student_id='M202441093');



-- SOURCE: m3/003-m3-test-job-teachers.sql
-- 2026-11-30 用户授权构造虚拟数据：为旧内置测试岗位补齐已有教师。
-- 仅匹配原管理员负责、SEM/2024、test_data=TRUE 的两条 TEST 岗位；可重复执行。
-- 不修改申请状态、审批人、审批意见或已有结果；不覆盖已手工指定的负责老师。
UPDATE m3_job
SET owner_id = CASE id
    WHEN 'M3-TEST-JOB-TEACHING' THEN 'E202600001'
    WHEN 'M3-TEST-JOB-ADMIN' THEN 'E202600003'
END,
requirements = CASE
    WHEN id = 'M3-TEST-JOB-TEACHING'
        AND requirements = '虚构助教岗位：协助课程资料整理，管理员登记实际选聘和考评依据。'
    THEN '虚构助教岗位：协助课程资料整理，由李华老师审批申请，管理端登记考评依据。'
    WHEN id = 'M3-TEST-JOB-ADMIN'
        AND requirements = '虚构助管岗位：协助活动管理，津贴标准必须另有实际依据。'
    THEN '虚构助管岗位：协助活动管理，由王芳老师审批申请，津贴标准必须另有实际依据。'
    ELSE requirements
END
WHERE id IN ('M3-TEST-JOB-TEACHING', 'M3-TEST-JOB-ADMIN')
    AND owner_id = 'E202600002'
    AND unit_id = 'SEM' AND batch_id = '2024' AND test_data = TRUE;



-- SOURCE: m4/002-classroom-master-first.sql
-- Synthetic data for the local M4 business schema only.
-- Run 001-master-first-retest.sql in m13_m4_demo first.
-- 已移除样例中的固定 USE，沿用当前选定库。
SET NAMES utf8mb4;

START TRANSACTION;

INSERT INTO tutor_qualification
    (qualification_id, tutor_id, academic_title, admission_year, training_unit_code, major_code,
     education_level, degree_type, study_mode, qualification_status, post_grade,
     source_qualification_no, source_version)
VALUES
    (74002001, 'M4-MOCK-TUTOR-01', '教授', 2024, 'SEM', 'M4-MOCK-MAJOR',
     'MASTER', 'ACADEMIC', 'FULL_TIME', 'VALID', 1, 'M4-MOCK-QUAL-01', '1')
ON DUPLICATE KEY UPDATE qualification_id = tutor_qualification.qualification_id;

INSERT INTO admission_catalog_entry
    (catalog_entry_id, entry_code, version_no, admission_year, training_unit_code, major_code,
     major_name, education_level, degree_type, study_mode, planned_quota, catalog_status)
VALUES
    (74003001, 'M4-MOCK-CATALOG-01', 1, 2024, 'SEM', 'M4-MOCK-MAJOR',
     '管理科学与工程（模拟）', 'MASTER', 'ACADEMIC', 'FULL_TIME', 2, 'APPROVED')
ON DUPLICATE KEY UPDATE catalog_entry_id = admission_catalog_entry.catalog_entry_id;

INSERT INTO annual_admission_reference
    (reference_id, catalog_entry_id, reference_version, publication_status, published_by, published_at)
VALUES (74004001, 74003001, 1, 'PUBLISHED', 'M4-MOCK-SOURCE', '2024-03-01 09:00:00')
ON DUPLICATE KEY UPDATE reference_id = annual_admission_reference.reference_id;

INSERT INTO annual_reference_tutor (reference_id, qualification_id)
VALUES (74004001, 74002001)
ON DUPLICATE KEY UPDATE qualification_id = annual_reference_tutor.qualification_id;

INSERT INTO master_retest_application
    (application_id, source_system, source_application_no, admission_year, candidate_id,
     selection_category, batch_code, catalog_entry_id, review_status)
VALUES
    (74005001, 'COURSE_MOCK', 'M4-MOCK-APP-01', 2024, 'M4-MOCK-CANDIDATE-01',
     'MASTER_FIRST', '2024', 74003001, 'PENDING'),
    (74005002, 'COURSE_MOCK', 'M4-MOCK-APP-02', 2024, 'M4-MOCK-CANDIDATE-02',
     'MASTER_FIRST', '2024', 74003001, 'PENDING')
ON DUPLICATE KEY UPDATE application_id = master_retest_application.application_id;

COMMIT;



-- SOURCE: m4/004-classroom-admission-workflow.sql
-- Local classroom data. Run after 001, 002 and 003.
-- 已移除样例中的固定 USE，沿用当前选定库。
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO tutor_qualification
    (qualification_id, tutor_id, academic_title, admission_year, training_unit_code, major_code,
     education_level, degree_type, study_mode, qualification_status, post_grade,
     source_qualification_no, source_version)
VALUES (74002002, 'M4-MOCK-TUTOR-02', '教授', 2024, 'SEM', 'M4-MOCK-DOCTOR',
     'DOCTOR', 'ACADEMIC', 'FULL_TIME', 'VALID', 1, 'M4-MOCK-QUAL-02', '1')
ON DUPLICATE KEY UPDATE qualification_id = tutor_qualification.qualification_id;

INSERT INTO m4_qualification_scope (qualification_id, batch_code, source_qualification_no, revision_no)
SELECT qualification_id, '2024', source_qualification_no, 1 FROM tutor_qualification
WHERE qualification_id IN (74002001, 74002002) AND source_version = '1'
ON DUPLICATE KEY UPDATE qualification_id = m4_qualification_scope.qualification_id;

INSERT INTO admission_catalog_entry
    (catalog_entry_id, entry_code, version_no, admission_year, training_unit_code, major_code,
     major_name, education_level, degree_type, study_mode, planned_quota, catalog_status)
VALUES (74003002, 'M4-MOCK-CATALOG-02', 1, 2024, 'SEM', 'M4-MOCK-DOCTOR',
     '管理科学与工程博士（模拟）', 'DOCTOR', 'ACADEMIC', 'FULL_TIME', 3, 'APPROVED')
ON DUPLICATE KEY UPDATE catalog_entry_id = admission_catalog_entry.catalog_entry_id;

INSERT INTO m4_catalog_scope (catalog_entry_id, batch_code)
VALUES (74003001, '2024'), (74003002, '2024')
ON DUPLICATE KEY UPDATE catalog_entry_id = m4_catalog_scope.catalog_entry_id;

INSERT INTO annual_admission_reference
    (reference_id, catalog_entry_id, reference_version, publication_status, published_by, published_at)
VALUES (74004002, 74003002, 1, 'PUBLISHED', 'M4-MOCK-SOURCE', '2024-03-01 09:00:00')
ON DUPLICATE KEY UPDATE reference_id = annual_admission_reference.reference_id;

INSERT INTO annual_reference_tutor (reference_id, qualification_id)
VALUES (74004002, 74002002)
ON DUPLICATE KEY UPDATE qualification_id = annual_reference_tutor.qualification_id;

INSERT INTO master_retest_material (application_id, material_code, version_no, material_type,
    material_ref, submitted_at, check_result)
VALUES
    (74005001, 'ELIGIBILITY', 1, 'AUTHORISED_RETEST_ROSTER', '课程模拟一志愿名单与材料索引 01', '2024-03-10 09:00:00', 'PENDING'),
    (74005002, 'ELIGIBILITY', 1, 'AUTHORISED_RETEST_ROSTER', '课程模拟一志愿名单与材料索引 02', '2024-03-10 09:00:00', 'PENDING')
ON DUPLICATE KEY UPDATE application_id = master_retest_material.application_id;

INSERT INTO m4_actual_plan (catalog_entry_id, batch_code, plan_group, version_no, capacity, source_ref)
VALUES (74003001, '2024', 'MASTER', 1, 3, '课程模拟实际招生计划：硕士三个名额'),
       (74003002, '2024', 'DOCTOR-MOCK-A', 1, 1, '课程模拟实际招生计划：博士 A 组一个名额')
ON DUPLICATE KEY UPDATE plan_id = m4_actual_plan.plan_id;

INSERT INTO admission_rule (catalog_entry_id, selection_category, batch_code, version_no,
    rule_parameters, rule_document_ref, rule_status, approved_by, approved_at)
VALUES
    (74003001, 'MASTER_FIRST', '2024', 1,
    '{"initialWeight":0.50,"maxInitial":500,"maxAssessment":100,"minimumAssessment":60,"tieBreak":"RETEST"}',
    '课程模拟一志愿录取规则', 'APPROVED', 'M4-MOCK-SOURCE', '2024-03-01 09:00:00'),
    (74003001, 'MASTER_TRANSFER', '2024', 1,
    '{"initialWeight":0.50,"maxInitial":500,"maxAssessment":100,"minimumAssessment":60,"tieBreak":"RETEST"}',
    '课程模拟调剂录取规则', 'APPROVED', 'M4-MOCK-SOURCE', '2024-03-01 09:00:00'),
    (74003001, 'MASTER_EXEMPT', '2024', 1,
    '{"initialWeight":0,"maxInitial":null,"maxAssessment":100,"minimumAssessment":60,"tieBreak":"NONE"}',
    '课程模拟推免录取规则', 'APPROVED', 'M4-MOCK-SOURCE', '2024-03-01 09:00:00'),
    (74003002, 'DOCTORAL_GENERAL', '2024', 1,
    '{"initialWeight":0,"maxInitial":null,"maxAssessment":100,"minimumAssessment":60,"tieBreak":"NONE"}',
    '课程模拟博士 A 组录取规则', 'APPROVED', 'M4-MOCK-SOURCE', '2024-03-01 09:00:00')
ON DUPLICATE KEY UPDATE rule_id = admission_rule.rule_id;

INSERT INTO doctoral_screening_rule (catalog_entry_id, batch_code, version_no,
    minimum_review_score, max_shortlist_count, additional_conditions, condition_status,
    confirmed_by, confirmed_at, source_ref)
VALUES (74003002, '2024', 1, 60, 2, '核对模拟博士材料批次后登记是否满足其他条件',
    'CONFIRMED', 'M4-MOCK-SOURCE', '2024-03-01 09:00:00', '课程模拟博士入围条件')
ON DUPLICATE KEY UPDATE screening_rule_id = doctoral_screening_rule.screening_rule_id;

COMMIT;



-- SOURCE: m4/006-classroom-operation-grants.sql
-- Only for the isolated classroom demo with the standard fictitious administrator.
-- 已移除样例中的固定 USE，沿用当前选定库。
INSERT INTO m4_operation_grant (actor_id, unit_id, batch_code, operation_code)
VALUES
    ('local-admin', 'SEM', '2024', 'CATALOG_VIEW'),
    ('local-admin', 'SEM', '2024', 'QUALIFICATION_RECEIVE'),
    ('local-admin', 'SEM', '2024', 'CATALOG_DRAFT'),
    ('local-admin', 'SEM', '2024', 'CATALOG_PRECHECK'),
    ('local-admin', 'SEM', '2024', 'CATALOG_APPROVE'),
    ('local-admin', 'SEM', '2024', 'CATALOG_PUBLISH'),
    ('local-admin', 'SEM', '2024', 'MASTER_VIEW'),
    ('local-admin', 'SEM', '2024', 'MASTER_RECEIVE'),
    ('local-admin', 'SEM', '2024', 'MASTER_REVIEW'),
    ('local-admin', 'SEM', '2024', 'MASTER_SCORE'),
    ('local-admin', 'SEM', '2024', 'DOCTOR_VIEW'),
    ('local-admin', 'SEM', '2024', 'DOCTOR_RECEIVE'),
    ('local-admin', 'SEM', '2024', 'DOCTOR_CONDITION_DRAFT'),
    ('local-admin', 'SEM', '2024', 'DOCTOR_CONDITION_CONFIRM'),
    ('local-admin', 'SEM', '2024', 'DOCTOR_REVIEW'),
    ('local-admin', 'SEM', '2024', 'DOCTOR_SCORE'),
    ('local-admin', 'SEM', '2024', 'RULE_DRAFT'),
    ('local-admin', 'SEM', '2024', 'RULE_APPROVE'),
    ('local-admin', 'SEM', '2024', 'PLAN_RECEIVE'),
    ('local-admin', 'SEM', '2024', 'NOMINATION_RUN'),
    ('local-admin', 'SEM', '2024', 'NOMINATION_PRECHECK'),
    ('local-admin', 'SEM', '2024', 'NOMINATION_REVIEW'),
    ('local-admin', 'SEM', '2024', 'NOMINATION_PUBLISH'),
    ('local-admin', 'SEM', '2024', 'NOMINATION_UPSTREAM'),
    ('local-admin', 'SEM', '2024', 'CONFIRMATION_RECEIVE'),
    ('local-admin', 'SEM', '2024', 'ENTRY_VIEW'),
    ('local-admin', 'SEM', '2024', 'ENTRY_RECEIVE'),
    ('local-admin', 'SEM', '2024', 'ENTRY_ARRIVE'),
    ('local-admin', 'SEM', '2024', 'ENTRY_PRELIMINARY'),
    ('local-admin', 'SEM', '2024', 'ONLINE_CODE_RECEIVE'),
    ('local-admin', 'SEM', '2024', 'HANDOFF_VIEW'),
    ('local-admin', 'SEM', '2024', 'HANDOFF_PREVIEW'),
    ('local-admin', 'SEM', '2024', 'HANDOFF_FREEZE'),
    ('local-admin', 'SEM', '2024', 'HANDOFF_FILE')
ON DUPLICATE KEY UPDATE operation_code = m4_operation_grant.operation_code;
