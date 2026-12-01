-- 学生/教师普通实验室预约字段。在共享 schema.sql 与既往迁移之后执行。
-- 仅补充申请信息，不改变 reservation 作为占用事实的既有职责。
DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_student_teacher_reservation_20261124$$
CREATE PROCEDURE migrate_student_teacher_reservation_20261124()
BEGIN
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
                  AND table_name='reservation' AND column_name='advisor') THEN
        ALTER TABLE reservation ADD COLUMN advisor VARCHAR(50) NULL COMMENT '学生预约的指导教师/使用责任人';
    END IF;
    IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
                  AND table_name='reservation' AND column_name='equipment_requirement') THEN
        ALTER TABLE reservation ADD COLUMN equipment_requirement VARCHAR(500) NULL COMMENT '设备需求说明';
    END IF;
    -- 让内置学生账号具备普通实验室预约资格，便于演示与联调。
    UPDATE sys_user SET grade=3, booking_permission=1
        WHERE username='student1' AND role='student' AND (grade IS NULL OR booking_permission=0);
    UPDATE sys_user SET grade=4, booking_permission=1
        WHERE username='student2' AND role='student' AND (grade IS NULL OR booking_permission=0);
END$$
CALL migrate_student_teacher_reservation_20261124()$$
DROP PROCEDURE migrate_student_teacher_reservation_20261124$$
DELIMITER ;
