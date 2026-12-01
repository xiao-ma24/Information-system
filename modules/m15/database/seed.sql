-- 对外交流管理子系统 演示数据（本组库 external_exchange_mgmt）
-- 引用真实主数据：sys_person / hr_employee / std_student / aca_term / org / major 均来自 course_grade_mgmt
-- 状态码约定：00=草稿 01=待审核/待办 02=审核中/进行中 03=已通过/已备案/已发布/有效 04=已退回

-- ===== 交流院校主数据 =====
INSERT INTO exg_partner_inst (partner_id, partner_name, partner_type, partner_status, country_code, agreement_no) VALUES ('INST00000001','斯坦福大学','01','03','USA','AGMT-2026-001');
INSERT INTO exg_partner_inst (partner_id, partner_name, partner_type, partner_status, country_code, agreement_no) VALUES ('INST00000002','慕尼黑工业大学','01','03','DEU','AGMT-2026-002');
INSERT INTO exg_partner_inst (partner_id, partner_name, partner_type, partner_status, country_code, agreement_no) VALUES ('INST00000003','新加坡国立大学','01','03','SGP','AGMT-2026-003');

-- ===== M2 因公外派：CSC 项目 =====
INSERT INTO exg_ob_csc_project (csc_project_id, project_name, project_category, dispatch_channel, dispatch_months, annual_quota, apply_start_date, apply_end_date, funding_standard, language_requirement, publish_status, accepting_dept) VALUES ('D15-CSC-2026-001','国家公派高级研究学者项目','01','国家留学基金委','12','5','2026-11-01','2026-12-10','30000','IELTS 6.5 / TOEFL 95','03','教务处');
INSERT INTO exg_ob_csc_project (csc_project_id, project_name, project_category, dispatch_channel, dispatch_months, annual_quota, apply_start_date, apply_end_date, funding_standard, language_requirement, publish_status, accepting_dept) VALUES ('D15-CSC-2026-002','青年骨干教师出国研修项目','02','国家留学基金委','6','10','2026-11-01','2026-12-15','20000','IELTS 6.0 / TOEFL 90','03','教务处');

-- ===== M2 因公外派：申请 =====
INSERT INTO exg_ob_application (apply_id, csc_project_id, apply_type, emp_id, emp_name, application_title, gender, birth_date, org_name, position, phone, email, host_country, host_institution, planned_departure_date, planned_return_date, planned_days, mission_plan, language_cert_type, language_score, has_invitation, funding_source, project_id, apply_times, current_status, submitted_at) VALUES ('D15-SQ-2026-0001','D15-CSC-2026-001','新申请','T000010001','王明远','副教授','01','1985-03-12','经济管理学院','副院长','13800000001','wangmy@ustb.edu.cn','美国','斯坦福大学','2027-03-01','2028-02-28','364','开展管理科学方向合作研究，建设研究生课程','IELTS','7','1','0','CW-2026-001','1','02','2026-11-20 09:00:00');
INSERT INTO exg_ob_application (apply_id, csc_project_id, apply_type, emp_id, emp_name, application_title, gender, birth_date, org_name, position, phone, email, host_country, host_institution, planned_departure_date, planned_return_date, planned_days, mission_plan, language_cert_type, language_score, has_invitation, funding_source, project_id, apply_times, current_status, submitted_at) VALUES ('D15-SQ-2026-0002','D15-CSC-2026-002','新申请','T000020001','陈志强','讲师','01','1990-07-20','计算机与通信工程学院','','13800000002','chenzq@ustb.edu.cn','德国','慕尼黑工业大学','2027-04-01','2027-09-30','182','开展人工智能方向合作研究','IELTS','6.5','1','0','CW-2026-002','1','01','2026-11-21 10:30:00');

-- ===== M2 因公外派：审批记录 =====
INSERT INTO exg_ob_approval (approval_id, apply_id, approval_seq, approval_node, approval_dept, approver_name, emp_id, approval_result, approval_opinion, approved_at, is_final) VALUES ('D15-SP-2026-000001','D15-SQ-2026-0001','1','师资管理审核','人事处','周敏','E000010001','03','符合选派条件，同意推荐','2026-11-22','0');
INSERT INTO exg_ob_approval (approval_id, apply_id, approval_seq, approval_node, approval_dept, approver_name, emp_id, approval_result, approval_opinion, approved_at, is_final) VALUES ('D15-SP-2026-000002','D15-SQ-2026-0001','2','科研院审核','科研院','孙梅','G000000001','03','科研基础良好，同意','2026-11-23','0');

