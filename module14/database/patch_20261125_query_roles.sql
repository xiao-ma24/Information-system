-- =====================================================================
-- 通用查询授权补充
--
-- 依据组内确认的口径：
--   报修进度查询   学生、教职工（均仅本人）
--   收费缴费查询   学生、教职工（均仅本人；教职工对应停车费/水电费/住宿费）
--   投诉进度查询   学生、教职工（均仅本人）
--   通勤班次查询   所有角色，均可查全校
--
-- 在 DMS 的 SQLConsole 里执行，执行完刷新前端页面即可，后端不需要重启。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1) 补授权（已存在的不重复插入）
-- ---------------------------------------------------------------------

-- 报修进度：教职工（仅本人）
INSERT INTO lg_query_auth (theme_id, role_code, dept_code, data_scope, auth_status, created_by)
SELECT t.theme_id, '教职工', NULL, 1, 1, 7
  FROM lg_query_theme t
 WHERE t.theme_code = 'repair_progress'
   AND NOT EXISTS (SELECT 1 FROM lg_query_auth a
                    WHERE a.theme_id = t.theme_id AND a.role_code = '教职工');

-- 收费缴费：教职工（仅本人）
INSERT INTO lg_query_auth (theme_id, role_code, dept_code, data_scope, auth_status, created_by)
SELECT t.theme_id, '教职工', NULL, 1, 1, 8
  FROM lg_query_theme t
 WHERE t.theme_code = 'charge_status'
   AND NOT EXISTS (SELECT 1 FROM lg_query_auth a
                    WHERE a.theme_id = t.theme_id AND a.role_code = '教职工');

-- 投诉进度：学生（仅本人）
INSERT INTO lg_query_auth (theme_id, role_code, dept_code, data_scope, auth_status, created_by)
SELECT t.theme_id, '学生', NULL, 1, 1, 7
  FROM lg_query_theme t
 WHERE t.theme_code = 'complaint_progress'
   AND NOT EXISTS (SELECT 1 FROM lg_query_auth a
                    WHERE a.theme_id = t.theme_id AND a.role_code = '学生');

-- 投诉进度：教职工（仅本人）
INSERT INTO lg_query_auth (theme_id, role_code, dept_code, data_scope, auth_status, created_by)
SELECT t.theme_id, '教职工', NULL, 1, 1, 7
  FROM lg_query_theme t
 WHERE t.theme_code = 'complaint_progress'
   AND NOT EXISTS (SELECT 1 FROM lg_query_auth a
                    WHERE a.theme_id = t.theme_id AND a.role_code = '教职工');

-- 通勤班次：所有角色，全校可查
INSERT INTO lg_query_auth (theme_id, role_code, dept_code, data_scope, auth_status, created_by)
SELECT t.theme_id, r.role_code, NULL, 3, 1, 7
  FROM lg_query_theme t
  JOIN (SELECT '学生' AS role_code
        UNION ALL SELECT '教职工'
        UNION ALL SELECT '后勤员工'
        UNION ALL SELECT '部门管理员'
        UNION ALL SELECT '系统管理员') r
 WHERE t.theme_code = 'vehicle_schedule'
   AND NOT EXISTS (SELECT 1 FROM lg_query_auth a
                    WHERE a.theme_id = t.theme_id AND a.role_code = r.role_code);

-- ---------------------------------------------------------------------
-- 2) 补字段映射（先删后插，保证口径一致）
-- ---------------------------------------------------------------------

-- 收费缴费 / 教职工：账单号、项目、金额、周期、状态、开单日期
DELETE FROM lg_query_field_map
 WHERE role_code = '教职工'
   AND theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'charge_status');

INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no)
SELECT t.theme_id, '教职工', f.field_code, 1, NULL, f.sort_no
  FROM lg_query_theme t
  JOIN (SELECT 'bill_no' AS field_code, 1 AS sort_no
        UNION ALL SELECT 'charge_item', 2
        UNION ALL SELECT 'amount', 3
        UNION ALL SELECT 'fee_period', 4
        UNION ALL SELECT 'charge_status', 5
        UNION ALL SELECT 'bill_date', 6
        UNION ALL SELECT 'due_date', 7) f
 WHERE t.theme_code = 'charge_status';

-- 投诉进度 / 学生、教职工：单号、对象、类型、状态、时间、处理结果
DELETE FROM lg_query_field_map
 WHERE role_code IN ('学生', '教职工')
   AND theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'complaint_progress');

INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no)
SELECT t.theme_id, r.role_code, f.field_code, 1, NULL, f.sort_no
  FROM lg_query_theme t
  JOIN (SELECT '学生' AS role_code UNION ALL SELECT '教职工') r
  JOIN (SELECT 'complaint_no' AS field_code, 1 AS sort_no
        UNION ALL SELECT 'complaint_target', 2
        UNION ALL SELECT 'complaint_type', 3
        UNION ALL SELECT 'complaint_status', 4
        UNION ALL SELECT 'complained_at', 5
        UNION ALL SELECT 'result', 6) f
 WHERE t.theme_code = 'complaint_progress';

-- 通勤班次 / 所有角色：日期、线路、方向、发车、到达、状态
DELETE FROM lg_query_field_map
 WHERE theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'vehicle_schedule');

INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no)
SELECT t.theme_id, r.role_code, f.field_code, 1, NULL, f.sort_no
  FROM lg_query_theme t
  JOIN (SELECT '学生' AS role_code
        UNION ALL SELECT '教职工'
        UNION ALL SELECT '后勤员工'
        UNION ALL SELECT '部门管理员'
        UNION ALL SELECT '系统管理员') r
  JOIN (SELECT 'work_date' AS field_code, 1 AS sort_no
        UNION ALL SELECT 'route_id', 2
        UNION ALL SELECT 'trip_direction', 3
        UNION ALL SELECT 'departure_time', 4
        UNION ALL SELECT 'arrive_time', 5
        UNION ALL SELECT 'schedule_status', 6) f
 WHERE t.theme_code = 'vehicle_schedule';

-- ---------------------------------------------------------------------
-- 3) 验证：每个主题对哪些角色开放、数据范围、字段数
-- ---------------------------------------------------------------------
SELECT t.theme_name                  AS 主题,
       a.role_code                   AS 角色,
       CASE a.data_scope WHEN 1 THEN '仅本人'
                         WHEN 2 THEN '本部门'
                         WHEN 3 THEN '全校' END AS 数据范围,
       COUNT(m.map_id)               AS 字段数
  FROM lg_query_theme t
  JOIN lg_query_auth a ON a.theme_id = t.theme_id AND a.auth_status = 1
  LEFT JOIN lg_query_field_map m
         ON m.theme_id = a.theme_id AND m.role_code = a.role_code
 GROUP BY t.theme_id, t.theme_name, a.role_code, a.data_scope
 ORDER BY t.theme_id,
          FIELD(a.role_code, '学生', '教职工', '后勤员工', '部门管理员', '系统管理员');
