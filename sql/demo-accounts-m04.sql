-- 04 组（师资管理）演示账号
-- 密码统一：123456
-- 业务数据在 faculty_class（t_user / t_employee / t_user_scope 等）

INSERT INTO account.account (login_name, password_hash, role_code, business_id, display_name, enabled) VALUES
('E202600001','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','林知行',1),
('E202600002','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','沈禾',1),
('E202600003','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','许明川',1),
('E202600004','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','周予安',1),
('E202600009','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','容禾',1),
('E202600010','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','程嘉',1)
ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), display_name = VALUES(display_name), enabled = 1;
