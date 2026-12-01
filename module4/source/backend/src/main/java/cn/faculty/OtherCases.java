package cn.faculty;

import static cn.faculty.Core.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
class OtherCases {
    private final Core db;
    private final TrainingPlans plans;

    OtherCases(Core db, TrainingPlans plans) {
        this.db = db;
        this.plans = plans;
    }

    Cases.Transition act(Map<String, Object> row, String actor, String action, String opinion, Map<String, Object> form) {
        var payload = db.object(row.get("payload"));
        if ("RETURN".equals(action) || "REJECT".equals(action)) {
            required(opinion, 1, 500, "处理意见");
            if ("ABROAD".equals(row.get("biz_type"))) db.sql.update("""
                UPDATE t_abroad SET apply_status=?,lock_version=lock_version+1 WHERE abroad_id=?
                """, action, row.get("biz_id"));
            return transition(action.equals("RETURN") ? "RETURNED" : "REJECTED", null, payload, null);
        }
        return switch (string(row, "biz_type")) {
            case "TRAINING" -> training(row, payload, action, opinion, form);
            case "ABROAD" -> abroad(row, payload, actor, action, opinion, form);
            case "MOVE" -> movement(row, actor, payload, action, opinion);
            default -> throw Problem.invalid("该业务不支持此动作。");
        };
    }

    private Cases.Transition training(Map<String, Object> row, Map<String, Object> payload, String action,
                                      String opinion, Map<String, Object> form) {
        String number = string(row, "biz_id");
        String employee = string(row, "emp_id");
        if (action.equals("SUBMIT")) {
            var plan = plans.requirePublishedMember(string(payload, "planId"), employee);
            state(db.count("""
                SELECT COUNT(*) FROM t_training WHERE emp_id=? AND
                  (plan_id=? OR (train_name=? AND train_type=? AND start_date=?))
                """, employee, plan.get("plan_id"), plan.get("name"), plan.get("train_type"), plan.get("start_date")) == 0,
                "该人员已登记相同培训。");
            db.sql.update("""
                INSERT INTO t_training(train_id,emp_id,train_name,train_type,start_date,plan_id)
                VALUES (?,?,?,?,?,?)
                """, number, employee, plan.get("name"), plan.get("train_type"), plan.get("start_date"), plan.get("plan_id"));
            payload.put("name", plan.get("name"));
            payload.put("trainType", plan.get("train_type"));
            payload.put("startDate", plan.get("start_date").toString());
            return transition("REGISTERED", "HR", payload, db.map("plan_id", plan.get("plan_id")));
        }
        boolean correcting="CORRECT_HOURS".equals(action);
        required(opinion,correcting ? 3 : 1,500,correcting ? "学时更正原因及依据" : "结业核验意见");
        var before=db.one("SELECT real_hour,finish_date,finish_flag FROM t_training WHERE train_id=?",number);
        if (correcting) require(db.count("""
            SELECT COUNT(*) FROM t_attachment WHERE case_id=? AND scan_status='VALIDATED'
            AND created_at >= (SELECT MAX(acted_at) FROM t_case_action WHERE case_id=? AND action_code IN ('VERIFY','CORRECT_HOURS'))
            """,row.get("case_id"),row.get("case_id"))>0,"更正前请上传本次更正的依据材料。");
        LocalDate finish = date(string(form, "finishDate"), "结业日期");
        LocalDate start = date(string(payload, "startDate"), "开始日期");
        require(!finish.isBefore(start) && !finish.isAfter(db.today()), "结业日期须在开始日期与当前日期之间。");
        if ("04".equals(payload.get("trainType")) && payload.get("planId") != null) {
            state(db.count("""
                SELECT COUNT(*) FROM t_abroad WHERE training_id=? AND apply_status='BACK' AND actual_back_date<=?
                """, number, finish) > 0, "请先完成关联出国申请的归国核验，结业日期须在归国当天或之后。");
        }
        boolean legacy = payload.get("planId") == null;
        require(db.count("""
            SELECT COUNT(*) FROM t_attachment WHERE case_id=? AND scan_status='VALIDATED' AND (? OR uploaded_by=?)
            """, row.get("case_id"), legacy, employee) > 0, "请参训教师先上传结业证明。");
        state(db.count("""
            SELECT COUNT(*) FROM t_attachment a JOIN t_case c ON c.case_id=a.case_id
            JOIN t_attachment proof ON proof.case_id=? AND proof.sha256=a.sha256
            WHERE c.biz_type='TRAINING' AND c.emp_id=? AND c.status='CLOSED' AND c.case_id<>?
            """, row.get("case_id"), employee,row.get("case_id")) == 0, "已有认定记录使用同一证明。");
        var rule = db.rule("TRAINING", finish);
        BigDecimal factor = db.decode(rule.get("payload")).path("factor").decimalValue();
        BigDecimal reported = decimal(form.get("hours"), "核验原始学时");
        require(reported.signum() >= 0 && reported.compareTo(new BigDecimal("999.5")) <= 0 && reported.stripTrailingZeros().scale() <= 1,
            "学时须在 0–999.5 之间，最多一位小数。");
        BigDecimal hours = reported.multiply(factor).setScale(1, RoundingMode.HALF_UP);
        require(hours.signum() >= 0 && hours.compareTo(new BigDecimal("999.5")) <= 0, "认定学时超出允许范围。");
        db.sql.update("""
            UPDATE t_training SET real_hour=?,finish_flag='1',finish_date=?,lock_version=lock_version+1 WHERE train_id=?
            """, hours, finish, number);
        payload.put("finishDate", finish.toString());
        payload.put("realHour", hours);
        payload.put("ruleVersion", rule.get("version_no"));
        return new Cases.Transition("CLOSED", null, number(rule, "rule_id"), payload,
            db.map("reported_hours", reported, "factor", factor, "recognized_hours", hours, "finish_date", finish,
                "before",before,"after",db.map("real_hour",hours,"finish_date",finish),"reason",opinion));
    }

