-- 为 03 组代码提供班级统一库的兼容视图
-- 目标库：course_grade_mgmt（班级统一 schema）
-- 说明：视图只做表名/列名映射，数据仍在班级统一表中

CREATE OR REPLACE VIEW course AS
SELECT course_id, course_name, course_type, credit,
       NULL AS assess_type, org_id AS open_college, NULL AS course_level
FROM aca_course;

CREATE OR REPLACE VIEW teaching_class AS
SELECT tc_id, term, course_id, emp_id AS teacher_id, class_ids,
       capacity, tc_type, tc_status, actual_num
FROM aca_teaching_class;

CREATE OR REPLACE VIEW lesson_class AS SELECT * FROM sel_lesson_class;
CREATE OR REPLACE VIEW round_class AS SELECT * FROM sel_round_class;
CREATE OR REPLACE VIEW select_limit AS SELECT * FROM sel_select_limit;
CREATE OR REPLACE VIEW sc AS SELECT * FROM sel_sc;

CREATE OR REPLACE VIEW score AS
SELECT score_id, sc_id, exam_type, exam_flag, score_type, usual_ratio, usual_score,
       exam_score, total_score, score_level, grade_point, is_final, score_status,
       input_teacher_id, submitted_at AS submit_time, published_at AS publish_time
FROM sel_score;

CREATE OR REPLACE VIEW score_audit AS
SELECT audit_id, lesson_no, submitted_at AS submit_time, verify_code, auditor_id,
       audit_result, audit_opinion, reviewed_at AS audit_time
FROM sel_score_audit;

CREATE OR REPLACE VIEW score_correction AS
SELECT apply_id, score_id, apply_teacher_id, old_score, new_score, old_level, new_level,
       apply_reason, submitted_at AS apply_time, apply_status, college_auditor_id,
       college_audit_opinion, college_audit_time, auditor_id, audit_opinion,
       reviewed_at AS audit_time
FROM sel_score_correction;

CREATE OR REPLACE VIEW select_round AS
SELECT round_id, term, round_name, round_type, target_level, start_at AS start_time,
       end_at AS end_time, max_credit, select_mode, allow_retake, retake_ignore_conflict,
       round_status, notice_content, published_at AS publish_time, approver_id,
       approved_at AS approve_time, approve_opinion
FROM sel_select_round;

CREATE OR REPLACE VIEW select_log AS
SELECT log_id, student_id, tc_id, round_id, action_type, operator_id,
       operated_at AS action_time, remark
FROM sel_select_log;

CREATE OR REPLACE VIEW stu_gpa AS
SELECT student_id, earned_credit, failed_credit, gpa, avg_score, major_rank,
       major_rank_total, updated_at AS update_time
FROM sel_stu_gpa;

CREATE OR REPLACE VIEW stu_term_gpa AS
SELECT student_id, term, term_credit, term_failed_credit, updated_at AS update_time
FROM sel_stu_term_gpa;

CREATE OR REPLACE VIEW tc_eval_result AS SELECT * FROM sel_tc_eval_result;
CREATE OR REPLACE VIEW teach_eval AS SELECT * FROM sel_teach_eval;

CREATE OR REPLACE VIEW program_course AS
SELECT major_id, grade, course_id FROM aca_program_course;

CREATE OR REPLACE VIEW schedule_result AS
SELECT sched_id AS schedule_id, tc_id, week_range, week_day, start_slot, end_slot, room_id
FROM aca_schedule_result;

CREATE OR REPLACE VIEW scheme_assignment AS
SELECT student_id, scheme_id, direction_id,
       valid_from AS effective_from, valid_to AS effective_to
FROM grad_scheme_assignment;

CREATE OR REPLACE VIEW scheme_course AS
SELECT scheme_id, course_id, direction_id, course_category, suggest_term
FROM grad_scheme_course;

CREATE OR REPLACE VIEW student AS
SELECT s.student_id,
       p.person_name AS student_name,
       s.grade,
       NULL AS degree_level,
       c.class_name,
       s.major_id,
       s.org_id AS college_id,
       NULL AS final_enroll
FROM std_student s
LEFT JOIN sys_person p ON p.person_id = s.person_id
LEFT JOIN aca_class c ON c.class_id = s.class_id;

CREATE OR REPLACE VIEW sys_code_dict AS
SELECT dict_id, dict_type AS dict_group, item_code AS dict_code, item_name AS dict_name,
       NULL AS remark, IF(item_status = '01', 1, 0) AS is_enabled,
       effective_from AS update_time
FROM al_dict_item;

CREATE OR REPLACE VIEW t_employee AS
SELECT emp_id, emp_name, org_id FROM hr_employee;

CREATE OR REPLACE VIEW exchange_score_convert AS
SELECT convert_id, student_id, exchange_apply_id, term, stat_stage, host_school,
       ext_course_code, ext_course_name, ext_credit, ext_score_raw, ext_scale_type,
       course_id, score_type, converted_score, converted_level, grade_point, is_final,
       proof_no, proof_file_id, version_no, audit_status, submitted_at AS apply_time,
       college_auditor_id, college_audit_opinion, college_audit_time,
       school_auditor_id, school_audit_opinion, school_audit_time
FROM sel_exchange_score_convert;
