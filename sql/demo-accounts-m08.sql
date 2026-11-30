-- 08 组（物资管理）演示账号
-- 密码统一：123456
-- 业务数据在 material_mgmt（mat_sys_user / mat_material / mat_stock 等）

INSERT INTO account.account (login_name, password_hash, role_code, business_id, display_name, enabled) VALUES
('T0001','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','DEPT_HEAD','000002','王主任',1),
('T0002','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','PURCHASER','000002','李思滢',1),
('T0003','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STORE_KEEPER','000002','刘志豪',1),
('T0004','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STOCKTAKER','000003','金日勋',1),
('T0005','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','ADMIN','000001','韦森宁',1),
('T0006','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','APPLICANT','000002','张老师',1),
('T0007','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','CHECKER','000002','韦森聍',1)
ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), display_name = VALUES(display_name), enabled = 1;
