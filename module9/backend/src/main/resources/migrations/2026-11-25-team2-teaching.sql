-- ============================================================
-- 组员2 教学排课业务表（课程 / 课次）
-- 在共享 schema.sql 及 2026-11-21 共享迁移之后执行。
-- 仅创建本模块自有表，不修改共享 schema.sql、data.sql 及共享表结构。
-- 场地、日期、时段及占用状态统一以共享 reservation 表为唯一事实来源。
-- ============================================================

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
