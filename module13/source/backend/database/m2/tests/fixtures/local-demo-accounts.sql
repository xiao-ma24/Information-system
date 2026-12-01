-- 仅在本机课堂账号库执行。六个虚构测试账号使用 student-a 的课堂密码及学生权限。
START TRANSACTION;
INSERT INTO scaffold_auth_account
    (user_id,username,password_hash,enabled,role,business_id,display_name,department,major,unit_id,batch_id,data_source)
SELECT CONCAT('m2demo-local-',n),CONCAT('m2demo',n),a.password_hash,TRUE,'STUDENT',
       CONCAT('G13M2TEST0',n),CONCAT('学位测试学生0',n),a.department,a.major,a.unit_id,a.batch_id,'LOCAL_TEST'
FROM scaffold_auth_account a
CROSS JOIN (SELECT 1 n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6) seq
WHERE a.username='student-a' AND a.role='STUDENT' AND a.enabled=TRUE AND a.data_source='LOCAL_TEST';
INSERT INTO scaffold_auth_permission (user_id, permission)
SELECT d.user_id, p.permission FROM scaffold_auth_account d
JOIN scaffold_auth_account a ON a.username='student-a' AND a.data_source='LOCAL_TEST'
JOIN scaffold_auth_permission p ON p.user_id=a.user_id
WHERE d.user_id IN ('m2demo-local-1','m2demo-local-2','m2demo-local-3','m2demo-local-4','m2demo-local-5','m2demo-local-6');
COMMIT;
