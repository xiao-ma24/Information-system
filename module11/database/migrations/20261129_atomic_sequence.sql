-- Back up and coordinate a full application upgrade before applying to a shared database.
CREATE TABLE IF NOT EXISTS lib_sequence (
  sequence_key VARCHAR(20) NOT NULL PRIMARY KEY,
  sequence_value BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Daily business number allocation';
