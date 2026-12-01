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
