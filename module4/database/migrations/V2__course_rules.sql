INSERT INTO t_org(org_id,org_name,parent_id) VALUES
 ('000000','校级（演示）',NULL),
 ('010000','材料学院（演示）','000000'),
 ('010100','材料工程系（演示）','010000'),
 ('020000','计算机学院（演示）','000000');

INSERT INTO t_dict(dict_type,code,name,sort_order) VALUES
 ('POST','01','教师',1),('POST','02','行政',2),('POST','03','教辅',3),('POST','04','研究',4),
 ('EMP_STATUS','01','在职',1),('EMP_STATUS','04','离职',2),('EMP_STATUS','05','退休',3),
 ('TEACHER_TYPE','01','教学为主',1),('TEACHER_TYPE','02','教学科研',2),('TEACHER_TYPE','03','科研为主',3),
 ('LEAVE_TYPE','01','事假',1),('LEAVE_TYPE','02','病假',2),('LEAVE_TYPE','03','婚假',3),
 ('LEAVE_TYPE','04','产假',4),('LEAVE_TYPE','05','探亲假',5),
 ('TRAIN_TYPE','01','校级',1),('TRAIN_TYPE','02','专题',2),('TRAIN_TYPE','03','在线',3),
 ('TRAIN_TYPE','04','境外',4),('TRAIN_TYPE','05','实践',5),('TRAIN_TYPE','06','学历',6),
 ('ABROAD_TYPE','01','访学',1),('ABROAD_TYPE','02','访问',2),('ABROAD_TYPE','03','培训',3),
 ('MOVE_TYPE','POST','调岗',1),('MOVE_TYPE','EXIT','离职',2),('MOVE_TYPE','RETIRE','退休',3),
 ('MOVE_TYPE','EXTEND','延退',4),('MOVE_TYPE','REHIRE','返聘',5);

INSERT INTO t_rule(rule_type,version_no,effective_from,payload) VALUES
 ('LEAVE','LV-2026-R01','2020-01-01','{"tier1":3,"tier2":15,"calendarDays":["04"],"proofTypes":["02","03","04","05"],"holidays":[],"workdays":[]}'),
 ('TRAINING','PX-2026-R01','2020-01-01','{"factor":1}'),
 ('ASSESS','AS-2026-R01','2020-01-01','{
   "quotaRate":0.20,"a":85,"b":70,"c":60,
   "target":{"TEACH":100,"RESEARCH":100,"SERVICE":100,"ATTEND":100,"DUTY":100},
   "profiles":{
     "TEACHING":{"TEACH":0.60,"RESEARCH":0.20,"SERVICE":0.20},
     "TEACH_RESEARCH":{"TEACH":0.45,"RESEARCH":0.40,"SERVICE":0.15},
     "RESEARCH":{"TEACH":0.25,"RESEARCH":0.60,"SERVICE":0.15},
     "ADMIN":{"ATTEND":0.70,"DUTY":0.30},
     "SUPPORT":{"ATTEND":0.70,"DUTY":0.30},
     "DUAL":{"TEACH":0.225,"RESEARCH":0.20,"SERVICE":0.075,"ATTEND":0.35,"DUTY":0.15}
   }}');

