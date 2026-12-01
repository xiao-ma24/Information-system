CREATE TABLE IF NOT EXISTS club_user_profile (
    user_id CHAR(20) NOT NULL COMMENT '统一登录名',
    display_name VARCHAR(100) NOT NULL COMMENT '模块展示用姓名',
    role_code TINYINT NOT NULL COMMENT '1 学生，3 团委管理员',
    PRIMARY KEY (user_id),
    CONSTRAINT chk_profile_role CHECK (role_code IN (1, 3))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
