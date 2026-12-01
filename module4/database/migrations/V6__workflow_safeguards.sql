CREATE TABLE t_appointment (
  appointment_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  emp_id CHAR(10) NOT NULL,
  position_name VARCHAR(80) NOT NULL,
  approval_ref VARCHAR(120) NOT NULL,
  valid_from DATE NOT NULL,
  valid_to DATE NOT NULL,
  recorded_by CHAR(10) NOT NULL,
  recorded_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  revoked_at DATETIME(3),
  revoked_by CHAR(10),
  revoke_reason VARCHAR(250),
  FOREIGN KEY (emp_id) REFERENCES t_employee(emp_id),
  FOREIGN KEY (recorded_by) REFERENCES t_user(user_id),
  CHECK (valid_to >= valid_from),
  INDEX ix_appointment_period(emp_id,valid_from,valid_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE t_assess_result ADD quota_org_id CHAR(6),
  ADD INDEX ix_result_quota(assess_year,quota_org_id),
  ADD FOREIGN KEY (quota_org_id) REFERENCES t_org(org_id);

UPDATE t_assess_result r JOIN t_case c ON c.biz_type='ASSESS' AND c.biz_id=CAST(r.result_id AS CHAR)
JOIN (
  WITH RECURSIVE scopes AS (
    SELECT org_id,org_id AS quota_org_id,0 AS depth FROM t_org WHERE parent_id IS NULL
    UNION ALL
    SELECT o.org_id,IF(s.depth=0,o.org_id,s.quota_org_id),s.depth+1
    FROM t_org o JOIN scopes s ON o.parent_id=s.org_id
  ) SELECT org_id,quota_org_id FROM scopes
) s ON s.org_id=c.org_id SET r.quota_org_id=s.quota_org_id;

CREATE TABLE t_assess_quota (
  assess_year CHAR(4) NOT NULL,
  org_id CHAR(6) NOT NULL,
  quota_rate DECIMAL(5,4) NOT NULL,
  roster_size INT NOT NULL DEFAULT 0,
  quota_a INT NOT NULL DEFAULT 0,
  grading_started BOOLEAN NOT NULL DEFAULT FALSE,
  PRIMARY KEY(assess_year,org_id),
  FOREIGN KEY (org_id) REFERENCES t_org(org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Existing archived decisions remain intact; new decisions share the college/year quota.
INSERT INTO t_assess_quota(assess_year,org_id,quota_rate,roster_size,quota_a,grading_started)
SELECT r.assess_year,r.quota_org_id,
  MIN(CAST(JSON_UNQUOTE(JSON_EXTRACT(p.payload,'$.quotaRate')) AS DECIMAL(5,4))),COUNT(*),
  FLOOR(COUNT(*) * MIN(CAST(JSON_UNQUOTE(JSON_EXTRACT(p.payload,'$.quotaRate')) AS DECIMAL(5,4)))),
  MAX(c.status IN ('PROPOSED','APPROVED','PUBLISHED','ARCHIVED','OBJECTED'))
FROM t_assess_result r JOIN t_assess_batch b ON b.batch_id=r.batch_id JOIN t_rule p ON p.rule_id=b.rule_id
JOIN t_case c ON c.biz_type='ASSESS' AND c.biz_id=CAST(r.result_id AS CHAR)
GROUP BY r.assess_year,r.quota_org_id;
