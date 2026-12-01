-- 第11组业务规范化表（承载真实流程；总表5张宽表保留作对外口径）
-- 审计块统一：create_by/create_time/update_by/update_time/is_deleted
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS lib_user (
  user_id INT AUTO_INCREMENT PRIMARY KEY,
  account VARCHAR(40) NOT NULL,
  user_name VARCHAR(40) NOT NULL,
  user_type TINYINT NOT NULL COMMENT '1读者 2馆员',
  is_admin TINYINT NOT NULL DEFAULT 0 COMMENT '1管理员',
  bind_id VARCHAR(20) NULL COMMENT '学号/工号，唯一',
  password_hash VARCHAR(128) NOT NULL,
  salt VARCHAR(32) NOT NULL,
  status TINYINT NOT NULL DEFAULT 1,
  last_login DATETIME NULL,
  UNIQUE KEY uk_user_account (account),
  UNIQUE KEY uk_user_bind (bind_id),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录用户';

CREATE TABLE IF NOT EXISTS lib_reader (
  reader_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  student_id CHAR(20) NULL,
  emp_id CHAR(10) NULL,
  type_id INT NOT NULL COMMENT '1本科2研究生3教师4职工5校外6其他',
  temp_flag TINYINT NOT NULL DEFAULT 0,
  card_status TINYINT NOT NULL DEFAULT 0 COMMENT '0正常1冻结2挂失3注销',
  UNIQUE KEY uk_reader_student (student_id),
  UNIQUE KEY uk_reader_emp (emp_id),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='读者档案';

CREATE TABLE IF NOT EXISTS lib_book (
  book_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  isbn VARCHAR(20) NOT NULL,
  reader_title VARCHAR(200) NOT NULL,
  author VARCHAR(100) NOT NULL DEFAULT '',
  publisher VARCHAR(100) NOT NULL DEFAULT '',
  class_no VARCHAR(20) NOT NULL DEFAULT 'Z',
  subject VARCHAR(100) NOT NULL DEFAULT '',
  UNIQUE KEY uk_book_isbn (isbn),
  KEY idx_book_class (class_no),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='书目';

CREATE TABLE IF NOT EXISTS lib_borrow (
  borrow_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  borrow_no VARCHAR(20) NOT NULL,
  reader_id BIGINT NOT NULL,
  barcode VARCHAR(20) NOT NULL,
  borrow_date DATETIME NOT NULL,
  due_date DATE NOT NULL,
  return_date DATETIME NULL,
  renew_count TINYINT NOT NULL DEFAULT 0,
  borrow_status TINYINT NOT NULL DEFAULT 0 COMMENT '0借出1已还2超期3遗失',
  UNIQUE KEY uk_borrow_no (borrow_no),
  KEY idx_borrow_reader (reader_id, borrow_status),
  CONSTRAINT fk_borrow_reader FOREIGN KEY (reader_id) REFERENCES lib_reader (reader_id),
  CONSTRAINT fk_borrow_item FOREIGN KEY (barcode) REFERENCES lib_book_item (barcode),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='借阅记录';

CREATE TABLE IF NOT EXISTS lib_reserve (
  reserve_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  reserve_no VARCHAR(20) NOT NULL,
  reader_id BIGINT NOT NULL,
  book_id BIGINT NOT NULL,
  reserve_date DATETIME NOT NULL,
  reserve_status TINYINT NOT NULL DEFAULT 0 COMMENT '0有效1到书2已借3过期4取消',
  hold_until DATETIME NULL,
  hold_barcode VARCHAR(20) NULL COMMENT '预约保留的副本条码',
  UNIQUE KEY uk_reserve_no (reserve_no),
  KEY idx_reserve_reader (reader_id),
  CONSTRAINT fk_reserve_reader FOREIGN KEY (reader_id) REFERENCES lib_reader (reader_id),
  CONSTRAINT fk_reserve_book FOREIGN KEY (book_id) REFERENCES lib_book (book_id),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预约记录';

CREATE TABLE IF NOT EXISTS lib_sequence (
  sequence_key VARCHAR(20) NOT NULL PRIMARY KEY,
  sequence_value BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Daily business number allocation';

CREATE TABLE IF NOT EXISTS lib_fine (
  fine_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  fine_no VARCHAR(20) NOT NULL,
  borrow_id BIGINT NULL,
  reader_id BIGINT NOT NULL,
  fine_type TINYINT NOT NULL COMMENT '1超期2遗失3损坏',
  fine_amount DECIMAL(18,2) NOT NULL,
  pay_status TINYINT NOT NULL DEFAULT 0 COMMENT '0未缴1已缴2减免',
  pay_time DATETIME NULL,
  UNIQUE KEY uk_fine_no (fine_no),
  KEY idx_fine_reader (reader_id, pay_status),
  CONSTRAINT fk_fine_reader FOREIGN KEY (reader_id) REFERENCES lib_reader (reader_id),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='罚款记录';

CREATE TABLE IF NOT EXISTS lib_seat_zone (
  zone_id VARCHAR(20) PRIMARY KEY,
  zone_name VARCHAR(50) NOT NULL,
  floor INT NOT NULL DEFAULT 1,
  seat_total INT NOT NULL DEFAULT 0,
  open_time VARCHAR(20) NOT NULL DEFAULT '08:00-22:00',
  zone_status TINYINT NOT NULL DEFAULT 1,
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='阅览区域';

CREATE TABLE IF NOT EXISTS lib_room (
  room_id VARCHAR(20) PRIMARY KEY,
  room_no VARCHAR(20) NOT NULL COMMENT '逻辑引用第14组房间',
  capacity INT NOT NULL,
  need_approval TINYINT NOT NULL DEFAULT 1,
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='研修间';

CREATE TABLE IF NOT EXISTS lib_seat (
  seat_id VARCHAR(20) PRIMARY KEY,
  zone_id VARCHAR(20) NOT NULL,
  seat_type INT NOT NULL DEFAULT 1 COMMENT '1普通2考研专用',
  seat_status TINYINT NOT NULL DEFAULT 0 COMMENT '0空闲1已预约2占用3暂离4停用5维修',
  disable_reason VARCHAR(100) NULL,
  KEY idx_seat_zone (zone_id, seat_status),
  CONSTRAINT fk_seat_zone FOREIGN KEY (zone_id) REFERENCES lib_seat_zone (zone_id),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='座位台账';

CREATE TABLE IF NOT EXISTS lib_seat_booking (
  booking_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  booking_no VARCHAR(20) NULL,
  room_apply_no VARCHAR(20) NULL,
  student_id CHAR(20) NOT NULL,
  seat_id VARCHAR(20) NULL,
  room_id VARCHAR(20) NULL,
  booking_type INT NOT NULL DEFAULT 1 COMMENT '1座位2研修间',
  booking_source INT NOT NULL DEFAULT 2,
  booking_status TINYINT NOT NULL DEFAULT 0 COMMENT '0待签到1使用中2已完成3取消4超时5违约',
  use_date DATE NOT NULL,
  start_at TINYINT NOT NULL COMMENT '开始整点',
  end_at TINYINT NOT NULL COMMENT '结束整点',
  hold_expire_at DATETIME NULL,
  checkin_at DATETIME NULL,
  leave_at DATETIME NULL,
  leave_limit_min INT NOT NULL DEFAULT 30,
  checkout_at DATETIME NULL,
  used_minutes INT NOT NULL DEFAULT 0,
  purpose VARCHAR(200) NULL,
  approve_status TINYINT NULL COMMENT '0待审1通过2驳回',
  UNIQUE KEY uk_booking_no (booking_no),
  UNIQUE KEY uk_room_apply_no (room_apply_no),
  KEY idx_booking_student (student_id, booking_status),
  KEY idx_booking_seat_time (seat_id, use_date, booking_status),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='座位与研修间预约';

CREATE TABLE IF NOT EXISTS lib_violation (
  violation_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  violation_no VARCHAR(20) NOT NULL,
  booking_id BIGINT NOT NULL,
  violation_type INT NOT NULL COMMENT '1未签到2暂离超时3逾期未退',
  deduct_score INT NOT NULL,
  handle_status TINYINT NOT NULL DEFAULT 1 COMMENT '1已扣分2申诉中3已撤销',
  appeal_reason VARCHAR(200) NULL,
  review_note VARCHAR(200) NULL,
  UNIQUE KEY uk_violation_no (violation_no),
  UNIQUE KEY uk_violation_idem (booking_id, violation_type),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='违约记录';

CREATE TABLE IF NOT EXISTS lib_reader_credit (
  student_id CHAR(20) PRIMARY KEY,
  credit_score INT NOT NULL DEFAULT 100,
  active_cnt INT NOT NULL DEFAULT 0,
  freeze_until DATETIME NULL,
  violation_total INT NOT NULL DEFAULT 0,
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='读者信用';

CREATE TABLE IF NOT EXISTS lib_recommend (
  rec_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  rec_no VARCHAR(20) NOT NULL,
  reader_id BIGINT NOT NULL,
  isbn VARCHAR(20) NULL,
  reader_title VARCHAR(200) NOT NULL,
  author VARCHAR(100) NOT NULL DEFAULT '',
  publisher VARCHAR(100) NOT NULL DEFAULT '',
  publish_info VARCHAR(200) NULL,
  reason VARCHAR(500) NULL,
  rec_status TINYINT NOT NULL DEFAULT 0 COMMENT '0待审1采纳2不采纳3已到书',
  rec_date DATETIME NOT NULL,
  reviewer VARCHAR(40) NULL,
  review_date DATETIME NULL,
  UNIQUE KEY uk_rec_no (rec_no),
  CONSTRAINT fk_rec_reader FOREIGN KEY (reader_id) REFERENCES lib_reader (reader_id),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='读者荐购';

CREATE TABLE IF NOT EXISTS lib_message (
  msg_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  msg_no VARCHAR(20) NOT NULL,
  reader_id BIGINT NOT NULL,
  msg_type INT NOT NULL COMMENT '1到期2到书3荐购反馈4公告',
  content VARCHAR(500) NOT NULL,
  send_time DATETIME NOT NULL,
  read_status TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_msg_no (msg_no),
  KEY idx_msg_reader (reader_id, read_status),
  CONSTRAINT fk_msg_reader FOREIGN KEY (reader_id) REFERENCES lib_reader (reader_id),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息通知';

CREATE TABLE IF NOT EXISTS lib_purchase_order (
  order_no VARCHAR(50) PRIMARY KEY,
  supplier_id VARCHAR(40) NOT NULL,
  order_date DATE NOT NULL,
  order_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  order_isbn VARCHAR(20) NULL COMMENT '订单书目ISBN；旧订单为空',
  order_title VARCHAR(200) NULL COMMENT '订单书名；旧订单为空',
  order_author VARCHAR(100) NOT NULL DEFAULT '',
  order_publisher VARCHAR(100) NOT NULL DEFAULT '',
  order_publish_info VARCHAR(200) NULL,
  planned_copies INT NULL COMMENT '订购册数；旧订单为空',
  order_status TINYINT NOT NULL DEFAULT 0 COMMENT '0在途1部分2完成',
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购订单';

CREATE TABLE IF NOT EXISTS lib_checkin (
  checkin_no VARCHAR(20) PRIMARY KEY,
  order_no VARCHAR(50) NOT NULL,
  checkin_date DATE NOT NULL,
  copies INT NOT NULL,
  result TINYINT NOT NULL DEFAULT 1,
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='到货验收';

CREATE TABLE IF NOT EXISTS lib_borrow_rule (
  rule_id VARCHAR(40) PRIMARY KEY,
  reader_type INT NOT NULL,
  max_borrow INT NOT NULL,
  loan_days INT NOT NULL,
  renew_limit INT NOT NULL,
  renew_days INT NOT NULL,
  fine_rate DECIMAL(18,2) NOT NULL,
  enabled TINYINT NOT NULL DEFAULT 1,
  UNIQUE KEY uk_rule_type (reader_type),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='借阅规则';

CREATE TABLE IF NOT EXISTS lib_op_log (
  log_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  op_account VARCHAR(40) NOT NULL,
  op_type INT NOT NULL COMMENT '1增2改3删4导出5登录',
  op_time DATETIME NOT NULL,
  op_result INT NOT NULL,
  op_ip VARCHAR(45) NULL,
  biz_no VARCHAR(40) NULL,
  KEY idx_log_time (op_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志（只增不改）';

CREATE TABLE IF NOT EXISTS lib_report_export (
  report_no VARCHAR(20) PRIMARY KEY,
  export_no VARCHAR(20) NOT NULL,
  report_type VARCHAR(20) NOT NULL,
  stat_period VARCHAR(20) NOT NULL,
  export_time DATETIME NOT NULL,
  operator VARCHAR(40) NOT NULL,
  file_path VARCHAR(200) NULL,
  UNIQUE KEY uk_export_no (export_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报表导出留痕';

CREATE TABLE IF NOT EXISTS lib_grad_review (
  review_no VARCHAR(20) PRIMARY KEY,
  student_id CHAR(20) NOT NULL,
  batch VARCHAR(10) NOT NULL,
  thesis_title VARCHAR(200) NULL,
  thesis_status TINYINT NOT NULL DEFAULT 0,
  thesis_file VARCHAR(200) NULL COMMENT '论文附件存储相对路径',
  owe_check TINYINT NOT NULL DEFAULT 0,
  review_result TINYINT NOT NULL DEFAULT 0,
  review_time DATETIME NULL,
  reviewer VARCHAR(40) NULL,
  UNIQUE KEY uk_grad_idem (student_id, batch)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='毕业审核记录';

CREATE TABLE IF NOT EXISTS lib_lit_query (
  query_no VARCHAR(20) PRIMARY KEY,
  applicant VARCHAR(20) NOT NULL,
  demand VARCHAR(500) NOT NULL,
  lit_title VARCHAR(200) NULL COMMENT '文献题名',
  doi VARCHAR(100) NULL COMMENT 'DOI',
  search_resource VARCHAR(200) NULL,
  query_status TINYINT NOT NULL DEFAULT 0 COMMENT '0待受理1检索中2已反馈3已归档',
  feedback_time DATETIME NULL,
  operator VARCHAR(40) NULL,
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文献查询工单';

CREATE TABLE IF NOT EXISTS lib_thesis_verify (
  verify_no VARCHAR(20) PRIMARY KEY,
  ACH_NO CHAR(16) NOT NULL,
  ACH_TITLE VARCHAR(300) NOT NULL,
  compare_db VARCHAR(100) NULL,
  verify_result TINYINT NOT NULL DEFAULT 0 COMMENT '0待核验1真实2存疑',
  evidence VARCHAR(500) NULL,
  verify_time DATETIME NULL,
  UNIQUE KEY uk_ach_no (ACH_NO),
  create_by VARCHAR(40) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(40) NULL,
  update_time DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  is_deleted TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='论文核验记录';

CREATE TABLE IF NOT EXISTS lib_role_perm (
  role VARCHAR(20) NOT NULL,
  perm_key VARCHAR(40) NOT NULL,
  perm_name VARCHAR(60) NOT NULL,
  enabled TINYINT NOT NULL DEFAULT 1,
  PRIMARY KEY (role, perm_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色功能权限开关（admin恒有全部权限）';

INSERT IGNORE INTO lib_role_perm(role, perm_key, perm_name, enabled) VALUES
('staff','rec.review','荐购审核',1),
('staff','purchase.manage','采购与验收',1),
('staff','fine.pay','罚款收缴登记',1),
('staff','fine.waive','罚款减免',1),
('staff','seat.room.review','研修间审批',1),
('staff','seat.violation.review','违约申诉复核',1),
('staff','seat.manage','座位资源管理',1),
('staff','desk.lit','文献工单处理',1),
('staff','desk.grad','毕业审核',1),
('staff','desk.thesis','论文核验',1),
('staff','holdings.manage','馆藏维护',1),
('staff','report.export','报表导出',1);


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
