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