-- ===== M2 因公外派：立项备案 =====
INSERT INTO exg_ob_filing (filing_id, apply_id, emp_id, approve_date, approved_months, approved_departure_date, approved_return_date, filing_dept, filing_handler, archive_dept, filing_status) VALUES ('D15-BA-2026-000001','D15-SQ-2026-0001','T000010001','2026-11-24','12','2027-03-01','2028-02-28','人事处','林建华','教务处','03');

-- ===== M2 因公外派：出访与回国 =====
INSERT INTO exg_ob_trip_record (trip_id, filing_id, emp_id, host_country, actual_departure_date, actual_return_date, actual_days, departure_port, return_port, flight_no, on_time_flag, overdue_days, return_register_time, data_source, trip_status) VALUES ('D15-CF-2026-000001','D15-BA-2026-000001','T000010001','美国','2027-03-01','2028-02-28','364','北京首都机场','北京首都机场','CA983','1','0','2028-02-28','教师登记','02');

-- ===== M2 因公外派：总结与成果 =====
INSERT INTO exg_ob_summary (summary_id, trip_id, emp_id, report_title, submitted_at, on_time_flag, outcome_brief, paper_count, patent_count, course_count, csc_ack_flag, audit_result) VALUES ('D15-ZJ-2026-000001','D15-CF-2026-000001','T000010001','赴美合作研究总结报告','2028-03-15 10:00:00','1','完成管理科学方向合作研究，发表论文','2','0','1','1','02');

-- ===== M2 因公外派：经费核销 =====
INSERT INTO exg_ob_expense_claim (claim_id, trip_id, emp_id, claim_time, intl_travel_fee, accommodation_fee, living_fee, visa_insurance_fee, other_fee, total_fee, self_paid_amount, total_funding, receipt_count, project_id, audit_status) VALUES ('D15-HX-2026-000001','D15-CF-2026-000001','T000010001','2028-03-20','15000','30000','60000','3000','2000','110000','0','110000','12','CW-2026-001','01');

-- ===== M4 国际访学：项目公告 =====
INSERT INTO exg_vst_project (project_id, project_name, publish_dept, host_country, partner_school, visit_start_date, visit_end_date, apply_start_date, apply_end_date, apply_condition, announcement_content, published_at) VALUES ('XM2026001','2027 春季英国剑桥大学访学','教务处','英国','剑桥大学','2027-02-20','2027-06-30','2026-11-10','2026-12-15','GPA>=3.0，IELTS>=6.5','面向本科生开展一学期访学','2026-11-10');
INSERT INTO exg_vst_project (project_id, project_name, publish_dept, host_country, partner_school, visit_start_date, visit_end_date, apply_start_date, apply_end_date, apply_condition, announcement_content, published_at) VALUES ('XM2026002','2027 春季新加坡国立大学访学','教务处','新加坡','新加坡国立大学','2027-02-20','2027-06-30','2026-11-12','2026-12-20','GPA>=3.2，IELTS>=6.0','面向本科生开展一学期访学','2026-11-12');

-- ===== M4 国际访学：申请 =====
INSERT INTO exg_vst_application (apply_id, project_id, student_id, abroad_apply_file, language_cert_file, course_plan_file, commitment_file, apply_date, apply_status) VALUES ('SQ20260001','XM2026001','U202440001','/file/vst/apply001.pdf','/file/vst/ielts001.pdf','/file/vst/course001.pdf','/file/vst/commit001.pdf','2026-11-20','02');
INSERT INTO exg_vst_application (apply_id, project_id, student_id, abroad_apply_file, language_cert_file, course_plan_file, commitment_file, apply_date, apply_status) VALUES ('SQ20260002','XM2026002','U202440002','/file/vst/apply002.pdf','/file/vst/ielts002.pdf','/file/vst/course002.pdf','/file/vst/commit002.pdf','2026-11-21','01');

-- ===== M4 国际访学：备案审核 =====
INSERT INTO exg_vst_review (review_id, apply_id, person_id, review_dept, reviewer, review_date, review_result, review_opinion) VALUES ('SH20260001','SQ20260001','P_U202440001','教务处','林建华','2026-11-22','03','材料齐全，同意备案');

-- ===== M4 国际访学：出境台账 =====
INSERT INTO exg_vst_departure (departure_id, apply_id, student_id, host_country, partner_school, departure_date, planned_return_date, actual_return_date, return_status) VALUES ('CJ20260001','SQ20260001','U202440001','英国','剑桥大学','2027-02-20','2027-06-30',NULL,'02');

-- ===== M3 来华留学生：申请 =====
INSERT INTO exg_is_application (apply_id, name_cn, name_en, gender, birth_date, nationality, passport_no, passport_expiry, contact_info, apply_college_major, degree_level, study_period, student_category, scholarship_program, apply_date, apply_status) VALUES ('APP20260001','穆勒','Alex Mueller','01','2004-05-10','德国','E12345678','2030-05-10','alex@example.com','计算机与通信工程学院/计算机科学与技术','本科','2027-09 至 2031-07','中国政府奖学金生','中国政府奖学金','2026-11-18','03');

