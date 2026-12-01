-- 本地账号库执行；只补充审核权限，不重置账号或密码，可重复执行。
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ACADEMIC_ACTIVITY_REVIEW' FROM scaffold_auth_account
WHERE data_source = 'LOCAL_TEST' AND role = 'TEACHER' AND username IN ('teacher-a','teacher-b');
INSERT IGNORE INTO scaffold_auth_permission (user_id, permission)
SELECT user_id, 'ACADEMIC_ACTIVITY_CONFIRM' FROM scaffold_auth_account
WHERE data_source = 'LOCAL_TEST' AND role = 'ADMIN' AND username = 'admin';
