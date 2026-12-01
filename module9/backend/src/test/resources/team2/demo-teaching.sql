-- ============================================================
-- 组员2 教学排课独立演示数据（幂等，仅在本地开发/测试库执行）
-- 前置：schema.sql、data.sql 以及 2026-11-25-team2-teaching.sql 已执行。
-- 使用 8101 起的固定ID，避免与共享 data.sql 及其他组演示数据冲突。
-- ============================================================

DELETE FROM teaching_session WHERE id BETWEEN 8101 AND 8120;
DELETE FROM teaching_course WHERE id BETWEEN 8101 AND 8110;
DELETE FROM order_event WHERE reservation_id BETWEEN 8101 AND 8120;
DELETE FROM reschedule_request WHERE reservation_id BETWEEN 8101 AND 8120;
DELETE FROM usage_record WHERE reservation_id BETWEEN 8101 AND 8120;
DELETE FROM reservation WHERE id BETWEEN 8101 AND 8120;
DELETE FROM lab WHERE id BETWEEN 8101 AND 8105;
DELETE FROM sys_user WHERE id BETWEEN 8101 AND 8105;

-- 演示账号（BCrypt 密码与 data.sql 一致：admin123）
INSERT INTO sys_user (id, username, password, real_name, email, phone, role, department, credit_score, status) VALUES
(8101, 'teach_admin', '$2a$10$OCulbvPFsb9C7V.Qd/JXsehk9oWH1ZjK0BNyUllcR.ksXtFGFQldC', '教务管理员', 'teach.admin@lab.edu.cn', '13700008101', 'admin', '教务处', 100, 'active'),
(8102, 'teach_prof1', '$2a$10$OCulbvPFsb9C7V.Qd/JXsehk9oWH1ZjK0BNyUllcR.ksXtFGFQldC', '陈教授', 'chen@lab.edu.cn', '13700008102', 'teacher', '计算机科学与技术学院', 100, 'active'),
(8103, 'teach_prof2', '$2a$10$OCulbvPFsb9C7V.Qd/JXsehk9oWH1ZjK0BNyUllcR.ksXtFGFQldC', '林副教授', 'lin@lab.edu.cn', '13700008103', 'teacher', '电子工程学院', 100, 'active');

-- 教学实验室（lab_type = 'teaching'）
INSERT INTO lab (id, name, location, building, floor, room_number, manager_id, capacity, open_time, close_time, description, lab_type, status) VALUES
(8101, '软件工程教学实验室', '信息楼3楼302室', '信息楼', 3, '302', 8102, 45, '08:00', '22:00', '面向程序设计、数据库与软件工程实验课教学', 'teaching', 'open');

-- 演示课程
INSERT INTO teaching_course (id, course_code, course_name, teacher_id, semester, status, remark, created_by) VALUES
(8101, 'CS301-2026F', '数据库系统实验', 8102, '2026-2027-1', 'active', '大三必修实验课', 8102),
(8102, 'EE205-2026F', '数字逻辑电路实验', 8103, '2026-2027-1', 'active', '大二专业基础实验', 8101);

-- 演示课次及对应根预约（teaching 来源创建后即为 approved）
INSERT INTO reservation (id, user_id, lab_id, source_type, course_name, course_teacher, week_no, date, start_time, end_time, purpose, participants, remark, status) VALUES
(8101, 8102, 8101, 'teaching', '数据库系统实验', '陈教授', 1, DATE_ADD(CURDATE(), INTERVAL 5 DAY), '08:00', '10:00', 'SQL与索引实验', 40, '第1周实验课', 'approved'),
(8102, 8102, 8101, 'teaching', '数据库系统实验', '陈教授', 2, DATE_ADD(CURDATE(), INTERVAL 12 DAY), '08:00', '10:00', '事务与锁机制实验', 40, '第2周实验课', 'approved');

INSERT INTO teaching_session (id, course_id, reservation_id, week_no, batch_no) VALUES
(8101, 8101, 8101, 1, 'DEMO-BATCH-8101'),
(8102, 8101, 8102, 2, 'DEMO-BATCH-8101');
