-- 仅课堂虚构数据；不代表北科大真实课程、学分要求或真实学籍。
-- 不覆盖已有方案和培养信息；可重复执行。
INSERT IGNORE INTO m1_training_scheme
(scheme_id,unit_id,batch_id,major,degree_level,degree_type,version_label,content_json,created_by)
VALUES ('m1-demo-sem-2024-academic-v1','SEM','2024','管理科学与工程','MASTER','ACADEMIC','DEMO-2024-v1',
'{"title":"管理科学与工程硕士培养方案（课堂示例）","unitId":"SEM","batchId":"2024","major":"管理科学与工程","degreeLevel":"MASTER","degreeType":"ACADEMIC","versionLabel":"DEMO-2024-v1","source":"课堂虚构数据，仅用于培养计划流程演示。课程及学分不是学校正式要求。流程参考M1业务图；手册印刷16页第十二、十四条、33页课程设置要求按专业培养方案办理。","demonstration":true,"minimumCredits":12,"minimumDegreeCredits":10,"maxSemester":6,"courses":[{"code":"DEMO-P01","name":"思想政治理论（示例）","category":"公共课程","credits":2,"required":true,"degreeCourse":true},{"code":"DEMO-L01","name":"学术英语（示例）","category":"公共课程","credits":2,"required":true,"degreeCourse":true},{"code":"DEMO-B01","name":"管理研究方法（示例）","category":"学科基础","credits":3,"required":true,"degreeCourse":true},{"code":"DEMO-B02","name":"运筹与决策（示例）","category":"专业课程","credits":3,"required":true,"degreeCourse":true},{"code":"DEMO-E01","name":"信息系统专题（示例）","category":"专业选修","credits":2,"required":false,"degreeCourse":false},{"code":"DEMO-E02","name":"数据分析专题（示例）","category":"专业选修","credits":2,"required":false,"degreeCourse":false}],"milestones":[{"code":"PROPOSAL","name":"开题报告","required":true},{"code":"MIDTERM","name":"中期考核","required":true},{"code":"ACADEMIC","name":"学术活动","required":true}]}','CLASSROOM_DEMO');
INSERT IGNORE INTO m1_plan_student_context (student_id,degree_level,degree_type,verified_by,verified_at)
VALUES ('M202441093','MASTER','ACADEMIC','CLASSROOM_DEMO',CURRENT_TIMESTAMP),
('M202441094','MASTER','ACADEMIC','CLASSROOM_DEMO',CURRENT_TIMESTAMP),
('M202441095','MASTER','ACADEMIC','CLASSROOM_DEMO',CURRENT_TIMESTAMP);
