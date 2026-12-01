-- 仅在本机 m13_auth_local 执行；先运行001建表。本文件兼容首次导入及旧课堂账号升级。
-- 用户2026-11-25确认：课堂密码统一admin123，五个旧管理员合并为研究生院管理员admin。
-- 只调整列出的虚构LOCAL_TEST账号；不修改云业务库、不清空账号表。
-- 姓名、学号/工号及电话均为课堂虚构资料；SEM代表经济管理学院，2024为演示学生入学批次。
-- 旧库若缺unit_id/batch_id列，先执行003；新库直接001→002。
START TRANSACTION;

DELETE FROM scaffold_auth_permission WHERE user_id IN (
    SELECT user_id FROM scaffold_auth_account WHERE data_source = 'LOCAL_TEST'
      AND user_id IN ('local-admin-training', 'local-admin-training-b', 'local-admin-degree', 'local-admin-awards', 'local-admin-admission'));
DELETE FROM scaffold_auth_scope WHERE user_id IN (
    SELECT user_id FROM scaffold_auth_account WHERE data_source = 'LOCAL_TEST'
      AND user_id IN ('local-admin-training', 'local-admin-training-b', 'local-admin-degree', 'local-admin-awards', 'local-admin-admission'));
DELETE FROM scaffold_auth_account WHERE data_source = 'LOCAL_TEST'
    AND user_id IN ('local-admin-training', 'local-admin-training-b', 'local-admin-degree', 'local-admin-awards', 'local-admin-admission');

-- BCrypt散列对应公开的虚构课堂密码admin123。
INSERT INTO scaffold_auth_account
    (user_id, username, password_hash, enabled, role, business_id, display_name, department, major, phone, data_source)
VALUES
    ('local-student-a', 'student-a', '$2a$10$PUAMySCG.pRVjRF.zPiCFuDOyDDw0/k5P9Lanuh7aztpznZn0nz22', TRUE, 'STUDENT', 'M202441093', '小明同学', '经济管理学院', '管理科学与工程', '010-5550-1001', 'LOCAL_TEST'),
    ('local-student-b', 'student-b', '$2a$10$PUAMySCG.pRVjRF.zPiCFuDOyDDw0/k5P9Lanuh7aztpznZn0nz22', TRUE, 'STUDENT', 'M202441094', '小红同学', '经济管理学院', '管理科学与工程', '010-5550-1002', 'LOCAL_TEST'),
    ('local-teacher-a', 'teacher-a', '$2a$10$PUAMySCG.pRVjRF.zPiCFuDOyDDw0/k5P9Lanuh7aztpznZn0nz22', TRUE, 'TEACHER', 'E202600001', '李华老师', '经济管理学院', '管理科学与工程', '010-5550-2001', 'LOCAL_TEST'),
    ('local-teacher-b', 'teacher-b', '$2a$10$PUAMySCG.pRVjRF.zPiCFuDOyDDw0/k5P9Lanuh7aztpznZn0nz22', TRUE, 'TEACHER', 'E202600003', '王芳老师', '经济管理学院', '管理科学与工程', '010-5550-2002', 'LOCAL_TEST'),
    ('local-admin', 'admin', '$2a$10$PUAMySCG.pRVjRF.zPiCFuDOyDDw0/k5P9Lanuh7aztpznZn0nz22', TRUE, 'ADMIN', 'E202600002', '贾怡管理员', '研究生院', '高等教育管理', '010-5550-3001', 'LOCAL_TEST')
ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), enabled = TRUE,
    business_id = VALUES(business_id), display_name = VALUES(display_name),
    department = VALUES(department), major = VALUES(major), phone = VALUES(phone);

INSERT IGNORE INTO scaffold_auth_permission (user_id, permission) VALUES
    ('local-student-a', 'TRAINING_PLAN_READ'), ('local-student-b', 'TRAINING_PLAN_READ'),
    ('local-teacher-a', 'TRAINING_PLAN_READ'), ('local-teacher-b', 'TRAINING_PLAN_READ'),
    ('local-admin', 'TRAINING_PLAN_READ'), ('local-admin', 'TRAINING_PLAN_PREVIEW');

UPDATE scaffold_auth_account SET unit_id = 'SEM', batch_id = '2024'
WHERE user_id IN ('local-student-a', 'local-student-b') AND data_source = 'LOCAL_TEST';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission) VALUES
    ('local-student-a', 'ACADEMIC_ACTIVITY_READ'), ('local-student-a', 'ACADEMIC_ACTIVITY_WRITE'),
    ('local-student-b', 'ACADEMIC_ACTIVITY_READ'), ('local-student-b', 'ACADEMIC_ACTIVITY_WRITE'),
    ('local-teacher-a', 'ACADEMIC_ACTIVITY_READ'), ('local-teacher-b', 'ACADEMIC_ACTIVITY_READ'),
    ('local-admin', 'ACADEMIC_ACTIVITY_READ');

-- 清理上一版演示范围，保留其他未列出的授权。
DELETE FROM scaffold_auth_scope WHERE user_id = 'local-admin'
    AND unit_id IN ('example-unit-a', 'example-unit-b') AND batch_id = '2026';
INSERT IGNORE INTO scaffold_auth_scope (user_id, module, unit_id, batch_id) VALUES
    ('local-admin', 'M1', 'SEM', '2024'), ('local-admin', 'M2', 'SEM', '2024'),
    ('local-admin', 'M3', 'SEM', '2024'), ('local-admin', 'M4', 'SEM', '2024');

DELETE FROM scaffold_auth_guidance WHERE
    (teacher_id = 'example-teacher-a' AND student_id = 'example-student-a') OR
    (teacher_id = 'example-teacher-b' AND student_id = 'example-student-b');
INSERT IGNORE INTO scaffold_auth_guidance (teacher_id, student_id, active) VALUES
    ('E202600001', 'M202441093', TRUE), ('E202600003', 'M202441094', TRUE);
COMMIT;

-- 新版申报流程的教师/管理员操作权限；已有账号也可单独执行004。
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission) VALUES
    ('local-teacher-a', 'ACADEMIC_ACTIVITY_REVIEW'), ('local-teacher-b', 'ACADEMIC_ACTIVITY_REVIEW'),
    ('local-admin', 'ACADEMIC_ACTIVITY_CONFIRM');