    private Cases.Transition abroad(Map<String, Object> row, Map<String, Object> payload, String actor,
                                    String action, String opinion, Map<String, Object> form) {
        String number = string(row, "biz_id");
        return switch (action) {
            case "SUBMIT" -> {
                String type = string(payload, "abroadType");
                db.code("ABROAD_TYPE", type);
                String country = required(string(payload, "country"), 1, 30, "国家或地区");
                LocalDate start = date(string(payload, "startDate"), "计划出境日期");
                LocalDate end = date(string(payload, "endDate"), "预计归国日期");
                require(!end.isBefore(start), "预计归国日期不能早于计划出境日期。");
                require(hasProof(row), "提交前请上传演示邀请或审批材料。");
                state(db.count("""
                    WITH RECURSIVE ancestors AS (
                        SELECT org_id,parent_id FROM t_org WHERE org_id=? UNION DISTINCT
                        SELECT o.org_id,o.parent_id FROM t_org o JOIN ancestors a ON o.org_id=a.parent_id
                    )
                    SELECT COUNT(*) FROM t_user_scope s JOIN t_user u ON u.user_id=s.user_id
                    WHERE s.role_code='COLLEG' AND s.user_id<>? AND u.user_status='00' AND u.role_code<>'NEW'
                        AND s.valid_from<=? AND (s.valid_to IS NULL OR s.valid_to>?)
                        AND (s.scope_mode='ALL' OR (s.scope_mode='ORG' AND s.org_scope=?)
                            OR (s.scope_mode='TREE' AND s.org_scope IN (SELECT org_id FROM ancestors)))
                    """, row.get("org_id"), row.get("emp_id"), db.now(), db.now(), row.get("org_id")) > 0,
                    "当前机构缺少有权审核该申请的学院工作人员账号。");
                String training = optional(string(payload, "trainingId"), 12, "境外培训记录");
                if ("03".equals(type)) {
                    require(training != null, "请选择已登记的本人境外培训。");
                    state(db.count("""
                        SELECT COUNT(*) FROM t_training t JOIN t_case c ON c.biz_type='TRAINING' AND c.biz_id=t.train_id
                        WHERE t.train_id=? AND t.emp_id=? AND t.train_type='04' AND c.status='REGISTERED'
                        """, training, row.get("emp_id")) == 1, "只能关联本人尚未认定学时的境外培训。");
                    state(db.count("""
                        SELECT COUNT(*) FROM t_abroad WHERE training_id=? AND abroad_id<>?
                            AND apply_status IN ('SUBMIT','APPR','OUT','BACK')
                        """, training, number) == 0, "该培训已有一条有效出国申请。");
                } else require(training == null, "只有培训类出国申请可以关联培训记录。");
                if (db.count("SELECT COUNT(*) FROM t_abroad WHERE abroad_id=?", number) == 0) {
                    db.sql.update("""
                        INSERT INTO t_abroad(abroad_id,emp_id,abroad_type,country,start_date,end_date,training_id,apply_status)
                        VALUES (?,?,?,?,?,?,?,'SUBMIT')
                        """, number, row.get("emp_id"), type, country, start, end, training);
                } else {
                    db.sql.update("""
                        UPDATE t_abroad SET abroad_type=?,country=?,start_date=?,end_date=?,training_id=?,apply_status='SUBMIT',
                            lock_version=lock_version+1 WHERE abroad_id=?
                        """, type, country, start, end, training, number);
                }
                yield transition("PENDING", "COLLEG", payload, training == null ? null : db.map("training_id", training));
            }
            case "APPROVE" -> {
                required(opinion,1,500,"审核意见");
                if ("COLLEG".equals(row.get("current_node"))) {
                    payload.remove("approvalDoc");
                    yield transition("PENDING","HR",payload,db.map("stage","COLLEGE_INITIAL_REVIEW"));
                }
                state("HR".equals(row.get("current_node")),"当前环节不能作人事审批。");
                yield transition("PERMIT_PENDING","HR",payload,db.map("stage","HR_APPROVED"));
            }
            case "CONFIRM_PERMIT" -> {
                required(opinion,1,500,"模拟批件确认意见");
                String approval = required(string(form, "approvalDoc"), 3, 30, "模拟批件文号");
                db.sql.update("UPDATE t_abroad SET approve_doc=?,apply_status='APPR',lock_version=lock_version+1 WHERE abroad_id=?",
                    approval, number);
                payload.put("approvalDoc", approval);
                yield transition("APPROVED", null, payload, db.map("approval_doc", approval, "source", "SIMULATED"));
            }
            case "DEPART" -> {
                state("01".equals(db.employee(string(row,"emp_id"),false).get("emp_status")),"当前人员已非在职，不能登记出境。");
                LocalDate departed = date(string(form, "departDate"), "出境登记日期");
                LocalDate plan = date(string(payload, "startDate"), "计划出境日期");
                require(!departed.isBefore(plan) && !departed.isAfter(db.today()), "出境登记日期须在计划出境日和当前日期之间。");
                db.sql.update("UPDATE t_abroad SET apply_status='OUT',lock_version=lock_version+1 WHERE abroad_id=?", number);
                payload.put("departDate", departed.toString());
                yield transition("OUT", null, payload, db.map("departure_date", departed));
            }
            case "BACK" -> {
                LocalDate back = date(string(form, "backDate"), "实际归国日期");
                LocalDate departed = date(string(payload, "departDate"), "出境登记日期");
                require(!back.isBefore(departed) && !back.isAfter(db.today()), "实际归国日期须在出境日和当前日期之间。");
                int evidenceCount = db.count("""
                    SELECT COUNT(*) FROM t_attachment a WHERE a.case_id=? AND a.scan_status='VALIDATED'
                    AND a.created_at >= (SELECT MAX(acted_at) FROM t_case_action WHERE case_id=? AND action_code='DEPART')
                    """, row.get("case_id"), row.get("case_id"));
                require(evidenceCount > 0, "归国核验前请上传出境登记后的演示证明。");
                db.sql.update("""
                    UPDATE t_abroad SET apply_status='BACK',actual_back_date=?,lock_version=lock_version+1 WHERE abroad_id=?
                    """, back, number);
                db.sql.update("""
                    UPDATE t_notice SET status='CLOSED',closed_at=?,closed_by=?,resolution='实际归国已核验。'
                    WHERE biz_type='ABROAD' AND biz_id=? AND notice_type='ABROAD_OVERDUE' AND status='OPEN'
                    """, db.now(), actor, number);
                payload.put("backDate", back.toString());
                yield transition("CLOSED", null, payload, db.map("actual_back_date", back));
            }
            default -> throw Problem.invalid("未知的出国境办理动作。");
        };
    }

