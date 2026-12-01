-- =====================================================================
-- 建表结果验证（只读，不会改动任何数据）
-- 执行方式：全选 → 执行(F8)。SELECT 不需要变更确认，直接出结果。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0) 一屏汇总：三个关键数字同时返回
--    预期：表数量 35 / 外键数量 60 / 字符集异常表数 0
-- ---------------------------------------------------------------------
SELECT
  (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = 'logistics_mgmt')                          AS 表数量,
  (SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = 'logistics_mgmt'
      AND REFERENCED_TABLE_NAME IS NOT NULL)                        AS 外键数量,
  (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = 'logistics_mgmt'
      AND TABLE_COLLATION NOT LIKE 'utf8mb4%')                      AS 字符集异常表数;

-- ---------------------------------------------------------------------
-- 1) 表数量：预期 35
-- ---------------------------------------------------------------------
SELECT COUNT(*) AS 表数量
  FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = 'logistics_mgmt';

-- ---------------------------------------------------------------------
-- 2) 外键数量：预期 60
--    如果小于 60，看下一条按表统计，就知道哪张表缺
-- ---------------------------------------------------------------------
SELECT COUNT(*) AS 外键数量
  FROM information_schema.KEY_COLUMN_USAGE
 WHERE TABLE_SCHEMA = 'logistics_mgmt'
   AND REFERENCED_TABLE_NAME IS NOT NULL;

-- ---------------------------------------------------------------------
-- 3) 按表统计外键条数（和字典核对用）
--    预期合计 60；lg_person 应为 0（它是被引用方），
--    lg_dorm_checkin / lg_dorm_checkout 各 4 条
-- ---------------------------------------------------------------------
SELECT TABLE_NAME AS 表名, COUNT(*) AS 外键数
  FROM information_schema.KEY_COLUMN_USAGE
 WHERE TABLE_SCHEMA = 'logistics_mgmt'
   AND REFERENCED_TABLE_NAME IS NOT NULL
 GROUP BY TABLE_NAME
 ORDER BY 外键数 DESC, 表名;

-- ---------------------------------------------------------------------
-- 4) 字符集：预期返回 0 行（全部都是 utf8mb4）
--    有返回值说明那几张表字符集不对
-- ---------------------------------------------------------------------
SELECT TABLE_NAME AS 表名, TABLE_COLLATION AS 字符集
  FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = 'logistics_mgmt'
   AND TABLE_COLLATION NOT LIKE 'utf8mb4%';

-- ---------------------------------------------------------------------
-- 5) 抽查多外键表 lg_vehicle_schedule：预期 5 条
--    route_id / vehicle_id / driver_id / approver_id / creator_id
--    注意：KEY_COLUMN_USAGE 里唯一索引也会占行（REFERENCED_TABLE_NAME 为 NULL），
--    所以必须加上 AND REFERENCED_TABLE_NAME IS NOT NULL 才能只筛出外键。
-- ---------------------------------------------------------------------
SELECT CONSTRAINT_NAME AS 约束名, COLUMN_NAME AS 本表字段,
       REFERENCED_TABLE_NAME AS 引用表, REFERENCED_COLUMN_NAME AS 引用字段
  FROM information_schema.KEY_COLUMN_USAGE
 WHERE TABLE_SCHEMA = 'logistics_mgmt'
   AND TABLE_NAME = 'lg_vehicle_schedule'
   AND REFERENCED_TABLE_NAME IS NOT NULL
 ORDER BY COLUMN_NAME;

-- ---------------------------------------------------------------------
-- 6) 表清单（35 行，确认没有漏建、没有多余的旧表）
-- ---------------------------------------------------------------------
SELECT TABLE_NAME AS 表名, ENGINE AS 引擎, TABLE_ROWS AS 行数
  FROM information_schema.TABLES
 WHERE TABLE_SCHEMA = 'logistics_mgmt'
 ORDER BY TABLE_NAME;
