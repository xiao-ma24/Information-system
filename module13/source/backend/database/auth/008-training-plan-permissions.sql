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
