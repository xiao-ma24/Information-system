-- =====================================================================
-- 部门名称与《北京科技大学后勤管理处（集团）组织机构图》对齐
--
-- 背景：灌演示数据时用了组织结构图里不存在的部门名
--        （住宿服务中心、餐饮服务中心），并且把"办公室"写成了"后勤管理处"。
--       经过核对：设计报告、数据字典、组织机构图三者都使用下面的 8 个单元，
--       其中"住宿服务中心""餐饮服务中心"在报告和字典中均未出现。
--
-- 组织机构（8 个单元）：
--   科室：办公室、计划管理科、财务室
--   中心：人力资源中心、饮食中心、物业服务中心、运行保障中心、车辆管理中心
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1) 人员表部门更名
-- ---------------------------------------------------------------------
UPDATE lg_person SET department = '办公室'       WHERE department = '后勤管理处';
UPDATE lg_person SET department = '物业服务中心' WHERE department = '住宿服务中心';
UPDATE lg_person SET department = '饮食中心'     WHERE department = '餐饮服务中心';

-- ---------------------------------------------------------------------
-- 2) 业务表里的部门冗余字段同步
--    （lg_requisition.department 是申领人所属部门，用于按部门过滤）
-- ---------------------------------------------------------------------
UPDATE lg_requisition SET department = '物业服务中心' WHERE department = '住宿服务中心';
UPDATE lg_requisition SET department = '饮食中心'     WHERE department = '餐饮服务中心';

-- ---------------------------------------------------------------------
-- 3) 补两个人员，让 8 个组织单元都有对应人员
--    人力资源中心、运行保障中心 原来没有任何人
-- ---------------------------------------------------------------------
INSERT INTO lg_person
    (person_id, person_code, name, gender, phone, department, position,
     employment_type, person_status, hire_date, person_category)
SELECT 13, '1009', '王秀英', '女', '13800000013', '运行保障中心', '抄表员',
       '正式员工', 1, '2019-04-08', '后勤员工'
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = '1009');

INSERT INTO lg_person
    (person_id, person_code, name, gender, phone, department, position,
     employment_type, person_status, hire_date, person_category)
SELECT 14, '1010', '李强', '男', '13800000014', '人力资源中心', '人事专员',
       '正式员工', 1, '2020-07-01', '后勤员工'
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = '1010');

-- ---------------------------------------------------------------------
-- 4) 验证：部门分布应与组织机构图一致
-- ---------------------------------------------------------------------
SELECT department AS 部门, COUNT(*) AS 人数,
       GROUP_CONCAT(CONCAT(name, '(', position, ')') ORDER BY person_id SEPARATOR '、') AS 人员
  FROM lg_person
 WHERE person_category = '后勤员工'
 GROUP BY department
 ORDER BY FIELD(department, '办公室', '计划管理科', '财务室',
                '人力资源中心', '饮食中心', '物业服务中心',
                '运行保障中心', '车辆管理中心');
