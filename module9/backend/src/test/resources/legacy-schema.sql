-- ========================================
-- 校园实验室设备预约系统 - 数据库初始化脚本
-- ========================================

CREATE DATABASE IF NOT EXISTS lab_reservation
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE lab_reservation;

-- 用户表
CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(50)  NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,
    real_name   VARCHAR(50)  NOT NULL,
    email       VARCHAR(100) NOT NULL,
    phone       VARCHAR(20)  NOT NULL,
    avatar      VARCHAR(255) DEFAULT NULL,
    role        VARCHAR(20)  NOT NULL DEFAULT 'student' COMMENT 'admin/teacher/student',
    department  VARCHAR(100) NOT NULL DEFAULT '',
    student_id  VARCHAR(50)  DEFAULT NULL,
    credit_score INT         NOT NULL DEFAULT 100,
    status      VARCHAR(20)  NOT NULL DEFAULT 'active' COMMENT 'active/pending/disabled',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_username (username),
    INDEX idx_role (role),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 用户审核记录表
CREATE TABLE IF NOT EXISTS user_review_record (
    id           BIGINT       AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT       NOT NULL,
    reviewer_id  BIGINT       NOT NULL,
    action       VARCHAR(20)  NOT NULL COMMENT 'approve/reject',
    comment      VARCHAR(500) DEFAULT NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_review_user (user_id),
    INDEX idx_user_review_reviewer (reviewer_id),
    INDEX idx_user_review_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 实验室表
CREATE TABLE IF NOT EXISTS lab (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    location        VARCHAR(200) NOT NULL,
    building        VARCHAR(100) NOT NULL,
    floor           INT          NOT NULL,
    room_number     VARCHAR(20)  NOT NULL,
    manager_id      BIGINT       NOT NULL,
    capacity        INT          NOT NULL DEFAULT 0,
    open_time       VARCHAR(10)  NOT NULL DEFAULT '08:00',
    close_time      VARCHAR(10)  NOT NULL DEFAULT '22:00',
    description     TEXT         DEFAULT NULL,
    image           VARCHAR(255) DEFAULT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'open' COMMENT 'open/closed/maintenance',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_status (status),
    INDEX idx_manager (manager_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 设备表
CREATE TABLE IF NOT EXISTS equipment (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    model           VARCHAR(100) NOT NULL DEFAULT '',
    serial_number   VARCHAR(100) NOT NULL DEFAULT '',
    category        VARCHAR(50)  NOT NULL DEFAULT '其他',
    lab_id          BIGINT       NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'available' COMMENT 'available/in-use/maintenance/scrapped',
    description     TEXT         DEFAULT NULL,
    image           VARCHAR(255) DEFAULT NULL,
    manufacturer    VARCHAR(100) DEFAULT NULL,
    purchase_date   DATE         DEFAULT NULL,
    value           DECIMAL(12,2) DEFAULT NULL,
    manual_url      VARCHAR(255) DEFAULT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_lab (lab_id),
    INDEX idx_category (category),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 预约表
CREATE TABLE IF NOT EXISTS reservation (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    equipment_id    BIGINT       NOT NULL,
    date            DATE         NOT NULL,
    start_time      VARCHAR(10)  NOT NULL,
    end_time        VARCHAR(10)  NOT NULL,
    purpose         VARCHAR(500) NOT NULL,
    participants    INT          NOT NULL DEFAULT 1,
    remark          VARCHAR(500) DEFAULT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT 'pending/approved/rejected/cancelled/completed/in-use',
    active_slot_lock TINYINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('pending', 'approved', 'in-use') THEN 1 ELSE NULL END
    ) STORED COMMENT '活跃预约并发冲突锁',
    reviewer_id     BIGINT       DEFAULT NULL,
    review_comment  VARCHAR(500) DEFAULT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_reservation_active_slot (equipment_id, date, start_time, end_time, active_slot_lock),
    INDEX idx_user (user_id),
    INDEX idx_equipment (equipment_id),
    INDEX idx_date (date),
    INDEX idx_status (status),
    INDEX idx_equipment_date (equipment_id, date, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 预约规则表
CREATE TABLE IF NOT EXISTS reservation_rule (
    id                      BIGINT       AUTO_INCREMENT PRIMARY KEY,
    name                    VARCHAR(100) NOT NULL,
    equipment_id            BIGINT       DEFAULT NULL,
    lab_id                  BIGINT       DEFAULT NULL,
    target_role             VARCHAR(20)  NOT NULL DEFAULT 'all' COMMENT 'all/teacher/student',
    max_duration            INT          NOT NULL DEFAULT 4 COMMENT '最大预约时长(小时)',
    max_advance_days        INT          NOT NULL DEFAULT 14 COMMENT '最大提前预约天数',
    min_cancel_hours        INT          NOT NULL DEFAULT 24 COMMENT '最少提前取消小时数',
    max_active_reservations INT          NOT NULL DEFAULT 3 COMMENT '最大活跃预约数',
    priority                INT          NOT NULL DEFAULT 0 COMMENT '优先级，数字越大优先级越高',
    min_credit_score        INT          NOT NULL DEFAULT 0 COMMENT '最低信用分要求',
    enabled                 TINYINT(1)   NOT NULL DEFAULT 1,
    created_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_equipment (equipment_id),
    INDEX idx_lab (lab_id),
    INDEX idx_enabled (enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 使用记录表
CREATE TABLE IF NOT EXISTS usage_record (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    reservation_id  BIGINT       NOT NULL,
    equipment_id    BIGINT       NOT NULL,
    user_id         BIGINT       NOT NULL,
    check_in_time   DATETIME     DEFAULT NULL,
    check_out_time  DATETIME     DEFAULT NULL,
    actual_usage    VARCHAR(50)  DEFAULT NULL,
    `condition`     VARCHAR(20)  NOT NULL DEFAULT 'normal' COMMENT 'normal/damaged/lost',
    remark          VARCHAR(500) DEFAULT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_reservation (reservation_id),
    INDEX idx_equipment (equipment_id),
    INDEX idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 信用记录表
CREATE TABLE IF NOT EXISTS credit_record (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT       NOT NULL,
    `change`    INT          NOT NULL COMMENT '积分变动值',
    reason      VARCHAR(200) NOT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 订单事件表 (时间线)
CREATE TABLE IF NOT EXISTS order_event (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    reservation_id  BIGINT       NOT NULL,
    user_id         BIGINT       NOT NULL COMMENT '通知接收用户(预约所属用户)',
    action          VARCHAR(50)  NOT NULL,
    operator        VARCHAR(50)  NOT NULL,
    comment         VARCHAR(500) DEFAULT NULL,
    timestamp       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at         DATETIME     DEFAULT NULL COMMENT 'DEPRECATED - 实际已读状态在 notification.read_at',
    INDEX idx_reservation (reservation_id),
    INDEX idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 通知投递表
CREATE TABLE IF NOT EXISTS notification (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    event_id        BIGINT       NOT NULL,
    user_id         BIGINT       NOT NULL,
    reservation_id  BIGINT       NOT NULL,
    type            VARCHAR(20)  NOT NULL COMMENT 'reservation/review/usage/system',
    title           VARCHAR(100) NOT NULL,
    content         VARCHAR(500) NOT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at         DATETIME     DEFAULT NULL,
    UNIQUE KEY uk_notification_event_user (event_id, user_id),
    INDEX idx_notification_user_created (user_id, created_at),
    INDEX idx_notification_user_read (user_id, read_at),
    INDEX idx_notification_user_type (user_id, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 通知订阅表
CREATE TABLE IF NOT EXISTS notification_subscription (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    event_type      VARCHAR(50)  NOT NULL,
    enabled         TINYINT(1)   NOT NULL DEFAULT 0,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_notification_subscription_user_event (user_id, event_type),
    INDEX idx_notification_subscription_user_enabled (user_id, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