    private Cases.Transition movement(Map<String, Object> row, String actor, Map<String, Object> payload, String action, String opinion) {
        String type = string(payload, "moveType");
        db.code("MOVE_TYPE", type);
        LocalDate effective = date(string(payload, "effectDate"), "生效日期");
        String reason = required(string(payload, "reason"), 3, 100, "异动原因");
        String employee = string(row, "emp_id");
        String targetOrg = optional(string(payload, "targetOrg"), 6, "目标机构");
        String post = optional(string(payload, "targetPost"), 2, "目标岗位");
        if ("POST".equals(type) || "REHIRE".equals(type)) {
            require(targetOrg != null && post != null, "请填写目标机构和岗位。");
            db.one("SELECT org_id FROM t_org WHERE org_id=?", targetOrg);
            db.access(actor).need(employee, targetOrg, action.equals("SUBMIT") ? "HR" : "LEAD");
            db.code("POST", post);
            if ("TEACHER".equals(db.assessmentFamily(post))) db.code("TEACHER_TYPE", string(payload, "targetTeacherType"));
        } else {
            require(targetOrg == null && post == null && optional(string(payload, "targetTeacherType"), 2, "教师岗位类型") == null,
                "此类异动无需填写目标岗位或机构。");
        }
        String state = string(db.employee(employee, false), "emp_status");
        state(type.equals("REHIRE") ? !state.equals("01") : state.equals("01"), "当前人员状态不满足异动条件。");
        if (action.equals("SUBMIT")) return transition("PENDING", "LEAD", payload, null);

        required(opinion, 1, 500, "批准与交接核验意见");
        boolean exit = List.of("EXIT","RETIRE").contains(type);
        String handover = exit ? string(payload, "handover") : "2";
        String assets = exit ? string(payload, "assets") : "02";
        if (exit) require(handover != null && assets != null && List.of("1","2").contains(handover)
            && List.of("01","02").contains(assets) && hasProof(row), "离职或退休需核验交接、资产归还和证明。");
        state(db.count("""
            SELECT COUNT(*) FROM t_case WHERE biz_type='MOVE' AND emp_id=? AND status='SCHEDULED'
            """, employee) == 0, "该人员已有一项待生效的异动。");
        db.sql.update("""
            INSERT INTO t_movement(move_id,emp_id,move_type,effect_date,reason,handover_flag,asset_return,approve_id,target_org_id,target_post_type)
            VALUES (?,?,?,?,?,?,?,?,?,?)
            """, row.get("biz_id"), employee, type, effective, reason, handover, assets, actor, targetOrg, post);
        return transition("SCHEDULED", null, payload, db.map("effective_date", effective, "approved_by", actor));
    }

    private boolean hasProof(Map<String, Object> row) {
        return db.count("SELECT COUNT(*) FROM t_attachment WHERE case_id=? AND scan_status='VALIDATED'", row.get("case_id")) > 0;
    }

    void cancelAbroad(String serial) {
        db.sql.update("UPDATE t_abroad SET apply_status='CANCEL',lock_version=lock_version+1 WHERE abroad_id=?", serial);
    }

    private Cases.Transition transition(String status, String node, Map<String, Object> body, Map<String, Object> evidence) {
        return new Cases.Transition(status, node, null, body, evidence);
    }

    static LocalDate date(String value, String label) {
        try { return LocalDate.parse(value == null ? "" : value); }
        catch (DateTimeParseException error) { throw Problem.invalid(label + "格式无效。"); }
    }
}

