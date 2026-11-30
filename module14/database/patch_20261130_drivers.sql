-- 补充车辆管理中心司机，供通勤班次编制时选择
-- 说明：1010-1013 号段已被其他人员占用，这里用 D9xxx 编号避免冲突
INSERT INTO lg_person (person_code, name, gender, phone, department, position, employment_type, person_status, hire_date, person_category)
SELECT 'D9001', '王海', '男', '13800009001', '车辆管理中心', '司机', '正式员工', 1, '2019-03-01', '后勤员工'
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = 'D9001');

INSERT INTO lg_person (person_code, name, gender, phone, department, position, employment_type, person_status, hire_date, person_category)
SELECT 'D9002', '李强', '男', '13800009002', '车辆管理中心', '司机', '正式员工', 1, '2020-07-15', '后勤员工'
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = 'D9002');

INSERT INTO lg_person (person_code, name, gender, phone, department, position, employment_type, person_status, hire_date, person_category)
SELECT 'D9003', '赵磊', '男', '13800009003', '车辆管理中心', '司机', '劳务派遣', 1, '2021-09-01', '后勤员工'
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = 'D9003');

INSERT INTO lg_person (person_code, name, gender, phone, department, position, employment_type, person_status, hire_date, person_category)
SELECT 'D9004', '陈晨', '男', '13800009004', '车辆管理中心', '司机', '劳务派遣', 1, '2022-04-10', '后勤员工'
 WHERE NOT EXISTS (SELECT 1 FROM lg_person WHERE person_code = 'D9004');

SELECT person_code, name, position FROM lg_person WHERE position = '司机' ORDER BY person_id;