-- ===== M3 来华留学生：录取 =====
INSERT INTO exg_is_admission (admission_id, apply_id, passport_no, admitted_college_major, degree_level, study_period, scholarship_program, notice_no, jw_type, jw_no, register_deadline, admission_date) VALUES ('ADM20260001','APP20260001','E12345678','计算机与通信工程学院/计算机科学与技术','本科','2027-09 至 2031-07','中国政府奖学金','NTC20260001','JW201','JW20120260001','2027-08-25','2026-12-05');

-- ===== M3 来华留学生：证件 =====
INSERT INTO exg_is_visa (visa_id, student_or_apply_no, passport_no, passport_issue_date, passport_expiry, visa_no, visa_type, residence_permit_no, residence_permit_expiry, entry_date, register_info) VALUES ('ZJ20260001','I20260001','E12345678','2020-05-10','2030-05-10','V20260001','学生签证','RP20260001','2028-09-01','2026-08-30','2026-09-01 李老师');

-- ===== M3 来华留学生：HSK =====
INSERT INTO exg_is_hsk (hsk_id, student_id, hsk_level, listening_score, reading_score, writing_score, total_score, exam_date, cert_no, verify_result, verify_info, delay_graduation_flag) VALUES ('HSK20260001','I20260001','HSK5级','80','75','70','225','2026-09-15','HSK20260915001','02','2026-09-20 李老师','0');

-- ===== M3 来华留学生：年度评审 =====
INSERT INTO exg_is_annual_review (review_id, student_id, academic_year, scholarship_program, review_conclusion, review_materials, reviewer, review_date, follow_up_result) VALUES ('ND20260001','I20260001','2026-2027','中国政府奖学金','合格','成绩单、出勤记录','孙梅','2026-11-25','');

-- ===== M1 国内交流生：名额 =====
INSERT INTO exg_quota (quota_id, term, college_name, major_id, major_name, org_id, person_id, available_quota, used_quota, publisher_name, published_at) VALUES ('LX-QUO-2026001','2026-2027-1','计算机与通信工程学院','080901','计算机科学与技术','ORG002','P_A000000001','5','2','林建华','2026-11-10');
INSERT INTO exg_quota (quota_id, term, college_name, major_id, major_name, org_id, person_id, available_quota, used_quota, publisher_name, published_at) VALUES ('LX-QUO-2026002','2026-2027-1','经济管理学院','120102','信息管理与信息系统','ORG001','P_A000000001','3','1','林建华','2026-11-10');

-- ===== M1 国内交流生：申请 =====
INSERT INTO exg_application (apply_id, student_name, home_school, home_student_no, id_card_no, apply_college_name, apply_major_name, apply_term, contact_email, person_id, apply_status, submitted_at, updated_at) VALUES ('LX-APP-2026032','李明','东北大学','2024010215','110101200401010000','计算机与通信工程学院','计算机科学与技术','2026-2027-1','liming@example.com','P_U202340004','01','2026-11-20 09:00:00','2026-11-20 09:00:00');

-- ===== M1 国内交流生：录取 =====
INSERT INTO exg_admission (admission_id, apply_id, student_name, college_name, major_name, term, interview_score, approver_name, person_id, admission_status, admission_time) VALUES ('LX-ADM-2026019','LX-APP-2026032','李明','计算机与通信工程学院','计算机科学与技术','2026-2027-1','88','吴海峰','P_U202340004','03','2026-12-05');

-- ===== M5 国内院校访学：登记备案 =====
INSERT INTO exg_dv_filing (filing_id, student_id, host_school, visit_location, start_date, planned_return_date, visit_reason, filing_date, filing_status) VALUES ('BA20260001','U202340004','清华大学','北京市','2027-03-01','2027-08-31','国内校际交流访学','2026-11-23','03');

-- ===== M6 外籍专家：工号 + 备案材料 =====
INSERT INTO exg_ft_teacher (emp_id, emp_name, org_id, org_name, employ_status) VALUES ('EX20260001','Alex Mueller','ORG002','计算机与通信工程学院','03');
INSERT INTO exg_ft_filing_material (filing_id, emp_id, passport_file, degree_file, criminal_record_file, health_file, resume_file, recommendation_file, material_status, submit_date) VALUES ('WG20260001','EX20260001','/file/ft/passport.pdf','/file/ft/degree.pdf','/file/ft/criminal.pdf','/file/ft/health.pdf','/file/ft/resume.pdf','/file/ft/rec.pdf','03','2026-11-20');