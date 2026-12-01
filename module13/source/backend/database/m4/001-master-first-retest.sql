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
