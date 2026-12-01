-- 仅用于经确认的新建独立数据库；请先选定目标库。不用于旧库升级。
SET NAMES utf8mb4;


-- SOURCE: auth/001-account-schema.sql
-- 仅供获授权的本地 MySQL 账号库。先选择已确认的空库再执行。
-- 不创建数据库，不删除/清空已有表，不自动运行；四张表均以 scaffold_auth_ 开头。
CREATE TABLE scaffold_auth_account (
    user_id VARCHAR(80) PRIMARY KEY,
    username VARCHAR(80) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    role VARCHAR(16) NOT NULL,
    business_id VARCHAR(80) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    department VARCHAR(100) NOT NULL,
    major VARCHAR(100),
    phone VARCHAR(40),
    unit_id VARCHAR(80),
    batch_id VARCHAR(80),
    data_source VARCHAR(30) NOT NULL,
    UNIQUE (role, business_id)
) ENGINE=InnoDB;

CREATE TABLE scaffold_auth_permission (
    user_id VARCHAR(80) NOT NULL,
    permission VARCHAR(80) NOT NULL,
    PRIMARY KEY (user_id, permission),
    FOREIGN KEY (user_id) REFERENCES scaffold_auth_account(user_id)
) ENGINE=InnoDB;

CREATE TABLE scaffold_auth_scope (
    user_id VARCHAR(80) NOT NULL,
    module VARCHAR(8) NOT NULL,
    unit_id VARCHAR(80) NOT NULL,
    batch_id VARCHAR(80) NOT NULL,
    PRIMARY KEY (user_id, module, unit_id, batch_id),
    FOREIGN KEY (user_id) REFERENCES scaffold_auth_account(user_id)
) ENGINE=InnoDB;

-- 本阶段仅存虚构验收指导关系；正式学籍/师资来源待对接。
CREATE TABLE scaffold_auth_guidance (
    teacher_id VARCHAR(80) NOT NULL,
    student_id VARCHAR(80) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (teacher_id, student_id)
) ENGINE=InnoDB;



-- SOURCE: auth/002-classroom-accounts.sql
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



-- SOURCE: auth/004-academic-review-permissions.sql
-- 本地账号库执行；只补充审核权限，不重置账号或密码，可重复执行。
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ACADEMIC_ACTIVITY_REVIEW' FROM scaffold_auth_account
WHERE data_source = 'LOCAL_TEST' AND role = 'TEACHER' AND username IN ('teacher-a','teacher-b');
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ACADEMIC_ACTIVITY_CONFIRM' FROM scaffold_auth_account
WHERE data_source = 'LOCAL_TEST' AND role = 'ADMIN' AND username = 'admin';



-- SOURCE: auth/005-supervisor-demo-accounts.sql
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



-- SOURCE: auth/006-practice-permissions.sql
-- 仅本地 m13_auth_local；为现有课堂账号补专业实践权限，不覆盖其他权限和指导关系。
START TRANSACTION;
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'PRACTICE_READ' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'PRACTICE_WRITE' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='STUDENT';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'PRACTICE_REVIEW' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='TEACHER';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'PRACTICE_CONFIRM' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='ADMIN';
COMMIT;



-- SOURCE: auth/007-assessment-permissions.sql
-- 仅本地 m13_auth_local；为现有课堂账号补开题与中期考核权限，不覆盖其他权限和指导关系。
START TRANSACTION;
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ASSESSMENT_READ' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ASSESSMENT_WRITE' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='STUDENT';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ASSESSMENT_REVIEW' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='TEACHER';
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ASSESSMENT_CONFIRM' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='ADMIN';
COMMIT;



-- SOURCE: auth/008-training-plan-permissions.sql
-- 本地课堂账号库：仅增加培养计划权限，不覆盖既有权限。
START TRANSACTION;
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'TRAINING_PLAN_READ' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'TRAINING_PLAN_WRITE' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='ADMIN';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'TRAINING_SCHEME_MANAGE' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='ADMIN';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'TRAINING_PLAN_CONFIRM' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='ADMIN';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'TRAINING_PLAN_REVIEW' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='TEACHER';
COMMIT;



-- SOURCE: auth/009-progress-permissions.sql
-- 仅向本地课堂账号追加M1核对权限。
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'PROGRESS_READ' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'PROGRESS_CHECK' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='ADMIN';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'PROGRESS_CORRECT' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='STUDENT';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'PROGRESS_GUIDE' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='TEACHER';
