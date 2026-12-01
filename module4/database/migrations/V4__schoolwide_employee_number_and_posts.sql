ALTER TABLE t_employee
  DROP CHECK t_employee_chk_2,
  ADD CONSTRAINT chk_employee_post CHECK (post_type IN (
    '01','02','03','04','05','06','07','08','09','10','11','12','13',
    '14','15','16','17','18','19','20','21','22','23','24','25','26'
  ));

ALTER TABLE t_dict ADD COLUMN assessment_family VARCHAR(8);

UPDATE t_dict SET assessment_family = CASE code
  WHEN '01' THEN 'TEACHER' WHEN '04' THEN 'TEACHER' WHEN '02' THEN 'ADMIN' ELSE 'SUPPORT'
END WHERE dict_type='POST';

INSERT INTO t_dict(dict_type,code,name,sort_order,assessment_family) VALUES
 ('POST','05','辅导员',5,'ADMIN'),
 ('POST','06','学籍管理',6,'ADMIN'),
 ('POST','07','专业设置与排课',7,'ADMIN'),
 ('POST','08','选课与成绩管理',8,'ADMIN'),
 ('POST','09','师资人事管理',9,'ADMIN'),
 ('POST','10','财务管理',10,'ADMIN'),
 ('POST','11','社团事务管理',11,'ADMIN'),
 ('POST','12','固定资产管理',12,'ADMIN'),
 ('POST','13','物资管理',13,'SUPPORT'),
 ('POST','14','实验室技术',14,'SUPPORT'),
 ('POST','15','科研项目管理',15,'ADMIN'),
 ('POST','16','图书馆馆员',16,'SUPPORT'),
 ('POST','17','校医院医师',17,'SUPPORT'),
 ('POST','18','校医院护理',18,'SUPPORT'),
 ('POST','19','校医院医技',19,'SUPPORT'),
 ('POST','20','研究生培养管理',20,'ADMIN'),
 ('POST','21','后勤设施与维修',21,'SUPPORT'),
 ('POST','22','后勤餐饮服务',22,'SUPPORT'),
 ('POST','23','学生公寓管理',23,'SUPPORT'),
 ('POST','24','对外交流事务',24,'ADMIN'),
 ('POST','25','外籍教师',25,'TEACHER'),
 ('POST','26','数据库与信息系统运维',26,'SUPPORT');

-- 年度流水和历史工号均参与初始化。已有工号及其引用继续有效。
INSERT INTO t_code_seq(prefix,period,last_seq)
SELECT 'E','ALL',GREATEST(
  (SELECT COALESCE(MAX(CAST(RIGHT(emp_id,5) AS UNSIGNED)),0)
   FROM t_employee WHERE REGEXP_LIKE(emp_id,'^E[0-9]{9}$','c')),
  (SELECT COALESCE(MAX(last_seq),0) FROM t_code_seq WHERE prefix='E')
);
