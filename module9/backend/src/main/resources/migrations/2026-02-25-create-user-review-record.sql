-- ========================================
-- 创建用户注册审核记录表（幂等）
-- 用于追踪管理员对注册用户的审核动作与备注
-- ========================================

CREATE TABLE IF NOT EXISTS user_review_record (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL COMMENT '被审核用户ID',
    reviewer_id BIGINT NOT NULL COMMENT '审核管理员ID',
    action VARCHAR(20) NOT NULL COMMENT '审核动作: approve/reject',
    comment VARCHAR(500) NULL COMMENT '审核备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审核时间',
    INDEX idx_user_id (user_id),
    INDEX idx_reviewer_id (reviewer_id),
    INDEX idx_created_at (created_at)
) COMMENT='用户注册审核记录';
