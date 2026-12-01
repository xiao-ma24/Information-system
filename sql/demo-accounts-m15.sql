-- Optional module 15 demonstration identities in the central account database.
-- Password: 123456. Change before any public deployment.
-- Use separate login names so existing module roles are not overwritten.
INSERT INTO account.account (login_name, password_hash, role_code, business_id, display_name, enabled) VALUES
('M15-U202440001', '$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu', 'STUDENT', 'U202440001', '张晨曦', 1),
('M15-I20260001', '$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu', 'STUDENT', 'I20260001', '留学生', 1),
('M15-T000010001', '$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu', 'TEACHER', 'T000010001', '王明远', 1),
('M15-E20180301', '$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu', 'M15_JIAOWU', 'E20180301', '张老师', 1),
('M15-E20170215', '$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu', 'M15_APPROVER', 'E20170215', '赵老师', 1),
('M15-E20190601', '$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu', 'M15_ARCHIVIST', 'E20190601', '陈老师', 1),
('M15-E20200301', '$2a$10$oqAfm1MTbZ5SEWl.aBYSEuiFxilttCpaIStoyIFsyAV365qdsuOzu', 'M15_INTL', 'E20200301', '刘老师', 1)
ON DUPLICATE KEY UPDATE display_name = VALUES(display_name), enabled = 1;
