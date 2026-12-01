-- Apply once only after backup and DBA approval; existing arrival records are not mapped automatically.
ALTER TABLE lib_reserve ADD COLUMN hold_barcode VARCHAR(20) NULL COMMENT '预约保留的副本条码';
