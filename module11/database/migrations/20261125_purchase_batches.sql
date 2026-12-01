-- Apply once to an existing library_mgmt_test after verifying the three columns are absent.
-- Existing rows are intentionally left NULL: historical quantities cannot be inferred.
-- Do not run against the shared cloud database before backup and integration review.
ALTER TABLE lib_purchase_order
  ADD COLUMN order_isbn VARCHAR(20) NULL COMMENT '订单书目ISBN；旧订单为空',
  ADD COLUMN order_title VARCHAR(200) NULL COMMENT '订单书名；旧订单为空',
  ADD COLUMN planned_copies INT NULL COMMENT '订购册数；旧订单为空';
