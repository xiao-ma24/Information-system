-- 在同一个 MySQL 实例上开通单个 M14 账号。
-- 执行前设置 @m14_person_code 和 @m14_password_hash（BCrypt 哈希）。
INSERT INTO account.account (login_name, password_hash, role_code, business_id, display_name, enabled)
SELECT person_code, @m14_password_hash,
       CASE person_category
           WHEN '学生' THEN 'STUDENT'
           WHEN '教职工' THEN 'TEACHER'
           ELSE 'STAFF'
       END,
       person_code, name, 1
FROM logistics_mgmt.lg_person
WHERE CAST(person_code AS BINARY) = CAST(CONVERT(@m14_person_code USING utf8mb4) AS BINARY)
  AND person_status = 1;
