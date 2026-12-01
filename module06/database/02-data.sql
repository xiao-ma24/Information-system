INSERT IGNORE INTO club
(club_id, club_name, category, intro, leader_id, founded_date, status) VALUES
(1, '星河志愿服务社', '公益实践',
 '面向校园与社区开展公益服务、文明引导和志愿协作，让每一次善意都有清晰的行动路径。',
 'U202541802', '2024-09-12', 1),
(2, '光影摄影协会', '文艺体育',
 '围绕校园摄影、影像记录与视觉创作开展外拍、工作坊和作品交流。',
 'U202441925', '2023-09-18', 1),
(3, '未来科技实践社', '学术科技',
 '通过机器人、编程与科技体验活动，组织学生开展跨专业实践和知识分享。',
 'U202341504', '2022-09-20', 1);

INSERT IGNORE INTO club_member
(member_id, club_id, student_id, club_role, join_status) VALUES
(1, 1, 'U202541802', 2, 1),
(2, 2, 'U202441925', 2, 1),
(3, 3, 'U202341504', 2, 1);

INSERT IGNORE INTO club_assessment
(assess_id, club_id, academic_year, activity_num, member_num, attend_rate,
 participating_member_count, participation_rate,
 activity_rating, rating_count, admin_score, formula_version,
 hour_sum, self_score, final_score, assess_grade, assess_status, reviewer_id) VALUES
(1, 1, '2026-2027学年第一学期', 2, 1, NULL,
 0, 0.00, NULL, 0, NULL, 'V1',
 0.0, 80.0, NULL, NULL, 0, NULL),
(2, 2, '2026-2027学年第一学期', 2, 1, NULL,
 0, 0.00, NULL, 0, NULL, 'V1',
 0.0, 80.0, NULL, NULL, 0, NULL),
(3, 3, '2026-2027学年第一学期', 1, 1, NULL,
 0, 0.00, NULL, 0, NULL, 'V1',
 0.0, 80.0, NULL, NULL, 0, NULL);

INSERT IGNORE INTO activity
(activity_id, club_id, organizer_id, title, content, start_time, end_time,
 location, capacity, summary, status, create_time) VALUES
(1001, 1, 'U202541802', '公益飞盘体验日',
 '面向零基础同学开展飞盘教学和趣味体验赛，在运动中认识公益伙伴和校园志愿项目。',
 '2026-12-05 14:00:00', '2026-12-05 16:00:00', '东区运动场',
 40, NULL, 1, '2026-11-24 10:00:00'),
(1002, 2, 'U202441925', '校园光影外拍',
 '由摄影协会成员带领进行校园主题外拍，讲解构图、光线和人物拍摄基础。',
 '2026-12-06 09:00:00', '2026-12-06 12:00:00', '湖畔长廊',
 25, NULL, 1, '2026-11-24 11:00:00'),
(1003, 3, 'U202341504', '机器人互动体验赛',
 '介绍机器人基础控制方法，分组完成路线挑战和趣味互动比赛。',
 '2026-12-08 14:00:00', '2026-12-08 17:00:00', '工程训练中心',
 36, NULL, 1, '2026-11-24 13:00:00'),
(1004, 1, 'U202541802', '冬夜公益跑',
 '设置三公里轻松跑和五公里挑战组，沿途安排志愿者提供路线引导与补给。',
 '2026-12-10 19:00:00', '2026-12-10 21:00:00', '西区田径场',
 60, NULL, 1, '2026-11-25 09:00:00'),
(1005, 2, 'U202441925', '人像摄影基础工作坊',
 '学习自然光人像构图与基础后期，现场安排模特和分组拍摄练习。',
 '2026-12-12 14:00:00', '2026-12-12 16:00:00', '艺术楼A201',
 30, NULL, 1, '2026-11-25 11:00:00');

INSERT IGNORE INTO volunteer_activity
(activity_id, organizer_id, title, content, start_time, end_time, location,
 volunteer_num, volunteer_hours, summary, status) VALUES
(2001, 'U202541802', '社区图书整理志愿服务',
 '协助社区图书室完成图书分类、上架与阅读区整理。',
 '2026-12-04 09:00:00', '2026-12-04 12:00:00',
 '文澜社区服务中心', 20, 4.0, NULL, 1),
(2002, 'U202441925', '校园活动影像志愿记录',
 '为校园公益活动拍摄现场照片和短视频，并整理可公开使用的影像素材。',
 '2026-12-07 13:00:00', '2026-12-07 17:00:00',
 '大学生活动中心', 12, 4.0, NULL, 1),
(2003, 'U202341504', '青少年科技启蒙志愿课堂',
 '协助开展青少年编程和机器人启蒙课程，完成签到、器材准备与课堂辅导。',
 '2026-12-09 15:00:00', '2026-12-09 18:00:00',
 '附属学校科技教室', 16, 3.0, NULL, 1),
(2004, 'U202541802', '地铁站文明引导',
 '协助地铁站工作人员进行客流引导、购票咨询与无障碍通道指引。',
 '2026-12-11 16:30:00', '2026-12-11 20:00:00',
 '大学城地铁站', 20, 3.5, NULL, 1),
(2005, 'U202641903', '校园反诈宣传志愿岗',
 '在食堂与宿舍区发放反诈知识手册，引导同学完成反诈知识问答。',
 '2026-12-13 13:00:00', '2026-12-13 17:00:00',
 '学生中心一层', 15, 4.0, NULL, 1);

ALTER TABLE activity AUTO_INCREMENT = 100000;
ALTER TABLE volunteer_activity AUTO_INCREMENT = 200000;
ALTER TABLE club AUTO_INCREMENT = 100;
ALTER TABLE club_member AUTO_INCREMENT = 100;
ALTER TABLE club_assessment AUTO_INCREMENT = 100;
ALTER TABLE activity_sign AUTO_INCREMENT = 100;
ALTER TABLE volunteer_hour AUTO_INCREMENT = 100;
ALTER TABLE audit_record AUTO_INCREMENT = 100;
ALTER TABLE activity_plaza_post AUTO_INCREMENT = 100;
ALTER TABLE activity_plaza_post_image AUTO_INCREMENT = 100;
ALTER TABLE activity_plaza_reply AUTO_INCREMENT = 100;
