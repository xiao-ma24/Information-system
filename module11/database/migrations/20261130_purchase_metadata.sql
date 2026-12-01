-- 采购订单补充责任者、出版信息
ALTER TABLE lib_purchase_order
  ADD COLUMN order_author VARCHAR(100) NOT NULL DEFAULT '' AFTER order_title,
  ADD COLUMN order_publisher VARCHAR(100) NOT NULL DEFAULT '' AFTER order_author,
  ADD COLUMN order_publish_info VARCHAR(200) NULL AFTER order_publisher;
