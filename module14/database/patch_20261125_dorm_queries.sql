-- =====================================================================
-- 修正「住宿信息查询」主题
--
-- 问题：原来配的取数表是 lg_dorm_checkin（入住记录），
--       实际业务要查的是「住宿 / 退宿申请的进度」，应该取 lg_dorm_apply。
--
-- 在 DMS 的 SQLConsole 里执行本脚本，然后刷新前端页面即可，
-- 后端不需要重启（主题是每次查询时实时读库的）。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1) 改主题：编码、名称、取数表、允许条件、排序
-- ---------------------------------------------------------------------
UPDATE lg_query_theme
   SET theme_code       = 'dorm_apply_progress',
       theme_name       = '住宿申请进度查询',
       source_table     = 'lg_dorm_apply',
       condition_fields = 'apply_no,applicant_id,approve_status',
       order_clause     = 'created_at DESC'
 WHERE theme_code = 'dorm_checkin';

-- ---------------------------------------------------------------------
-- 2) 重建字段映射
--    原字段 person_id / bed_id 在申请表里含义不对（申请表用的是 applicant_id）
-- ---------------------------------------------------------------------
DELETE FROM lg_query_field_map
 WHERE theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress');

-- 部门管理员：看得到全部关键字段
INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no) VALUES
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '部门管理员', 'apply_no',        1, NULL, 1),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '部门管理员', 'apply_type',      1, NULL, 2),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '部门管理员', 'applicant_id',    1, NULL, 3),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '部门管理员', 'department',      1, NULL, 4),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '部门管理员', 'semester',        1, NULL, 5),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '部门管理员', 'approve_status',  1, NULL, 6),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '部门管理员', 'bed_id',          1, NULL, 7),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '部门管理员', 'approve_opinion', 1, NULL, 8),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '部门管理员', 'created_at',      1, NULL, 9);

-- 学生：只能看自己的申请，字段少一些
INSERT INTO lg_query_field_map (theme_id, role_code, field_code, visible_type, mask_rule, sort_no) VALUES
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '学生', 'apply_no',       1, NULL, 1),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '学生', 'apply_type',     1, NULL, 2),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '学生', 'approve_status', 1, NULL, 3),
 ((SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress'), '学生', 'created_at',     1, NULL, 4);

-- ---------------------------------------------------------------------
-- 3) 给学生也开这个主题的授权（数据范围：仅本人）
-- ---------------------------------------------------------------------
INSERT INTO lg_query_auth (theme_id, role_code, dept_code, data_scope, auth_status, created_by)
SELECT t.theme_id, '学生', NULL, 1, 1, 7
  FROM lg_query_theme t
 WHERE t.theme_code = 'dorm_apply_progress'
   AND NOT EXISTS (
       SELECT 1 FROM lg_query_auth a
        WHERE a.theme_id = t.theme_id AND a.role_code = '学生'
   );

-- ---------------------------------------------------------------------
-- 4) 验证
-- ---------------------------------------------------------------------
SELECT theme_id, theme_code, theme_name, source_table, condition_fields, order_clause
  FROM lg_query_theme
 WHERE theme_code = 'dorm_apply_progress';

SELECT a.role_code, a.data_scope, COUNT(m.map_id) AS 字段数
  FROM lg_query_auth a
  LEFT JOIN lg_query_field_map m ON m.theme_id = a.theme_id AND m.role_code = a.role_code
 WHERE a.theme_id = (SELECT theme_id FROM lg_query_theme WHERE theme_code = 'dorm_apply_progress')
 GROUP BY a.role_code, a.data_scope;
