CREATE TABLE IF NOT EXISTS user_hobby_tag (
    user_id CHAR(20) NOT NULL COMMENT '主系统用户唯一标识',
    tag_code VARCHAR(32) NOT NULL COMMENT '兴趣标签代码',
    sort_no TINYINT NOT NULL DEFAULT 0 COMMENT '用户选择顺序',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次选择时间',
    PRIMARY KEY (user_id, tag_code),
    KEY idx_hobby_tag_code (tag_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户兴趣标签关联表';

CREATE TABLE IF NOT EXISTS club (
    club_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '社团编号',
    club_name VARCHAR(100) NOT NULL COMMENT '社团名称',
    category VARCHAR(50) NOT NULL COMMENT '社团类别',
    intro VARCHAR(500) NULL COMMENT '社团简介',
    leader_id CHAR(20) NOT NULL COMMENT '负责人在主系统中的用户 ID',
    founded_date DATE NULL COMMENT '社团成立日期',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '社团状态：0 待审核，1 正常，2 注销',
    PRIMARY KEY (club_id),
    UNIQUE KEY uk_club_name (club_name),
    KEY idx_club_leader (leader_id),
    CONSTRAINT chk_club_status CHECK (status IN (0, 1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社团信息表';

CREATE TABLE IF NOT EXISTS club_member (
    member_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '成员关系编号',
    club_id BIGINT NOT NULL COMMENT '所属社团编号',
    student_id CHAR(20) NOT NULL COMMENT '成员在主系统中的用户 ID',
    club_role TINYINT NOT NULL DEFAULT 1 COMMENT '社团角色：1 普通成员，2 负责人',
    join_status TINYINT NOT NULL DEFAULT 0 COMMENT '入社状态：0 申请中，1 已加入，2 已退出',
    application_reason VARCHAR(500) NULL COMMENT '加入社团申请理由',
    applicant_hobbies VARCHAR(500) NULL COMMENT '申请时填写的兴趣爱好',
    relevant_experience VARCHAR(500) NULL COMMENT '相关经历与能力',
    apply_time DATETIME NULL COMMENT '申请提交时间',
    review_time DATETIME NULL COMMENT '成员申请审核时间',
    review_opinion VARCHAR(255) NULL COMMENT '成员申请审核意见',
    PRIMARY KEY (member_id),
    KEY idx_member_club (club_id),
    KEY idx_member_student (student_id),
    CONSTRAINT fk_member_club FOREIGN KEY (club_id) REFERENCES club (club_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_member_role CHECK (club_role IN (1, 2)),
    CONSTRAINT chk_member_join_status CHECK (join_status IN (0, 1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社团成员表';

CREATE TABLE IF NOT EXISTS club_assessment (
    assess_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '考核记录编号',
    club_id BIGINT NOT NULL COMMENT '被考核社团编号',
    academic_year VARCHAR(20) NOT NULL COMMENT '考核学年学期',
    activity_num INT NOT NULL COMMENT '学期内已通过或已结束的活动数',
    member_num INT NOT NULL COMMENT '审定时的有效成员数',
    attend_rate DECIMAL(5,2) NULL COMMENT '已结束活动签到率',
    participating_member_count INT NOT NULL DEFAULT 0 COMMENT '至少签到一次的社团成员数',
    participation_rate DECIMAL(5,2) NULL COMMENT '成员活动参与覆盖率',
    activity_rating DECIMAL(3,2) NULL COMMENT '学期内活动评分均值',
    rating_count INT NOT NULL DEFAULT 0 COMMENT '学期内活动评分记录数',
    admin_score DECIMAL(3,1) NULL COMMENT '团委五分制评分',
    formula_version VARCHAR(20) NOT NULL DEFAULT 'V1' COMMENT '评分公式版本',
    hour_sum DECIMAL(8,1) NULL COMMENT '学期志愿工时合计',
    self_score DECIMAL(5,1) NOT NULL COMMENT '社团自评分',
    final_score DECIMAL(5,1) NULL COMMENT '公式计算的百分制综合得分',
    assess_grade VARCHAR(10) NULL COMMENT '考核等级',
    assess_status TINYINT NOT NULL DEFAULT 0 COMMENT '考核状态：0 待审定，1 已审定',
    reviewer_id CHAR(20) NULL COMMENT '审定教师在主系统中的用户 ID',
    PRIMARY KEY (assess_id),
    UNIQUE KEY uk_assessment_club_term (club_id, academic_year),
    KEY idx_assessment_club (club_id),
    KEY idx_assessment_reviewer (reviewer_id),
    CONSTRAINT fk_assessment_club FOREIGN KEY (club_id) REFERENCES club (club_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_assessment_status CHECK (assess_status IN (0, 1)),
    CONSTRAINT chk_assessment_admin_score
        CHECK (admin_score IS NULL OR admin_score BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社团考核表';

CREATE TABLE IF NOT EXISTS activity (
    activity_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '文体活动编号',
    club_id BIGINT NOT NULL COMMENT '主办社团编号',
    organizer_id CHAR(20) NOT NULL COMMENT '活动负责人在主系统中的用户 ID',
    title VARCHAR(150) NOT NULL COMMENT '活动名称',
    content VARCHAR(1000) NULL COMMENT '活动内容与流程',
    start_time DATETIME NOT NULL COMMENT '活动开始时间',
    end_time DATETIME NOT NULL COMMENT '活动结束时间',
    location VARCHAR(100) NULL COMMENT '活动地点',
    capacity INT NOT NULL COMMENT '报名人数上限',
    summary VARCHAR(1000) NULL COMMENT '活动总结',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '活动状态：0 待审核，1 已发布，2 已驳回，3 已结束',
    create_time DATETIME NOT NULL COMMENT '活动申请创建时间',
    PRIMARY KEY (activity_id),
    KEY idx_activity_club (club_id),
    KEY idx_activity_organizer (organizer_id),
    CONSTRAINT fk_activity_club FOREIGN KEY (club_id) REFERENCES club (club_id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_activity_status CHECK (status IN (0, 1, 2, 3))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='文体活动信息表';

CREATE TABLE IF NOT EXISTS sports_activity_rating (
    activity_id BIGINT NOT NULL COMMENT '已结束文体活动编号',
    student_id CHAR(20) NOT NULL COMMENT '完成签到的评分学生',
    score TINYINT NOT NULL COMMENT '五分制评分',
    rate_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最近评分时间',
    PRIMARY KEY (activity_id, student_id),
    KEY idx_rating_student (student_id),
    CONSTRAINT fk_rating_activity FOREIGN KEY (activity_id) REFERENCES activity (activity_id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT chk_rating_score CHECK (score BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='文体活动学生评分表';

CREATE TABLE IF NOT EXISTS volunteer_activity (
    activity_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '志愿活动编号',
    organizer_id CHAR(20) NOT NULL COMMENT '活动负责人在主系统中的用户 ID',
    title VARCHAR(150) NOT NULL COMMENT '志愿活动名称',
    content VARCHAR(1000) NULL COMMENT '志愿活动内容与服务要求',
    start_time DATETIME NOT NULL COMMENT '活动开始时间',
    end_time DATETIME NOT NULL COMMENT '活动结束时间',
    location VARCHAR(100) NULL COMMENT '活动地点',
    volunteer_num INT NOT NULL COMMENT '志愿者名额',
    volunteer_hours DECIMAL(4,1) NULL COMMENT '每名志愿者拟认定工时',
    summary VARCHAR(1000) NULL COMMENT '活动总结',
    status TINYINT NOT NULL DEFAULT 0 COMMENT '活动状态：0 待审核，1 已发布，2 已驳回，3 已结束',
    PRIMARY KEY (activity_id),
    KEY idx_volunteer_organizer (organizer_id),
    CONSTRAINT chk_volunteer_status CHECK (status IN (0, 1, 2, 3)),
    CONSTRAINT chk_volunteer_hours CHECK (volunteer_hours IS NULL OR volunteer_hours >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='志愿活动信息表';

CREATE TABLE IF NOT EXISTS registration (
    activity_id BIGINT NOT NULL COMMENT '活动编号',
    student_id CHAR(20) NOT NULL COMMENT '报名用户在主系统中的用户 ID',
    reg_status TINYINT NOT NULL DEFAULT 0 COMMENT '报名状态：0 已报名，1 已签到，2 已取消',
    reg_time DATETIME NOT NULL COMMENT '报名时间',
    participant_role TINYINT NOT NULL DEFAULT 1 COMMENT '参与角色：1 普通参与者，2 志愿者',
    PRIMARY KEY (activity_id, student_id),
    KEY idx_registration_student (student_id),
    CONSTRAINT chk_registration_status CHECK (reg_status IN (0, 1, 2)),
    CONSTRAINT chk_participant_role CHECK (participant_role IN (1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动报名表';

CREATE TABLE IF NOT EXISTS activity_sign (
    sign_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '签到记录编号',
    activity_id BIGINT NOT NULL COMMENT '活动编号',
    student_id CHAR(20) NOT NULL COMMENT '签到用户在主系统中的用户 ID',
    sign_time DATETIME NOT NULL COMMENT '签到时间',
    sign_type TINYINT NOT NULL DEFAULT 1 COMMENT '签到方式：1 扫码签到，2 负责人补签',
    PRIMARY KEY (sign_id),
    UNIQUE KEY uk_sign_activity_student (activity_id, student_id),
    KEY idx_sign_student (student_id),
    CONSTRAINT chk_sign_type CHECK (sign_type IN (1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动签到表';

CREATE TABLE IF NOT EXISTS volunteer_hour (
    hour_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '志愿工时记录编号',
    activity_id BIGINT NOT NULL COMMENT '志愿活动编号',
    student_id CHAR(20) NOT NULL COMMENT '志愿者在主系统中的用户 ID',
    hours DECIMAL(4,1) NOT NULL COMMENT '认定志愿工时',
    hour_status TINYINT NOT NULL DEFAULT 0 COMMENT '工时状态：0 待核定，1 已核定，2 不予认定',
    approver_id CHAR(20) NULL COMMENT '核定人在主系统中的用户 ID',
    create_time DATETIME NOT NULL COMMENT '工时记录创建时间',
    remark VARCHAR(255) NULL COMMENT '工时核定说明',
    PRIMARY KEY (hour_id),
    KEY idx_hour_activity (activity_id),
    KEY idx_hour_student (student_id),
    KEY idx_hour_approver (approver_id),
    CONSTRAINT chk_hour_status CHECK (hour_status IN (0, 1, 2)),
    CONSTRAINT chk_hour_value CHECK (hours >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='志愿工时记录表';

CREATE TABLE IF NOT EXISTS audit_record (
    audit_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '审核记录编号',
    biz_type TINYINT NOT NULL COMMENT '审核业务类型',
    biz_id BIGINT NOT NULL COMMENT '被审核业务记录编号',
    submitter_id CHAR(20) NOT NULL COMMENT '提交人在主系统中的用户 ID',
    auditor_id CHAR(20) NOT NULL COMMENT '审核人在主系统中的用户 ID',
    audit_result TINYINT NOT NULL DEFAULT 0 COMMENT '审核结果：0 待审核，1 通过，2 驳回',
    audit_opinion VARCHAR(255) NULL COMMENT '审核意见',
    submit_time DATETIME NOT NULL COMMENT '提交审核时间',
    audit_time DATETIME NULL COMMENT '审核完成时间',
    PRIMARY KEY (audit_id),
    KEY idx_audit_business (biz_type, biz_id),
    KEY idx_audit_submitter (submitter_id),
    KEY idx_audit_auditor (auditor_id),
    CONSTRAINT chk_audit_result CHECK (audit_result IN (0, 1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审核记录表';

CREATE TABLE IF NOT EXISTS volunteer_hour_summary (
    user_id CHAR(20) NOT NULL COMMENT '主系统用户唯一标识',
    total_hours DECIMAL(6,1) NOT NULL DEFAULT 0.0 COMMENT '已核定累计志愿工时',
    hour_count INT NOT NULL DEFAULT 0 COMMENT '已核定工时记录数',
    volunteer_times INT NOT NULL DEFAULT 0 COMMENT '已签到志愿活动次数',
    PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户志愿工时汇总表';

CREATE TABLE IF NOT EXISTS volunteer_hour_like (
    liker_student_id CHAR(20) NOT NULL COMMENT '点赞用户在主系统中的用户 ID',
    target_student_id CHAR(20) NOT NULL COMMENT '被点赞用户在主系统中的用户 ID',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
    PRIMARY KEY (liker_student_id, target_student_id),
    KEY idx_hour_like_target (target_student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='志愿工时排行点赞表';

CREATE TABLE IF NOT EXISTS activity_plaza_post (
    post_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '讨论帖子编号',
    student_id CHAR(20) NOT NULL COMMENT '发帖用户在主系统中的用户 ID',
    title VARCHAR(120) NOT NULL COMMENT '讨论标题',
    content VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '讨论正文',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '帖子发布时间',
    PRIMARY KEY (post_id),
    KEY idx_plaza_post_student (student_id),
    KEY idx_plaza_post_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动广场讨论帖子表';

CREATE TABLE IF NOT EXISTS activity_plaza_post_image (
    image_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '讨论图片编号',
    post_id BIGINT NOT NULL COMMENT '所属讨论帖子编号',
    file_name VARCHAR(255) NOT NULL COMMENT '上传图片原始文件名',
    content_type VARCHAR(100) NOT NULL COMMENT '图片 MIME 类型',
    image_data MEDIUMBLOB NOT NULL COMMENT '图片二进制内容',
    file_size INT NOT NULL COMMENT '图片字节数',
    sort_no TINYINT NOT NULL DEFAULT 0 COMMENT '帖子内图片展示顺序',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '图片上传时间',
    PRIMARY KEY (image_id),
    KEY idx_plaza_image_post (post_id, sort_no),
    CONSTRAINT fk_plaza_image_post FOREIGN KEY (post_id) REFERENCES activity_plaza_post (post_id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动广场讨论图片表';

CREATE TABLE IF NOT EXISTS activity_plaza_post_like (
    post_id BIGINT NOT NULL COMMENT '被点赞讨论帖子编号',
    student_id CHAR(20) NOT NULL COMMENT '点赞用户在主系统中的用户 ID',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
    PRIMARY KEY (post_id, student_id),
    KEY idx_plaza_like_student (student_id),
    CONSTRAINT fk_plaza_like_post FOREIGN KEY (post_id) REFERENCES activity_plaza_post (post_id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动广场帖子点赞表';

CREATE TABLE IF NOT EXISTS activity_plaza_reply (
    reply_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '讨论回复编号',
    post_id BIGINT NOT NULL COMMENT '回复所属讨论帖子编号',
    student_id CHAR(20) NOT NULL COMMENT '回复用户在主系统中的用户 ID',
    content VARCHAR(500) NOT NULL COMMENT '回复正文',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '回复发布时间',
    PRIMARY KEY (reply_id),
    KEY idx_plaza_reply_post (post_id, create_time),
    KEY idx_plaza_reply_student (student_id),
    CONSTRAINT fk_plaza_reply_post FOREIGN KEY (post_id) REFERENCES activity_plaza_post (post_id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动广场讨论回复表';
