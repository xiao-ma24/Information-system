-- =====================================================================
-- 补充跨部门排班数据
--
-- 目的：现有演示排班全部集中在物业服务中心，导致「后勤员工只看本部门」
--       这条规则在页面上看不出差别。补几个其他部门的排班，
--       这样李娜（物业）看到 3 条、孙丽（部门管理员）看到 6 条。
-- =====================================================================

-- 陈刚：饮食中心，2026-11-24 早班
INSERT INTO lg_schedule
    (person_id, work_date, shift_type, start_time, end_time, work_area, schedule_status, creator_id)
SELECT 5, '2026-11-24', '早班', '06:00:00', '14:00:00', '第一食堂后厨', 1, 7
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM lg_schedule
                    WHERE person_id = 5 AND work_date = '2026-11-24' AND shift_type = '早班');

-- 刘洋：车辆管理中心，2026-11-24 早班
INSERT INTO lg_schedule
    (person_id, work_date, shift_type, start_time, end_time, work_area, schedule_status, creator_id)
SELECT 6, '2026-11-24', '早班', '07:00:00', '12:00:00', '校本部—沙河校区', 1, 7
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM lg_schedule
                    WHERE person_id = 6 AND work_date = '2026-11-24' AND shift_type = '早班');

-- 王秀英：运行保障中心，2026-11-25 中班
INSERT INTO lg_schedule
    (person_id, work_date, shift_type, start_time, end_time, work_area, schedule_status, creator_id)
SELECT 13, '2026-11-25', '中班', '12:00:00', '18:00:00', '校本部水电表抄录', 0, 7
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM lg_schedule
                    WHERE person_id = 13 AND work_date = '2026-11-25' AND shift_type = '中班');

-- 验证：按部门分布
SELECT p.department AS 部门, COUNT(*) AS 排班数,
       GROUP_CONCAT(CONCAT(p.name, '(', s.work_date, ' ', s.shift_type, ')')
                    ORDER BY s.work_date SEPARATOR '、') AS 明细
  FROM lg_schedule s
  JOIN lg_person p ON p.person_id = s.person_id
 GROUP BY p.department
 ORDER BY 排班数 DESC;
