-- 两个库位于同一个 MySQL 实例时，为七个课堂样例配置统一账号。
-- 先在本次 MySQL 会话中设置 @m13_password_hash 为统一登录使用的 BCrypt 哈希。
INSERT INTO account.account (login_name, password_hash, role_code, business_id, display_name, enabled)
SELECT username, @m13_password_hash,
       CASE role WHEN 'ADMIN' THEN 'M13_ADMIN' ELSE role END,
       business_id, display_name, 1
FROM m13_auth.scaffold_auth_account
WHERE enabled = 1 AND data_source = 'LOCAL_TEST'
  AND username IN ('student-a', 'student-b', 'student-c', 'teacher-a', 'teacher-b', 'teacher-c', 'admin')
ON DUPLICATE KEY UPDATE login_name = account.login_name;
