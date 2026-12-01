-- 停车计费口径调整：由「按次」改为「按时」，并修正赵敏岗位
-- 参考北京高校校园临时停车通行做法：小型车 5 元/小时、15 分钟免费、24 小时封顶。
UPDATE lg_fee_standard SET status = 0
 WHERE charge_item = '校内停车单次';

INSERT INTO lg_fee_standard
    (charge_item, vehicle_type, billing_unit, unit_price, free_minutes, effective_from, status, created_by, remark)
SELECT '校内停车计时', '校内车辆', '小时', 5.00, 15, CURRENT_DATE, 1,
       (SELECT person_id FROM lg_person WHERE department LIKE '%财务室%' ORDER BY person_id LIMIT 1),
       '临时车计时收费：5 元/小时，15 分钟免费，24 小时封顶（演示价）'
 WHERE NOT EXISTS (SELECT 1 FROM lg_fee_standard
                    WHERE charge_item = '校内停车计时' AND vehicle_type = '校内车辆');

-- 赵敏：物业服务中心负责人，不是普通宿管员
UPDATE lg_person SET department = '物业服务中心', position = '负责人'
 WHERE person_code = '1004';
