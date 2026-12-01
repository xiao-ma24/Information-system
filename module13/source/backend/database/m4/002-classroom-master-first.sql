-- Synthetic data for the local M4 business schema only.
-- Run 001-master-first-retest.sql in m13_m4_demo first.
USE m13_m4_demo;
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
