-- Local isolated test database only. Verify columns/tables absent before applying.
-- Cloud database requires DBA backup and review first.
ALTER TABLE lib_lit_query
  ADD COLUMN lit_title VARCHAR(200) NULL COMMENT '文献题名',
  ADD COLUMN doi VARCHAR(100) NULL COMMENT 'DOI';

ALTER TABLE lib_grad_review
  ADD COLUMN thesis_file VARCHAR(200) NULL COMMENT '论文附件存储相对路径';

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
