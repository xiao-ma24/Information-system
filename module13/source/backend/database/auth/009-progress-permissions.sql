-- 仅向本地课堂账号追加M1核对权限。
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'PROGRESS_READ' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'PROGRESS_CHECK' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='ADMIN';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'PROGRESS_CORRECT' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='STUDENT';
INSERT IGNORE INTO scaffold_auth_permission (user_id,permission)
SELECT user_id,'PROGRESS_GUIDE' FROM scaffold_auth_account WHERE data_source='LOCAL_TEST' AND role='TEACHER';
