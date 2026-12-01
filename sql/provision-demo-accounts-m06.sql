-- 在演示环境的 MySQL 会话中先设置 @m06_password_hash 为 BCrypt 哈希。
INSERT INTO account.account (login_name, password_hash, role_code, business_id, display_name, enabled) VALUES
    ('U202641903', @m06_password_hash, 'STUDENT', 'U202641903', '许安然', 1),
    ('U202541802', @m06_password_hash, 'STUDENT', 'U202541802', '刘欣然', 1),
    ('U202441925', @m06_password_hash, 'STUDENT', 'U202441925', '罗嘉宁', 1),
    ('U202341504', @m06_password_hash, 'STUDENT', 'U202341504', '赵欣怡', 1),
    ('E202500155', @m06_password_hash, 'TEACHER', 'E202500155', '骆允棠', 1)
ON DUPLICATE KEY UPDATE login_name = account.login_name;
