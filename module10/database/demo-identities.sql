-- 在 M10 演示库执行 portal.sql 后运行。教师使用种子数据中的业务工号。
INSERT IGNORE INTO m10_campus_identity (login_name, employee_id, role_code, college, department) VALUES
    ('E202600168', '20240101', 'TEACHER', '计算机与通信工程学院', '计算机科学与技术系'),
    ('E202600195', 'E202600195', 'COLLEGE_SECRETARY', '计算机与通信工程学院', '学院科研办公室'),
    ('E202600850', 'E202600850', 'RESEARCH_ADMIN', '科学技术研究院', '项目管理办公室'),
    ('E202600851', 'E202600851', 'TRANSFER_REVIEWER', '科技成果转化研究院', '成果管理部');
