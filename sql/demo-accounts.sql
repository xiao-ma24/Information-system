INSERT INTO account.account (login_name, password_hash, role_code, business_id, display_name, enabled) VALUES
('U202440001','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STUDENT','U202440001','张晨曦',1),
('U202440002','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STUDENT','U202440002','林思远',1),
('U202440003','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STUDENT','U202440003','陈雨桐',1),
('U202440005','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STUDENT','U202440005','赵子涵',1),
('U202340004','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STUDENT','U202340004','刘浩然',1),
('M202610001','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STUDENT','M202610001','许嘉豪',1),
('M202610002','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STUDENT','M202610002','宋婉清',1),
('T000010001','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','TEACHER','T000010001','王明远',1),
('T000010002','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','TEACHER','T000010002','李晓静',1),
('T000020001','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','TEACHER','T000020001','陈志强',1),
('T0001','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','DEPT_HEAD','000002','王主任',1),
('T0002','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','PURCHASER','000002','李思滢',1),
('T0003','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STORE_KEEPER','000002','刘志豪',1),
('T0004','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STOCKTAKER','000003','金日勋',1),
('T0005','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','ADMIN','000001','韦森宁',1),
('T0006','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','APPLICANT','000002','张老师',1),
('T0007','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','CHECKER','000002','韦森聍',1),
('E202600001','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','林知行',1),
('E202600002','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','沈禾',1),
('E202600003','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','许明川',1),
('E202600004','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','周予安',1),
('E202600009','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','容禾',1),
('E202600010','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','STAFF','','程嘉',1)
ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), role_code = VALUES(role_code), display_name = VALUES(display_name), enabled = 1;

SELECT COUNT(*) restored FROM account.account;
