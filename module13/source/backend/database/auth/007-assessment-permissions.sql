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
