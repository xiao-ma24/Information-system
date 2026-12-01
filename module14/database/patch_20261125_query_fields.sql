-- =====================================================================
-- 通用查询字段映射补齐（第二遍）
--
-- 上一版补了授权，但有几个「主题 + 角色」没有字段映射，
-- 结果是该角色能看到全部列（包括不该给的身份编号），需要按角色裁剪。
--
-- 同时把「报修进度 / 后勤员工」的数据范围从「本部门」改为「全校」：
-- lg_repair_order 没有 department 字段，本部门过滤无法落地，
-- 系统实际会退化为全校。写死为 3 更符合真实行为，也避免日志里一直报 WARN。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1) 报修进度：学生 / 教职工 / 后勤员工，统一 6 个字段
-- ---------------------------------------------------------------------
DELETE FROM lg_query_field_map
 WHERE theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'repair_progress');

INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no)
SELECT t.theme_id, r.role_code, f.field_code, 1, NULL, f.sort_no
  FROM lg_query_theme t
  JOIN (SELECT '学生' AS role_code
        UNION ALL SELECT '教职工'
        UNION ALL SELECT '后勤员工') r
  JOIN (SELECT 'order_no' AS field_code, 1 AS sort_no
        UNION ALL SELECT 'location', 2
        UNION ALL SELECT 'fault_type', 3
        UNION ALL SELECT 'repair_status', 4
        UNION ALL SELECT 'reported_at', 5
        UNION ALL SELECT 'handle_result', 6) f
 WHERE t.theme_code = 'repair_progress';

-- ---------------------------------------------------------------------
-- 2) 申领进度：后勤员工 6 个字段
-- ---------------------------------------------------------------------
DELETE FROM lg_query_field_map
 WHERE role_code = '后勤员工'
   AND theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'requisition_progress');

INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no)
SELECT t.theme_id, '后勤员工', f.field_code, 1, NULL, f.sort_no
  FROM lg_query_theme t
  JOIN (SELECT 'requisition_no' AS field_code, 1 AS sort_no
        UNION ALL SELECT 'department', 2
        UNION ALL SELECT 'apply_date', 3
        UNION ALL SELECT 'purpose', 4
        UNION ALL SELECT 'requisition_status', 5
        UNION ALL SELECT 'remark', 6) f
 WHERE t.theme_code = 'requisition_progress';

-- ---------------------------------------------------------------------
-- 3) 收费缴费：学生改成 7 个字段（和教职工一致）
-- ---------------------------------------------------------------------
DELETE FROM lg_query_field_map
 WHERE role_code = '学生'
   AND theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'charge_status');

INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no)
SELECT t.theme_id, '学生', f.field_code, 1, NULL, f.sort_no
  FROM lg_query_theme t
  JOIN (SELECT 'bill_no' AS field_code, 1 AS sort_no
        UNION ALL SELECT 'charge_item', 2
        UNION ALL SELECT 'amount', 3
        UNION ALL SELECT 'fee_period', 4
        UNION ALL SELECT 'charge_status', 5
        UNION ALL SELECT 'bill_date', 6
        UNION ALL SELECT 'due_date', 7) f
 WHERE t.theme_code = 'charge_status';

-- ---------------------------------------------------------------------
-- 4) 报修进度 / 后勤员工：数据范围改为全校
-- ---------------------------------------------------------------------
UPDATE lg_query_auth
   SET data_scope = 3
 WHERE role_code = '后勤员工'
   AND theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'repair_progress');

-- ---------------------------------------------------------------------
-- 5) 验证
-- ---------------------------------------------------------------------
SELECT t.theme_name                  AS 主题,
       a.role_code                   AS 角色,
       CASE a.data_scope WHEN 1 THEN '仅本人'
                         WHEN 2 THEN '本部门'
                         WHEN 3 THEN '全校' END AS 数据范围,
       COUNT(m.map_id)               AS 字段数,
       GROUP_CONCAT(m.field_code ORDER BY m.sort_no) AS 字段
  FROM lg_query_theme t
  JOIN lg_query_auth a ON a.theme_id = t.theme_id AND a.auth_status = 1
  LEFT JOIN lg_query_field_map m
         ON m.theme_id = a.theme_id AND m.role_code = a.role_code
 GROUP BY t.theme_id, t.theme_name, a.role_code, a.data_scope
 ORDER BY t.theme_id,
          FIELD(a.role_code, '学生', '教职工', '后勤员工', '部门管理员', '系统管理员');
