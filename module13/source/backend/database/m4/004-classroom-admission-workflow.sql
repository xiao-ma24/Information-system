-- Local classroom data. Run after 001, 002 and 003.
USE m13_m4_demo;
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
