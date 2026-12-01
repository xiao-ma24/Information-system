-- Apply after 2026-11-21-venue-reservations.sql. No business data is changed.
CREATE TABLE IF NOT EXISTS reschedule_request (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 reservation_id BIGINT NOT NULL,
 applicant_id BIGINT NOT NULL,
 owner_id BIGINT NOT NULL,
 old_lab_id BIGINT NOT NULL,
 old_equipment_id BIGINT NULL,
 old_date DATE NOT NULL,
 old_start_time VARCHAR(10) NOT NULL,
 old_end_time VARCHAR(10) NOT NULL,
 lab_id BIGINT NOT NULL,
 equipment_id BIGINT NULL,
 date DATE NOT NULL,
 start_time VARCHAR(10) NOT NULL,
 end_time VARCHAR(10) NOT NULL,
 reason VARCHAR(500) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'pending',
 reviewer_id BIGINT NULL,
 review_comment VARCHAR(500) NULL,
 reviewed_at DATETIME NULL,
 active_request_lock TINYINT GENERATED ALWAYS AS(CASE WHEN status='pending' THEN 1 ELSE NULL END) STORED,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 UNIQUE KEY uk_reschedule_pending(reservation_id,active_request_lock),
 INDEX idx_reschedule_owner(owner_id,created_at),
 INDEX idx_reschedule_review(status,created_at),
 CHECK(status IN ('pending','approved','rejected','withdrawn','obsolete'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS equipment_config (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 equipment_id BIGINT NOT NULL,
 os VARCHAR(100) NULL,
 software TEXT NULL,
 spec TEXT NULL,
 remark VARCHAR(500) NULL,
 updated_by BIGINT NOT NULL,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 UNIQUE KEY uk_config_equipment(equipment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS equipment_state_record (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 equipment_id BIGINT NOT NULL,
 from_status VARCHAR(20) NOT NULL,
 to_status VARCHAR(20) NOT NULL,
 reason VARCHAR(500) NOT NULL,
 operator_id BIGINT NOT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_state_equipment(equipment_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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