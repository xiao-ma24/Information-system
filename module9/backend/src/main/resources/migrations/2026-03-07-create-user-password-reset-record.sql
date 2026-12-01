-- ========================================
-- 创建管理员重置密码审计记录表（幂等）
-- 用于追踪管理员是否通过临时密码/手动密码重置用户密码
-- ========================================

CREATE TABLE IF NOT EXISTS user_password_reset_record (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL COMMENT '被重置密码的用户ID',
    admin_id BIGINT NOT NULL COMMENT '执行重置的管理员ID',
    action VARCHAR(40) NOT NULL COMMENT '操作类型: generated-temp-password/manual-reset-password',
    comment VARCHAR(500) NULL COMMENT '审计备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
    INDEX idx_user_id (user_id),
    INDEX idx_admin_id (admin_id),
    INDEX idx_created_at (created_at)
) COMMENT='管理员重置密码审计记录';