-- 仅新增配置，不修改表结构、不覆盖原有收费标准。
-- 600元/年、5元/次仅为演示标准，执行前请按学校批准价格修改。
-- 由当前库中的财务人员/系统管理员记为创建人；不存在时不插入。
START TRANSACTION;
SET @parking_creator = (
    SELECT person_id FROM lg_person
    WHERE department LIKE '%财务室%' OR person_category = '系统管理员'
    ORDER BY person_id LIMIT 1
);

INSERT INTO lg_fee_standard
    (charge_item, vehicle_type, billing_unit, unit_price, free_minutes, effective_from, status, created_by, remark)
SELECT '校内停车包年', '校内车辆', '年', 600.00, 0, CURRENT_DATE, 1, @parking_creator,
       '教职工包年演示价，缴清日起一年；请按学校标准调整'
WHERE @parking_creator IS NOT NULL AND NOT EXISTS (
    SELECT 1 FROM lg_fee_standard WHERE charge_item = '校内停车包年' AND vehicle_type = '校内车辆'
);

INSERT INTO lg_fee_standard
    (charge_item, vehicle_type, billing_unit, unit_price, free_minutes, effective_from, status, created_by, remark)
SELECT '校内停车单次', '校内车辆', '次', 5.00, 0, CURRENT_DATE, 1, @parking_creator,
       '教职工按次演示价，每次入校单独开单；请按学校标准调整'
WHERE @parking_creator IS NOT NULL AND NOT EXISTS (
    SELECT 1 FROM lg_fee_standard WHERE charge_item = '校内停车单次' AND vehicle_type = '校内车辆'
);
COMMIT;

SELECT standard_id, charge_item, unit_price, billing_unit, status
FROM lg_fee_standard WHERE charge_item IN ('校内停车包年', '校内停车单次');
