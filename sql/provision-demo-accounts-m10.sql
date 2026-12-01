-- 在校园演示账号库的 MySQL 会话中先设置 @m10_password_hash 为 BCrypt 哈希。
INSERT INTO account.account (login_name, password_hash, role_code, business_id, display_name, enabled) VALUES
    ('E202600168', @m10_password_hash, 'TEACHER', 'E202600168', '岳嘉澄', 1),
    ('E202600195', @m10_password_hash, 'STAFF', 'E202600195', '金亦屿', 1),
    ('E202600850', @m10_password_hash, 'STAFF', 'E202600850', '孙舒瑾', 1),
    ('E202600851', @m10_password_hash, 'STAFF', 'E202600851', '李初弈', 1)
ON DUPLICATE KEY UPDATE login_name = account.login_name;
