-- 课程演示规则：已核实层次的硕士以论文和评阅结果上会，博士及已有答辩记录沿用答辩依据。
ALTER TABLE grad_m2_degree_candidate MODIFY defense_id VARCHAR(50) NULL;
ALTER TABLE grad_degree_decision MODIFY defense_id VARCHAR(50) NULL;

CREATE TABLE IF NOT EXISTS grad_m2_master_assessment (
  candidate_id VARCHAR(50) PRIMARY KEY,
  thesis_id VARCHAR(50) NOT NULL UNIQUE,
  FOREIGN KEY (candidate_id) REFERENCES grad_m2_degree_candidate(candidate_id),
  FOREIGN KEY (thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW grad_m2_candidate_case AS
SELECT c.*, COALESCE(d.thesis_id,m.thesis_id) AS thesis_id
FROM grad_m2_degree_candidate c
LEFT JOIN grad_defense_record d USING(defense_id)
LEFT JOIN grad_m2_master_assessment m USING(candidate_id);

CREATE OR REPLACE SQL SECURITY INVOKER VIEW grad_m2_decision_case AS
SELECT g.*, COALESCE(d.thesis_id,m.thesis_id) AS thesis_id
FROM grad_degree_decision g
LEFT JOIN grad_defense_record d USING(defense_id)
LEFT JOIN grad_m2_meeting_vote v ON v.vote_id=g.vote_id
LEFT JOIN grad_m2_master_assessment m ON m.candidate_id=v.candidate_id;

-- 只衔接已完成评阅、尚未安排答辩的在办硕士；已召开的会议和已归档结果保留原轨迹。
START TRANSACTION;
INSERT INTO grad_m2_action(action_id,thesis_id,action_code,stage_after,operator_id,opinion)
SELECT REPLACE(UUID(),'-',''), t.thesis_id,'MASTER_ROUTE_009','待上会','M2-MIGRATION','按课程演示规则转入学位评定'
FROM grad_thesis_case t WHERE t.stage IN ('待申请答辩','导师审核答辩','答辩资格审核')
  AND EXISTS (SELECT 1 FROM grad_m2_action a WHERE a.thesis_id=t.thesis_id AND a.action_code='MASTER_OK')
  AND NOT EXISTS (SELECT 1 FROM grad_defense_record d WHERE d.thesis_id=t.thesis_id);
UPDATE grad_thesis_case t JOIN grad_m2_action a ON a.thesis_id=t.thesis_id AND a.action_code='MASTER_ROUTE_009'
SET t.stage='待上会' WHERE t.stage IN ('待申请答辩','导师审核答辩','答辩资格审核');
COMMIT;
