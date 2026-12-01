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
