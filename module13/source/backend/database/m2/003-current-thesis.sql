-- 一个学号对应一份毕业论文。旧课堂数据保留原始记录，只指定学生端入口。
CREATE TABLE IF NOT EXISTS grad_m2_student_thesis (
    student_id CHAR(20) PRIMARY KEY,
    thesis_id VARCHAR(50) NOT NULL UNIQUE,
    FOREIGN KEY (thesis_id) REFERENCES grad_thesis_case(thesis_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO grad_m2_student_thesis(student_id, thesis_id)
SELECT ranked.student_id, ranked.thesis_id FROM (
    SELECT c.student_id,c.thesis_id,ROW_NUMBER() OVER (
        PARTITION BY c.student_id
        ORDER BY (c.stage IN ('不授予','答辩未通过','已确认')),
                 (SELECT MAX(a.created_at) FROM grad_m2_action a WHERE a.thesis_id=c.thesis_id) DESC,c.thesis_id
    ) AS preference
    FROM grad_thesis_case c
) ranked
WHERE ranked.preference=1
ON DUPLICATE KEY UPDATE student_id=grad_m2_student_thesis.student_id;
