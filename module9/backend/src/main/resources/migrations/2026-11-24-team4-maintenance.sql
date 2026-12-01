-- ============================================================
-- 组员4 日常运维 业务表（报修 / 报废 / 耗材 / 物资申请）
-- 仅创建本模块自有表，不修改共享 schema.sql、data.sql 及共享表结构。
-- 幂等：可在同一数据库重复执行。
-- ============================================================

-- 报修记录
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

-- 报修流程日志（只追加，不覆盖）
CREATE TABLE IF NOT EXISTS fault_action_log (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    fault_id    BIGINT       NOT NULL,
    action      VARCHAR(30)  NOT NULL COMMENT 'submit/triaged/start-repair/complete-repair/closed/accept-failed/closure-created',
    from_status VARCHAR(30)  DEFAULT NULL,
    to_status   VARCHAR(30)  DEFAULT NULL,
    note        VARCHAR(500) DEFAULT NULL,
    operator_id BIGINT       NOT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_fault_log_fault (fault_id),
    INDEX idx_fault_log_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报修流程操作日志';

-- 设备报废移交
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

-- 耗材库存
CREATE TABLE IF NOT EXISTS consumable_stock (
    id                BIGINT       AUTO_INCREMENT PRIMARY KEY,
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

-- 耗材入出库流水（只追加）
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

-- 物资申请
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
