-- 人员类别与部门负责人补齐（系统已不设系统管理员角色）

-- 1) 已是部门管理员的，把人员类别改正确
UPDATE lg_person SET person_category = '部门管理员'
 WHERE person_code IN ('1001', '1007', '1008');

-- 2) 原系统管理员账号改为办公室普通管理人员（不再有系统管理员角色）
UPDATE lg_person SET person_category = '部门管理员', position = '科员'
 WHERE person_code = '1047';

-- 3) 饮食中心 / 运行保障中心 / 人力资源中心 各补一名负责人
INSERT INTO lg_person (person_code, name, gender, phone, department, position, employment_type, person_status, hire_date, person_category)
SELECT 'D9101', '刘志远', '男', '13800009101', '饮食中心', '负责人', '正式员工', 1, '2017-03-01', '部门管理员'
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = 'D9101');

INSERT INTO lg_person (person_code, name, gender, phone, department, position, employment_type, person_status, hire_date, person_category)
SELECT 'D9102', '马海涛', '男', '13800009102', '运行保障中心', '负责人', '正式员工', 1, '2016-09-01', '部门管理员'
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = 'D9102');

INSERT INTO lg_person (person_code, name, gender, phone, department, position, employment_type, person_status, hire_date, person_category)
SELECT 'D9103', '孙倩', '女', '13800009103', '人力资源中心', '负责人', '正式员工', 1, '2018-05-20', '部门管理员'
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = 'D9103');

-- 4) 再补两名老师，便于停车/报修演示
INSERT INTO lg_person (person_code, name, gender, phone, department, position, employment_type, person_status, hire_date, person_category)
SELECT 'T2020002', '王芳', '女', '13700000022', '经济管理学院', NULL, NULL, 1, NULL, '教职工'
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = 'T2020002');

INSERT INTO lg_person (person_code, name, gender, phone, department, position, employment_type, person_status, hire_date, person_category)
SELECT 'T2020003', '赵鹏', '男', '13700000023', '机械工程学院', NULL, NULL, 1, NULL, '教职工'
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = 'T2020003');

SELECT person_code, name, department, position, person_category FROM lg_person
 WHERE person_code IN ('1001','1007','1008','1047','D9101','D9102','D9103','T2020002','T2020003')
 ORDER BY person_code;
