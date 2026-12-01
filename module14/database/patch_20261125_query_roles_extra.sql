-- =====================================================================
-- 通用查询授权补充（第三遍）
--
-- 1) 申领进度查询：部门管理员（要审批申领，必须能查）、系统管理员
-- 2) 系统管理员：补齐其余主题（维护查询配置时需要能验证效果）
-- 3) 同时复制字段映射，避免新角色看到全部列
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1) 补授权
-- ---------------------------------------------------------------------

-- 申领进度 → 部门管理员（全校）
INSERT INTO lg_query_auth (theme_id, role_code, dept_code, data_scope, auth_status, created_by)
SELECT t.theme_id, '部门管理员', NULL, 3, 1, 7
  FROM lg_query_theme t
 WHERE t.theme_code = 'requisition_progress'
   AND NOT EXISTS (SELECT 1 FROM lg_query_auth a
                    WHERE a.theme_id = t.theme_id AND a.role_code = '部门管理员');

-- 系统管理员：除通勤班次外，补齐其余 5 个主题（全校）
INSERT INTO lg_query_auth (theme_id, role_code, dept_code, data_scope, auth_status, created_by)
SELECT t.theme_id, '系统管理员', NULL, 3, 1, 7
  FROM lg_query_theme t
 WHERE t.theme_code IN ('repair_progress', 'requisition_progress', 'charge_status',
                        'dorm_apply_progress', 'complaint_progress')
   AND NOT EXISTS (SELECT 1 FROM lg_query_auth a
                    WHERE a.theme_id = t.theme_id AND a.role_code = '系统管理员');

-- ---------------------------------------------------------------------
-- 2) 复制字段映射：申领进度 / 部门管理员 ← 后勤员工
-- ---------------------------------------------------------------------
INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no)
SELECT m.theme_id, '部门管理员', m.field_code, m.visible_type, m.mask_rule, m.sort_no
  FROM lg_query_field_map m
 WHERE m.theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'requisition_progress')
   AND m.role_code = '后勤员工'
   AND NOT EXISTS (SELECT 1 FROM lg_query_field_map x
                    WHERE x.theme_id = m.theme_id
                      AND x.role_code = '部门管理员'
                      AND x.field_code = m.field_code);

-- ---------------------------------------------------------------------
-- 3) 复制字段映射：系统管理员 ← 该主题已有的任一角色（取角色名最小者）
-- ---------------------------------------------------------------------
INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no)
SELECT m.theme_id, '系统管理员', m.field_code, m.visible_type, m.mask_rule, m.sort_no
  FROM lg_query_field_map m
  JOIN (SELECT theme_id, MIN(role_code) AS r
          FROM lg_query_field_map
         GROUP BY theme_id) pick
    ON pick.theme_id = m.theme_id AND pick.r = m.role_code
 WHERE NOT EXISTS (SELECT 1 FROM lg_query_field_map x
                    WHERE x.theme_id = m.theme_id
                      AND x.role_code = '系统管理员'
                      AND x.field_code = m.field_code);

-- ---------------------------------------------------------------------
-- 4) 验证
-- ---------------------------------------------------------------------
SELECT t.theme_name AS 主题,
       a.role_code  AS 角色,
       CASE a.data_scope WHEN 1 THEN '仅本人'
                         WHEN 2 THEN '本部门'
                         WHEN 3 THEN '全校' END AS 数据范围,
       COUNT(m.map_id) AS 字段数
  FROM lg_query_theme t
  JOIN lg_query_auth a ON a.theme_id = t.theme_id AND a.auth_status = 1
  LEFT JOIN lg_query_field_map m ON m.theme_id = a.theme_id AND m.role_code = a.role_code
 GROUP BY t.theme_id, t.theme_name, a.role_code, a.data_scope
 ORDER BY t.theme_id,
          FIELD(a.role_code, '学生', '教职工', '后勤员工', '部门管理员', '系统管理员');
