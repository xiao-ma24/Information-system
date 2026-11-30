-- 03 组（选课及成绩）演示账号
-- 密码统一：123456
-- 业务数据在 course_grade_v9（student / teaching_class / sc / score 等）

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
('T000020001','$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu','TEACHER','T000020001','陈志强',1)
ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), display_name = VALUES(display_name), enabled = 1;
