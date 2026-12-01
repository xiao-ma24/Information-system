-- 清理演示用临时车（京Z88888）及其账单、支付、入离场记录
DELETE FROM lg_payment_bill
 WHERE charge_id IN (
   SELECT charge_id FROM lg_charge_bill
    WHERE source_type = 'PARK_ENTRY'
      AND source_id IN (SELECT parking_id FROM lg_parking_record WHERE plate_no = '京Z88888'));

DELETE FROM lg_charge_bill
 WHERE source_type = 'PARK_ENTRY'
   AND source_id IN (SELECT parking_id FROM lg_parking_record WHERE plate_no = '京Z88888');

DELETE FROM lg_parking_record WHERE plate_no = '京Z88888';

DELETE FROM lg_charge_bill
 WHERE source_type = 'PARK_ANNUAL'
   AND source_id IN (SELECT permit_id FROM lg_parking_permit WHERE plate_no = '京Z88888');

DELETE FROM lg_parking_permit WHERE plate_no = '京Z88888';

-- 误生成的 0 元停车账单一并清理
DELETE FROM lg_charge_bill WHERE source_type = 'PARK_ENTRY' AND amount = 0;
