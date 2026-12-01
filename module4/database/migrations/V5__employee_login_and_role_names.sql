-- Display names follow the fourth-group roles in the 2026-11-24 reference.
-- Stable role/post codes continue to control scopes and assessment templates.
INSERT INTO t_dict(dict_type,code,name,sort_order) VALUES
 ('ROLE','HR','人事处工作人员',1),
 ('ROLE','COLLEG','学院工作人员',2),
 ('ROLE','DEPT','系所工作人员',3),
 ('ROLE','LEAD','校级审批工作人员',4),
 ('ROLE','EMP','教职工',5),
 ('ROLE','SELF','本人业务',6),
 ('ROLE','NEW','待首次改密的教职工',7);

UPDATE t_dict SET name=CASE code
 WHEN '01' THEN '老师'
 WHEN '09' THEN '人事处工作人员'
 WHEN '10' THEN '财务管理人员'
 WHEN '11' THEN '校团委管理员'
 WHEN '12' THEN '固定资产管理人员'
 WHEN '14' THEN '实验室工作人员'
 WHEN '17' THEN '医生'
 WHEN '20' THEN '研究生院管理员'
 ELSE name END WHERE dict_type='POST';

-- Move legacy aliases to a distinct namespace before assigning employee IDs.
SET @employee_login_prefix=CONCAT('M',LEFT(REPLACE(UUID(),'-',''),12));
UPDATE t_user SET login_name=CONCAT(@employee_login_prefix,user_id),
 lock_version=lock_version+1 WHERE BINARY login_name<>BINARY user_id;
UPDATE t_user SET login_name=user_id WHERE BINARY login_name<>BINARY user_id;
