-- Fictional classroom fixtures only; not school standards, actual decisions, awards or payments.
-- Explicit opt-in after 001. Repeat-safe: never updates existing business records.
-- Identities are the existing LOCAL_TEST classroom accounts. No credentials or personal master data.
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-NATIONAL-A','M202441093','SEM','2024','SCHOLARSHIP','NATIONAL','TEST-2026','TEST-M3-NATIONAL-RULE','虚构国奖申请：请补充测试材料后按导师、单位、学校流程办理。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441093' AND project='NATIONAL' AND period='TEST-2026');
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-NATIONAL-B','M202441094','SEM','2024','SCHOLARSHIP','NATIONAL','TEST-2026','TEST-M3-NATIONAL-RULE','虚构第二位学生申请，用于验证本人和导师数据隔离。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441094' AND project='NATIONAL' AND period='TEST-2026');
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-HONOR-EXCELLENT','M202441093','SEM','2024','HONOR','EXCELLENT','TEST-2026','TEST-M3-EXCELLENT-RULE','虚构优秀三好研究生申请，按具体荣誉通知核验。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441093' AND project='EXCELLENT' AND period='TEST-2026');
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-HONOR-MERIT','M202441093','SEM','2024','HONOR','MERIT','TEST-2026','TEST-M3-MERIT-RULE','虚构三好研究生申请，不套用国奖名额或公示天数。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441093' AND project='MERIT' AND period='TEST-2026');
INSERT INTO m3_application (id,student_id,unit_id,batch_id,category,project,period,rule_ref,statement,test_data)
SELECT 'M3-TEST-HONOR-CADRE','M202441093','SEM','2024','HONOR','CADRE','TEST-2026','TEST-M3-CADRE-RULE','虚构优秀研究生干部申请：专项工作证明为教学测试材料。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_application WHERE student_id='M202441093' AND project='CADRE' AND period='TEST-2026');
INSERT INTO m3_grant (id,student_id,unit_id,batch_id,period,starts_on,ends_on,amount,eligibility,evidence_ref,reason,status,test_data)
SELECT 'M3-TEST-GRANT-A','M202441093','SEM','2024','TEST-2026-11','2026-11-01','2026-11-30',500.00,'ELIGIBLE','TEST-M3-GRANT-AMOUNT','仅供测试的500元金额，不代表学校现行标准；未交接、无付款回执。','CONFIRMED',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_grant WHERE student_id='M202441093' AND period='TEST-2026-11');
INSERT INTO m3_grant (id,student_id,unit_id,batch_id,period,starts_on,ends_on,amount,eligibility,evidence_ref,reason,test_data)
SELECT 'M3-TEST-GRANT-B','M202441094','SEM','2024','TEST-2026-11','2026-11-01','2026-11-30',NULL,'PENDING','TEST-M3-GRANT-PENDING','虚构待核资格，未知金额留空，不允许交接。',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_grant WHERE student_id='M202441094' AND period='TEST-2026-11');
INSERT INTO m3_job (id,kind,title,owner_id,unit_id,batch_id,starts_on,ends_on,capacity,requirements,source_ref,test_data)
SELECT 'M3-TEST-JOB-RESEARCH','RESEARCH','教学测试：助研岗位','E202600001','SEM','2024','2026-09-01','2027-08-31',2,'虚构岗位职责：协助整理研究资料。李华负责岗位，不要求申请人是其指导学生。','TEST-M3-RESEARCH-JOB',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_job WHERE id='M3-TEST-JOB-RESEARCH');
INSERT INTO m3_job (id,kind,title,owner_id,unit_id,batch_id,starts_on,ends_on,capacity,requirements,source_ref,test_data)
SELECT 'M3-TEST-JOB-TEACHING','TEACHING','教学测试：助教岗位','E202600001','SEM','2024','2026-09-01','2027-08-31',1,'虚构助教岗位：协助课程资料整理，由李华老师审批申请，管理端登记考评依据。','TEST-M3-TEACHING-JOB',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_job WHERE id='M3-TEST-JOB-TEACHING');
INSERT INTO m3_job (id,kind,title,owner_id,unit_id,batch_id,starts_on,ends_on,capacity,requirements,source_ref,test_data)
SELECT 'M3-TEST-JOB-ADMIN','ADMIN','教学测试：助管岗位','E202600003','SEM','2024','2026-09-01','2027-08-31',1,'虚构助管岗位：协助活动管理，由王芳老师审批申请，津贴标准必须另有实际依据。','TEST-M3-ADMIN-JOB',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_job WHERE id='M3-TEST-JOB-ADMIN');
INSERT INTO m3_appointment (id,job_id,student_id,unit_id,batch_id,statement)
SELECT 'M3-TEST-APPOINTMENT-B','M3-TEST-JOB-RESEARCH','M202441094','SEM','2024','虚构岗位申请：小红申请李华的助研岗位，用于验证按岗位职责授权。'
WHERE EXISTS(SELECT 1 FROM m3_job WHERE id='M3-TEST-JOB-RESEARCH' AND test_data=TRUE)
AND NOT EXISTS(SELECT 1 FROM m3_appointment WHERE job_id='M3-TEST-JOB-RESEARCH' AND student_id='M202441094');
INSERT INTO m3_other_program (id,title,unit_id,batch_id,period,requirements,missing_rules,source_ref,test_data)
SELECT 'M3-TEST-OTHER-PROGRAM','教学测试：专项奖学金','SEM','2024','TEST-2026','虚构专项要求；仅查询来源要求与已有结果。','具体名额、兼得规则及金额标准待核实，不启用国奖评审流程。','TEST-M3-OTHER-NOTICE',TRUE
WHERE NOT EXISTS(SELECT 1 FROM m3_other_program WHERE id='M3-TEST-OTHER-PROGRAM');
INSERT INTO m3_other_result (id,program_id,student_id,result,source_ref,test_data)
SELECT 'M3-TEST-OTHER-RESULT-A','M3-TEST-OTHER-PROGRAM','M202441093','虚构来源结果，仅用于本人查询测试。','TEST-M3-OTHER-RESULT',TRUE
WHERE EXISTS(SELECT 1 FROM m3_other_program WHERE id='M3-TEST-OTHER-PROGRAM' AND test_data=TRUE)
AND NOT EXISTS(SELECT 1 FROM m3_other_result WHERE program_id='M3-TEST-OTHER-PROGRAM' AND student_id='M202441093');
