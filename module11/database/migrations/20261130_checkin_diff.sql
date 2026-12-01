-- 到货验收差异单
CREATE TABLE IF NOT EXISTS lib_checkin_diff (
  diff_no       VARCHAR(20)  NOT NULL,
  order_no      VARCHAR(20)  NOT NULL,
  isbn          VARCHAR(20)  NULL,
  order_isbn    VARCHAR(20)  NULL,
  title         VARCHAR(200) NULL,
  order_title   VARCHAR(200) NULL,
  qty           INT          NOT NULL DEFAULT 0,
  diff_type     CHAR(2)      NOT NULL COMMENT '01 ISBN不符 02 书名不符 03 数量超出',
  remark        VARCHAR(500) NULL,
  handle_status TINYINT      NOT NULL DEFAULT 0 COMMENT '0待处理 1退货 2换货 3已处理',
  create_by     VARCHAR(40)  NOT NULL DEFAULT '',
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (diff_no),
  KEY idx_diff_order (order_no),
  KEY idx_diff_status (handle_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
