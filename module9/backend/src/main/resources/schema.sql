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
    grade TINYINT DEFAULT NULL,
    booking_permission TINYINT(1) NOT NULL DEFAULT 0,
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
    id               BIGINT       AUTO_INCREMENT PRIMARY KEY,
    lab_code         VARCHAR(50)  DEFAULT NULL COMMENT '实验室编号（对齐固定资产 room_code）',
    asset_room_id    VARCHAR(32)  DEFAULT NULL COMMENT '固定资产房间主键 room_id',
    schedule_room_id VARCHAR(32)  DEFAULT NULL COMMENT '排课系统房间编码 room_id',
    org_id           VARCHAR(20)  DEFAULT NULL COMMENT '学校统一组织编码 org_id',
    name             VARCHAR(100) NOT NULL,
    department      VARCHAR(100) DEFAULT NULL COMMENT '归属学院',
    location        VARCHAR(200) NOT NULL,
    building        VARCHAR(100) NOT NULL,
    floor           INT          NOT NULL,
    room_number     VARCHAR(20)  NOT NULL,
    manager_id      BIGINT       NOT NULL,
    capacity        INT          NOT NULL DEFAULT 0,
    open_time       VARCHAR(10)  NOT NULL DEFAULT '08:00',
    close_time      VARCHAR(10)  NOT NULL DEFAULT '22:00',
    description     TEXT         DEFAULT NULL,
    software_features TEXT       DEFAULT NULL COMMENT '实验室软件环境特征概述',
    image           VARCHAR(255) DEFAULT NULL,
    lab_type        VARCHAR(20)  NOT NULL DEFAULT 'shared',
    status          VARCHAR(20)  NOT NULL DEFAULT 'open' COMMENT 'open/closed/maintenance',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_status (status),
    INDEX idx_manager (manager_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 设备表
CREATE TABLE IF NOT EXISTS equipment (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    asset_id        VARCHAR(32)  DEFAULT NULL COMMENT '固定资产主键 asset_id',
    name            VARCHAR(100) NOT NULL,
    model           VARCHAR(100) NOT NULL DEFAULT '',
    serial_number   VARCHAR(100) NOT NULL DEFAULT '',
    category        VARCHAR(50)  NOT NULL DEFAULT '其他',
    department      VARCHAR(100) DEFAULT NULL COMMENT '采购/归属学院',
    lab_id          BIGINT       DEFAULT NULL COMMENT '所属实验室ID，可空表示待分配设备',
    status          VARCHAR(20)  NOT NULL DEFAULT 'available' COMMENT 'available/in-use/maintenance/scrapped',
    description     TEXT         DEFAULT NULL,
    image           VARCHAR(255) DEFAULT NULL,
    manufacturer    VARCHAR(100) DEFAULT NULL,
    vendor_contact  VARCHAR(50)  DEFAULT NULL COMMENT '厂商售后联系人',
    vendor_phone    VARCHAR(80)  DEFAULT NULL COMMENT '厂商联系电话或邮箱',
    purchase_date   DATE         DEFAULT NULL,
    service_life_years INT       DEFAULT 10 COMMENT '计划服役年限(年)',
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
    lab_id          BIGINT       NOT NULL,
    source_type     VARCHAR(20)  NOT NULL,
    course_name     VARCHAR(100) DEFAULT NULL,
    course_teacher  VARCHAR(50)  DEFAULT NULL,
    week_no         INT          DEFAULT NULL,
    equipment_id    BIGINT       DEFAULT NULL,
    date            DATE         NOT NULL,
    start_time      VARCHAR(10)  NOT NULL,
    end_time        VARCHAR(10)  NOT NULL,
    purpose         VARCHAR(500) NOT NULL,
    participants    INT          NOT NULL DEFAULT 1,
    remark          VARCHAR(500) DEFAULT NULL,
    advisor         VARCHAR(50)  DEFAULT NULL COMMENT '学生预约的指导教师/使用责任人',
    equipment_requirement VARCHAR(500) DEFAULT NULL COMMENT '设备需求说明',
    status          VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT 'pending/approved/rejected/cancelled/completed/in-use',
    active_slot_lock TINYINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('pending', 'approved', 'in-use') THEN 1 ELSE NULL END
    ) STORED COMMENT '活跃预约并发冲突锁',
    reviewer_id     BIGINT       DEFAULT NULL,
    review_comment  VARCHAR(500) DEFAULT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_reservation_active_slot (lab_id, date, start_time, end_time, active_slot_lock),
    INDEX idx_user (user_id),
    INDEX idx_equipment (equipment_id),
    INDEX idx_date (date),
    INDEX idx_status (status),
    INDEX idx_lab_date (lab_id,date,status),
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
    lab_id          BIGINT       NOT NULL,
    equipment_id    BIGINT       DEFAULT NULL,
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
    reservation_id  BIGINT       NOT NULL DEFAULT 0,
    type            VARCHAR(20)  NOT NULL COMMENT 'reservation/review/usage/fault/software/consumable/system',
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

CREATE TABLE IF NOT EXISTS lab_closure (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    lab_id BIGINT NOT NULL,
    start_at DATETIME NOT NULL,
    end_at DATETIME NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'active',
    created_by BIGINT NOT NULL,
    cancelled_by BIGINT NULL,
    cancelled_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_closure_lab_time(lab_id,status,start_at,end_at),
    CHECK(start_at < end_at),
    CHECK(status IN ('active','cancelled'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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

-- ========================================
-- 教学排课模块业务表（组员2）
-- ========================================

CREATE TABLE IF NOT EXISTS teaching_course (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    course_code VARCHAR(50)  NOT NULL COMMENT '课程代码（全校唯一）',
    course_name VARCHAR(100) NOT NULL COMMENT '课程名称',
    teacher_id  BIGINT       NOT NULL COMMENT '授课教师用户ID（关联 sys_user.id）',
    semester    VARCHAR(30)  NOT NULL COMMENT '学期，如 2026-2027-1',
    status      VARCHAR(20)  NOT NULL DEFAULT 'active' COMMENT 'active/inactive',
    remark      VARCHAR(500) DEFAULT NULL COMMENT '备注',
    created_by  BIGINT       NOT NULL COMMENT '创建人用户ID',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_teaching_course_code (course_code),
    INDEX idx_teaching_course_teacher (teacher_id, status),
    INDEX idx_teaching_course_semester (semester, status),
    CONSTRAINT chk_teaching_course_status CHECK (status IN ('active', 'inactive'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教学排课-课程表';

CREATE TABLE IF NOT EXISTS teaching_session (
    id             BIGINT      AUTO_INCREMENT PRIMARY KEY,
    course_id      BIGINT      NOT NULL COMMENT '关联课程ID（teaching_course.id）',
    reservation_id BIGINT      NOT NULL COMMENT '关联根预约ID（reservation.id）',
    week_no        INT         NOT NULL COMMENT '教学周次（正整数）',
    batch_no       VARCHAR(64) DEFAULT NULL COMMENT '批量排课批次号，单次排课可空',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_teaching_session_reservation (reservation_id),
    INDEX idx_teaching_session_course (course_id, week_no),
    INDEX idx_teaching_session_batch (batch_no),
    CONSTRAINT chk_teaching_session_week CHECK (week_no >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教学排课-课次关联表';

-- ========================================
-- 校外租借模块业务表（组员3）
-- ========================================

CREATE TABLE IF NOT EXISTS external_rental (
    id              BIGINT        AUTO_INCREMENT PRIMARY KEY,
    reservation_id  BIGINT        NOT NULL COMMENT '关联共享预约ID',
    external_org    VARCHAR(100)  NOT NULL COMMENT '校外机构',
    contact_name    VARCHAR(50)   NOT NULL COMMENT '联系人',
    contact_phone   VARCHAR(20)   NOT NULL COMMENT '联系电话',
    contract_no     VARCHAR(50)   NOT NULL COMMENT '合同号',
    amount          DECIMAL(12,2) NOT NULL COMMENT '合同金额',
    payment_status       VARCHAR(20)   NOT NULL DEFAULT 'unpaid' COMMENT 'unpaid/paid/refunded',
    payment_remark       VARCHAR(500)  NULL COMMENT '费用登记备注',
    income_no            VARCHAR(30)   NULL COMMENT '财务收入记录编号(SF+年份+流水号)',
    income_item          VARCHAR(50)   NULL DEFAULT '实验室校外租借费' COMMENT '财务收入项目',
    payer_id             VARCHAR(40)   NULL COMMENT '缴款单位编码',
    received_amount      DECIMAL(12,2) NULL COMMENT '财务实收金额',
    income_date          DATE          NULL COMMENT '财务收入确认日',
    finance_audit_status VARCHAR(20)   NULL DEFAULT '待审' COMMENT '财务审核状态：待审/已审/退回',
    voucher_no           VARCHAR(100)  NULL COMMENT '财务收入凭证号',
    subject_code         VARCHAR(40)   NULL COMMENT '财务入账科目',
    handover_no     VARCHAR(50)   NULL COMMENT '交接单号',
    return_no       VARCHAR(50)   NULL COMMENT '归还单号',
    issue_no        VARCHAR(50)   NULL COMMENT '问题单号',
    status          VARCHAR(20)   NOT NULL DEFAULT 'submitted' COMMENT 'submitted/handed_over/returned/cancelled',
    created_by      BIGINT        NOT NULL COMMENT '经办管理员ID，同时作为预约 ownerId',
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_rental_reservation (reservation_id),
    UNIQUE KEY uk_rental_contract (contract_no),
    UNIQUE KEY uk_rental_handover (handover_no),
    UNIQUE KEY uk_rental_return (return_no),
    UNIQUE KEY uk_rental_issue (issue_no),
    INDEX idx_rental_status (status, created_at),
    INDEX idx_rental_payment (payment_status, created_at),
    INDEX idx_rental_org (external_org),
    CONSTRAINT chk_rental_amount CHECK (amount >= 0),
    CONSTRAINT chk_rental_payment CHECK (payment_status IN ('unpaid', 'paid', 'refunded')),
    CONSTRAINT chk_rental_status CHECK (status IN ('submitted', 'handed_over', 'returned', 'cancelled'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='校外租借业务记录';

-- ========================================
-- 日常运维模块业务表（组员4）
-- ========================================

CREATE TABLE IF NOT EXISTS fault_report (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    equipment_id    BIGINT       NOT NULL COMMENT '设备ID（引用共享 equipment）',
    reporter_id     BIGINT       NOT NULL COMMENT '报修人ID（引用共享 sys_user）',
    description     VARCHAR(500) NOT NULL COMMENT '故障描述',
    severity        VARCHAR(20)  DEFAULT NULL COMMENT 'low/medium/high，受理时填写',
    status          VARCHAR(30)  NOT NULL DEFAULT 'reported'
                    COMMENT 'reported/triaged/repairing/awaiting_acceptance/closed',
    vendor          VARCHAR(200) DEFAULT NULL COMMENT '送修厂商，送修时填写',
    repair_note     VARCHAR(500) DEFAULT NULL COMMENT '维修说明，维修完成时填写',
    acceptance_note VARCHAR(500) DEFAULT NULL COMMENT '验收说明，验收通过时填写',
    closure_id      BIGINT       DEFAULT NULL COMMENT '本业务创建的场地封闭ID（共享 lab_closure）',
    state_record_id BIGINT       DEFAULT NULL COMMENT '设备状态审计ID（共享 equipment_state_record）',
    handler_id      BIGINT       DEFAULT NULL COMMENT '当前处理人ID',
    handled_at      DATETIME     DEFAULT NULL COMMENT '最近处理时间',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_fault_equipment (equipment_id),
    INDEX idx_fault_reporter (reporter_id),
    INDEX idx_fault_status (status),
    INDEX idx_fault_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备报修记录';

CREATE TABLE IF NOT EXISTS fault_action_log (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    fault_id    BIGINT       NOT NULL,
    action      VARCHAR(30)  NOT NULL,
    from_status VARCHAR(30)  DEFAULT NULL,
    to_status   VARCHAR(30)  DEFAULT NULL,
    note        VARCHAR(500) DEFAULT NULL,
    operator_id BIGINT       NOT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_fault_log_fault (fault_id),
    INDEX idx_fault_log_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报修流程操作日志';

CREATE TABLE IF NOT EXISTS equipment_scrap (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    equipment_id    BIGINT       NOT NULL,
    state_record_id BIGINT       NOT NULL COMMENT 'scrapped 状态审计ID',
    handover_no     VARCHAR(100) NOT NULL COMMENT '移交单号',
    reason          VARCHAR(500) NOT NULL,
    operator_id     BIGINT       NOT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_scrap_equipment (equipment_id),
    INDEX idx_scrap_handover (handover_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备报废移交记录';

CREATE TABLE IF NOT EXISTS consumable_stock (
    id                BIGINT       AUTO_INCREMENT PRIMARY KEY,
    material_code     VARCHAR(32)  DEFAULT NULL COMMENT '物资系统标准编码 material_code',
    name              VARCHAR(100) NOT NULL,
    unit              VARCHAR(20)  NOT NULL,
    quantity          INT          NOT NULL DEFAULT 0,
    warning_threshold INT          NOT NULL DEFAULT 0,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_consumable_name_unit (name, unit),
    CONSTRAINT ck_consumable_quantity CHECK (quantity >= 0),
    CONSTRAINT ck_consumable_threshold CHECK (warning_threshold >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='耗材库存';

CREATE TABLE IF NOT EXISTS consumable_movement (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    stock_id        BIGINT       NOT NULL,
    change_quantity INT          NOT NULL COMMENT '正数入库，负数出库',
    reason          VARCHAR(200) NOT NULL,
    operator_id     BIGINT       NOT NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_movement_stock (stock_id),
    INDEX idx_movement_created_at (created_at),
    CONSTRAINT ck_movement_nonzero CHECK (change_quantity <> 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='耗材库存流水';

CREATE TABLE IF NOT EXISTS material_request (
    id                BIGINT       AUTO_INCREMENT PRIMARY KEY,
    requester_id      BIGINT       NOT NULL,
    item_name         VARCHAR(100) NOT NULL,
    quantity          INT          NOT NULL,
    purpose           VARCHAR(500) NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'submitted'
                      COMMENT 'submitted/linked/completed/cancelled',
    external_order_no VARCHAR(100) DEFAULT NULL COMMENT '管理员登记的外部采购单号',
    result_note       VARCHAR(500) DEFAULT NULL COMMENT '完成结果说明',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_material_requester (requester_id),
    INDEX idx_material_status (status),
    INDEX idx_material_created_at (created_at),
    CONSTRAINT ck_material_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='物资申请';

-- ========================================
-- 实验软件资产与实验室部署关联表
-- ========================================

CREATE TABLE IF NOT EXISTS lab_software (
    id                BIGINT       AUTO_INCREMENT PRIMARY KEY,
    name              VARCHAR(100) NOT NULL COMMENT '软件名称',
    version           VARCHAR(50)  NOT NULL COMMENT '当前版本号',
    category          VARCHAR(50)  NOT NULL DEFAULT '专业教学软件' COMMENT '软件分类',
    features          TEXT         DEFAULT NULL COMMENT '软件功能与实验特征描述',
    publisher         VARCHAR(120) NOT NULL DEFAULT '' COMMENT '发行公司/开发商',
    vendor_contact    VARCHAR(50)  DEFAULT NULL COMMENT '厂商联系人',
    vendor_phone      VARCHAR(80)  DEFAULT NULL COMMENT '联系方式(电话/邮箱)',
    license_type      VARCHAR(50)  DEFAULT '校园批量授权' COMMENT '授权方式',
    last_updated_date DATE         DEFAULT NULL COMMENT '最近更新日期',
    next_update_date  DATE         DEFAULT NULL COMMENT '下次计划更新日期',
    status            VARCHAR(20)  NOT NULL DEFAULT 'normal' COMMENT 'normal/due_soon/overdue',
    remark            VARCHAR(500) DEFAULT NULL,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_software_next_update (next_update_date),
    INDEX idx_software_category (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实验室软件资产台账';

CREATE TABLE IF NOT EXISTS lab_software_rel (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    lab_id      BIGINT NOT NULL,
    software_id BIGINT NOT NULL,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_lab_software (lab_id, software_id),
    INDEX idx_rel_software (software_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实验室与软件部署关联表';
