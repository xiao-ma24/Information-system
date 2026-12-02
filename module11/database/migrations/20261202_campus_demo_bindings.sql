-- Group 11 only. Run against the library schema (library_mgmt) after DBA review.
-- Generated from 角色汇总v1.2.xlsx (NO passwords included; existing records are never overwritten).
-- 1) Ensures lib_reader profiles exist for all roster students (16) and employees (36)
--    so any campus roster user can borrow, reserve, and recommend books without 404.
-- 2) Grants library staff + admin role (user_type=2, is_admin=1) to 项秉诚 (E200800052),
--    the sole library staff member in roster v1.2, so both /workbench and /console work.
--    (If DBA adds a separate admin account later, set is_admin=0 for standard librarian only.)
SET NAMES utf8mb4;

START TRANSACTION;

-- Students: type_id 1=本科生 2=研究生 6=其他/留学生(temp_flag=1)
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202610008120701033', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202610008120701033'); -- 未注册新生/已录取未入学新生
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202641903', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202641903'); -- 本科生/大一
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202541802', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202541802'); -- 本科生/大二
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202441925', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202441925'); -- 本科生/大三
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202341504', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202341504'); -- 本科生/大四
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202340143', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202340143'); -- 本科生/大四（备用1）
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202643923', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202643923'); -- 本科生/大一（备用1）
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202541803', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202541803'); -- 本科生/大二（备用1）
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202441702', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202441702'); -- 本科生/大三（备用1）
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202600111', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202600111'); -- 本科生/大一（备用2）
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202541801', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202541801'); -- 本科生/大二（备用2）
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'U202440110', 1, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'U202440110'); -- 本科生/大三（备用2）
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'M202600028', 2, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'M202600028'); -- 研究生/研一
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'M202441001', 2, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'M202441001'); -- 研究生/研三
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'B202470824', 2, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'B202470824'); -- 研究生/博三
INSERT INTO lib_reader(student_id, type_id, temp_flag, create_by) SELECT 'I202600001', 6, 1, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE student_id = 'I202600001'); -- 留学生/留学生

-- Employees: type_id 3=教师 4=职工
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E201900125', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E201900125'); -- 学院工作人员/辅导员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600189', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600189'); -- 学院工作人员/学院教务员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600168', 3, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600168'); -- 教师/教师
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600799', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600799'); -- 校行政管理人员/教务处工作人员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202601152', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202601152'); -- 校行政管理人员/教务处经办工作人员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202601153', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202601153'); -- 校行政管理人员/教务处处长
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E200700041', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E200700041'); -- 校行政管理人员/人事处领导
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202200140', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202200140'); -- 校行政管理人员/人事处工作人员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202500155', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202500155'); -- 校行政管理人员/校团委管理员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202100138', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202100138'); -- 校行政管理人员/财务管理人员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202200141', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202200141'); -- 校行政管理人员/固定资产管理人员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600850', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600850'); -- 校行政管理人员/科研院管理员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600195', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600195'); -- 校行政管理人员/学院科研处
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600851', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600851'); -- 校行政管理人员/科转院管理员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E200800052', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E200800052'); -- 校行政管理人员/图书馆馆员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E200500028', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E200500028'); -- 校行政管理人员/研究生院管理员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202601154', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202601154'); -- 校行政管理人员/留学生护照管理
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202100137', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202100137'); -- 校行政管理人员/实验室工作人员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600951', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600951'); -- 校行政管理人员/对外交流审批员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600952', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600952'); -- 校行政管理人员/对外交流归档员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600954', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600954'); -- 校行政管理人员/留学生管理员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600816', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600816'); -- 后勤员工/验收员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600817', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600817'); -- 后勤员工/库管员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600814', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600814'); -- 后勤员工/采购员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202600818', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202600818'); -- 后勤员工/平台管理员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202601102', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202601102'); -- 后勤员工/计划管理科
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E200500027', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E200500027'); -- 后勤员工/宿管
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202601077', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202601077'); -- 后勤员工/后勤办公室
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202601117', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202601117'); -- 后勤员工/车辆管理工作人员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202601112', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202601112'); -- 后勤员工/后勤财务
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202601029', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202601029'); -- 后勤员工/维修工
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202601147', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202601147'); -- 后勤员工/盘点员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202200189', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202200189'); -- 校医院/发药师
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202200174', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202200174'); -- 校医院/药库管理员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202200191', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202200191'); -- 校医院/收费员
INSERT INTO lib_reader(emp_id, type_id, temp_flag, create_by) SELECT 'E202200139', 4, 0, 'campus-dba' WHERE NOT EXISTS (SELECT 1 FROM lib_reader WHERE emp_id = 'E202200139'); -- 校医院/医生

-- Librarian authorization (empty password fields cannot match standalone login hash).
SET @staff_id = 'E200800052';
SET @staff_account = CONCAT('campus:', @staff_id);
INSERT INTO lib_user(account, user_name, user_type, is_admin, bind_id, password_hash, salt, status, create_by)
SELECT @staff_account, '项秉诚', 2, 1, @staff_id, '', '', 1, 'campus-dba'
WHERE NOT EXISTS (
  SELECT 1 FROM lib_user WHERE bind_id = @staff_id OR account = @staff_account
);

-- If an earlier version of this script already inserted E200800052 with is_admin=0,
-- upgrade that campus-dba row to is_admin=1 so system management (/console) is accessible:
UPDATE lib_user SET is_admin = 1 WHERE bind_id = @staff_id AND account = @staff_account AND create_by = 'campus-dba' AND user_type = 2 AND is_admin = 0;

COMMIT;

-- Read-only verification:
SELECT COUNT(*) AS student_readers FROM lib_reader WHERE student_id IS NOT NULL AND is_deleted = 0;
SELECT COUNT(*) AS employee_readers FROM lib_reader WHERE emp_id IS NOT NULL AND is_deleted = 0;
SELECT reader_id, student_id, type_id, card_status, is_deleted FROM lib_reader WHERE student_id = 'U202441925';
SELECT user_id, account, user_name, user_type, is_admin, status, is_deleted FROM lib_user WHERE bind_id = @staff_id;
