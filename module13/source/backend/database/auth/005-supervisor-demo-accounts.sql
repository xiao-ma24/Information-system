-- 仅在本地m13_auth_local执行：新增未选导师的张宇同学student-c、陈晨老师teacher-c。
-- 虚构课堂密码admin123；不改已有学生、导师或指导关系，不覆盖已有账号。
START TRANSACTION;
INSERT IGNORE INTO scaffold_auth_account
    (user_id, username, password_hash, enabled, role, business_id, display_name, department, major, phone,
     unit_id, batch_id, data_source)
VALUES
    ('local-student-c', 'student-c', '$2a$10$PUAMySCG.pRVjRF.zPiCFuDOyDDw0/k5P9Lanuh7aztpznZn0nz22', TRUE,
     'STUDENT', 'M202441095', '张宇同学', '经济管理学院', '管理科学与工程', '010-5550-1003', 'SEM', '2024', 'LOCAL_TEST'),
    ('local-teacher-c', 'teacher-c', '$2a$10$PUAMySCG.pRVjRF.zPiCFuDOyDDw0/k5P9Lanuh7aztpznZn0nz22', TRUE,
     'TEACHER', 'E202600004', '陈晨老师', '经济管理学院', '管理科学与工程', '010-5550-2003', NULL, NULL, 'LOCAL_TEST');
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'TRAINING_PLAN_READ' FROM scaffold_auth_account
WHERE user_id IN ('local-student-c', 'local-teacher-c') AND data_source = 'LOCAL_TEST';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ACADEMIC_ACTIVITY_READ' FROM scaffold_auth_account
WHERE user_id IN ('local-student-c', 'local-teacher-c') AND data_source = 'LOCAL_TEST';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ACADEMIC_ACTIVITY_WRITE' FROM scaffold_auth_account
WHERE user_id = 'local-student-c' AND data_source = 'LOCAL_TEST';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ACADEMIC_ACTIVITY_REVIEW' FROM scaffold_auth_account
WHERE user_id = 'local-teacher-c' AND data_source = 'LOCAL_TEST';
COMMIT;
