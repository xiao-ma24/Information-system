-- 组员3 校外租借演示数据（仅在本地开发库执行，不要导入业务库）。
-- 前置：schema.sql、data.sql 以及 2026-11-23-team3-rental.sql 已执行。
SET @admin_id := (SELECT id FROM sys_user WHERE username = 'admin' LIMIT 1);
SET @shared_lab := (SELECT id FROM lab WHERE lab_type = 'shared' ORDER BY id LIMIT 1);

-- 演示预约一：待审批、未付款
INSERT INTO reservation (user_id, lab_id, source_type, date, start_time, end_time,
                         purpose, participants, remark, status)
VALUES (@admin_id, @shared_lab, 'external', DATE_ADD(CURDATE(), INTERVAL 7 DAY),
        '09:00', '10:00', '校外单位合作测试', 3, '演示数据', 'pending');
SET @reservation_one := LAST_INSERT_ID();
INSERT INTO external_rental (reservation_id, external_org, contact_name, contact_phone,
                             contract_no, amount, payment_status, status, created_by)
VALUES (@reservation_one, '演示科技有限公司', '王工', '13800000001',
        'DEMO-HT-001', 1500.00, 'unpaid', 'submitted', @admin_id);

-- 演示预约二：已审批、已付款、待交接
INSERT INTO reservation (user_id, lab_id, source_type, date, start_time, end_time,
                         purpose, participants, remark, status)
VALUES (@admin_id, @shared_lab, 'external', DATE_ADD(CURDATE(), INTERVAL 8 DAY),
        '14:00', '16:00', '校外联合实验', 2, '演示数据', 'approved');
SET @reservation_two := LAST_INSERT_ID();
INSERT INTO external_rental (reservation_id, external_org, contact_name, contact_phone,
                             contract_no, amount, payment_status, payment_remark, status, created_by)
VALUES (@reservation_two, '演示研究院', '李老师', '13800000002',
        'DEMO-HT-002', 2800.00, 'paid', '演示转账登记', 'submitted', @admin_id);
