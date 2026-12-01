-- 本机课堂账号库。继承 student-a 的学生权限及课堂密码。
START TRANSACTION;
INSERT INTO scaffold_auth_account
  (user_id,username,password_hash,enabled,role,business_id,display_name,department,major,unit_id,batch_id,data_source)
SELECT CONCAT('m2demo-local-',s.n),CONCAT('m2demo',s.n),a.password_hash,TRUE,'STUDENT',
       CONCAT('G13M2TEST0',s.n),s.name,a.department,a.major,a.unit_id,a.batch_id,'LOCAL_TEST'
FROM scaffold_auth_account a CROSS JOIN (SELECT 7 n,'林知行（演示）' name UNION ALL SELECT 8,'周予安（演示）') s
WHERE a.username='student-a' AND a.enabled=TRUE AND a.data_source='LOCAL_TEST';
INSERT INTO scaffold_auth_permission(user_id,permission)
SELECT d.user_id,p.permission FROM scaffold_auth_account d JOIN scaffold_auth_account a ON a.username='student-a'
JOIN scaffold_auth_permission p ON p.user_id=a.user_id WHERE d.user_id IN ('m2demo-local-7','m2demo-local-8');
COMMIT;
