-- Apply to the authorized M4 business schema. Existing data remains in place.
CREATE TABLE IF NOT EXISTS m4_operation_grant (
    actor_id VARCHAR(80) COLLATE utf8mb4_bin NOT NULL,
    unit_id VARCHAR(80) COLLATE utf8mb4_bin NOT NULL,
    batch_code VARCHAR(80) COLLATE utf8mb4_bin NOT NULL,
    operation_code VARCHAR(48) COLLATE utf8mb4_bin NOT NULL,
    PRIMARY KEY (actor_id, unit_id, batch_code, operation_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
