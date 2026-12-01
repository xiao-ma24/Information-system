-- ============================================================
-- 组员4 日常运维 独立演示数据（可重复执行）
-- 使用 9001 起的固定ID，避免与共享 data.sql 的演示数据冲突。
-- 需先执行 schema.sql、共享迁移与 2026-11-24-team4-maintenance.sql。
-- ============================================================

DELETE FROM fault_action_log WHERE fault_id BETWEEN 9001 AND 9009;
DELETE FROM fault_report WHERE id BETWEEN 9001 AND 9009;
DELETE FROM equipment_scrap WHERE id BETWEEN 9001 AND 9009;
DELETE FROM consumable_movement WHERE id BETWEEN 9001 AND 9009;
DELETE FROM consumable_stock WHERE id BETWEEN 9001 AND 9009;
DELETE FROM material_request WHERE id BETWEEN 9001 AND 9009;
DELETE FROM equipment_state_record WHERE id BETWEEN 9001 AND 9009;
DELETE FROM equipment WHERE id BETWEEN 9001 AND 9009;
DELETE FROM lab WHERE id BETWEEN 9001 AND 9009;
DELETE FROM sys_user WHERE id BETWEEN 9001 AND 9009;

-- 演示账号（密码哈希与 data.sql 演示账号保持一致，登录密码见 data.sql 注释）
INSERT INTO sys_user(id,username,password,real_name,email,phone,role,department,status) VALUES
(9001,'maint_admin','$2a$10$OCulbvPFsb9C7V.Qd/JXsehk9oWH1ZjK0BNyUllcR.ksXtFGFQldC','运维管理员','maint.admin@lab.edu.cn','13900000001','admin','信息中心','active'),
(9002,'maint_teacher','$2a$10$OCulbvPFsb9C7V.Qd/JXsehk9oWH1ZjK0BNyUllcR.ksXtFGFQldC','设备负责人','maint.teacher@lab.edu.cn','13900000002','teacher','电子工程学院','active'),
(9003,'maint_student','$2a$10$OCulbvPFsb9C7V.Qd/JXsehk9oWH1ZjK0BNyUllcR.ksXtFGFQldC','报修学生','maint.student@stu.edu.cn','13900000003','student','电子工程学院','active');

INSERT INTO lab(id,name,location,building,floor,room_number,manager_id,capacity,open_time,close_time,description,status) VALUES
(9001,'运维演示实验室','实训楼5楼501室','实训楼',5,'501',9002,20,'08:00','22:00','组员4日常运维演示场地','open');

INSERT INTO equipment(id,name,model,serial_number,category,lab_id,status,description) VALUES
(9001,'演示示波器','DSO-9001','SN-MAINT-001','电子设备',9001,'maintenance','用于报修与验收演示'),
(9002,'演示旧电源','PS-9002','SN-MAINT-002','电子设备',9001,'scrapped','用于报废移交演示');

-- 报修：一条待处理、一条维修中
INSERT INTO fault_report(id,equipment_id,reporter_id,description,severity,status,handler_id,handled_at) VALUES
(9001,9001,9003,'开机后屏幕闪烁','high','triaged',9002,'2026-11-24 09:30:00'),
(9002,9001,9003,'设备运行时有异响','medium','repairing',9002,'2026-11-24 10:00:00');
UPDATE fault_report SET vendor='校园设备维修中心', repair_note=NULL WHERE id=9002;

INSERT INTO fault_action_log(fault_id,action,from_status,to_status,note,operator_id) VALUES
(9001,'submit',NULL,'reported','开机后屏幕闪烁',9003),
(9001,'triaged','reported','triaged','严重程度：high',9002),
(9002,'submit',NULL,'reported','设备运行时有异响',9003),
(9002,'triaged','reported','triaged','严重程度：medium',9002),
(9002,'start-repair','triaged','repairing','送修厂商：校园设备维修中心',9002);

-- 报废移交
INSERT INTO equipment_state_record(id,equipment_id,from_status,to_status,reason,operator_id) VALUES
(9001,9002,'available','scrapped','设备老化无法维修，移交资产处',9002);

INSERT INTO equipment_scrap(id,equipment_id,state_record_id,handover_no,reason,operator_id) VALUES
(9001,9002,9001,'HY-2026-9002','设备老化无法维修，移交资产处',9002);

-- 耗材库存与流水
INSERT INTO consumable_stock(id,name,unit,quantity,warning_threshold) VALUES
(9001,'丁腈手套','盒',6,5),
(9002,'移液枪头','盒',40,10);

INSERT INTO consumable_movement(id,stock_id,change_quantity,reason,operator_id) VALUES
(9001,9001,10,'初始入库',9001),
(9002,9001,-4,'实验消耗',9001),
(9003,9002,40,'初始入库',9001);

-- 物资申请
INSERT INTO material_request(id,requester_id,item_name,quantity,purpose,status,external_order_no,result_note) VALUES
(9001,9003,'移液枪头',20,'细胞培养实验','submitted',NULL,NULL),
(9002,9003,'丁腈手套',5,'实验室日常防护','linked','PO-2026-1101',NULL),
(9003,9003,'无水乙醇',4,'样品清洗','completed','PO-2026-1102','已到货并入库');
