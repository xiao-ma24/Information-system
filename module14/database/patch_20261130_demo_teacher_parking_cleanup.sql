-- 清理吴建国（person 12）遗留的临时停车账单：该账号只应有包年账单
DELETE FROM lg_payment_bill
 WHERE charge_id IN (
   SELECT charge_id FROM lg_charge_bill
    WHERE person_id = 12 AND source_type IN ('PARKING', 'PARK_ENTRY'));

DELETE FROM lg_charge_bill
 WHERE person_id = 12 AND source_type IN ('PARKING', 'PARK_ENTRY');

SELECT charge_id, bill_no, charge_item, amount, charge_status
  FROM lg_charge_bill WHERE person_id = 12 ORDER BY charge_id;
