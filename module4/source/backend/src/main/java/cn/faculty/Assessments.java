package cn.faculty;

import static cn.faculty.AssessmentScores.RESULTS;
import static cn.faculty.Core.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/assess-results")
class Assessments {
    private final Core db;
    private final Cases cases;
    private final Exchange exchange;
    private final AssessmentPolicy policy;
    private final AssessmentScores scores;
    private final int publicationMinutes;

    Assessments(Core db, Cases cases, Exchange exchange, AssessmentPolicy policy, AssessmentScores scores, @Value("${faculty.publication-minutes}") int publicationMinutes) {
        this.db = db;
        this.cases = cases;
        this.exchange = exchange;
        this.policy = policy;
        this.scores = scores;
        if (publicationMinutes < 0) throw new IllegalArgumentException("Publication duration cannot be negative");
        this.publicationMinutes = publicationMinutes;
    }

    record Action(String action, Integer expectedVersion, String requestKey, String opinion, String grade,
                  Boolean eligible, Boolean veto, Boolean tieConfirmed) {}

    @GetMapping
    Map<String, Object> list(Authentication auth, @RequestParam(defaultValue = "") String year,
            @RequestParam(required = false) Long batchId, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        var filter = db.access(auth.getName()).filter("r.emp_id", "c.org_id", "SELF", "HR", "COLLEG", "LEAD");
        String condition = " WHERE " + filter.where() + " AND (?='' OR r.assess_year=?) AND (? IS NULL OR r.batch_id=?)";
        var results = db.rows(RESULTS + condition + " ORDER BY r.assess_year DESC,r.result_id LIMIT ? OFFSET ?",
            filter.with(year, year, batchId, batchId, pageSize(size), pageOffset(page, size)));
        results.forEach(row -> row.remove("payload"));
        return db.map("items", results, "total",
            db.count("SELECT COUNT(*) FROM (" + RESULTS + condition + ") AS filtered", filter.with(year, year, batchId, batchId)));
    }

    @GetMapping("/{id}")
    Map<String, Object> get(Authentication auth, @PathVariable int id) {
        var row = result(id);
        var access = db.access(auth.getName());
        visible(row, access);
        return detail(row, access);
    }

    @PostMapping("/{id}/actions")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> action(Authentication auth, @PathVariable int id, @RequestBody Action form) {
        String actor = auth.getName();
        var row = result(id);
        var access = db.access(actor);
        visible(row, access);
        policy.lockBatch(row.get("batch_id"));
        var batch = db.one("SELECT quota_a,rule_id FROM t_assess_batch WHERE batch_id=? FOR UPDATE", row.get("batch_id"));
        row = result(id);
        String action = required(form.action(), 4, 24, "考核动作");
        String key = required(form.requestKey(), 8, 64, "请求号");
        String opinion = optional(form.opinion(), 500, "处理意见");
        String digest = db.hash(db.encode(form));
        var previous = db.rows("SELECT operator_id,request_digest FROM t_case_action WHERE case_id=? AND request_key=?",
            row.get("case_id"), key);
        if (!previous.isEmpty()) {
            if (!actor.equals(previous.getFirst().get("operator_id"))) throw Problem.forbidden();
            state(digest.equals(previous.getFirst().get("request_digest")), "请求号已用于不同办理内容。");
            return detail(row, access);
        }
        state(Objects.equals(integer(row, "expected_version"), form.expectedVersion()), "考核结果已更新，请刷新。");
        if (!actions(row, access).contains(action)) throw Problem.forbidden();
        if (List.of("CONFIRM","PROPOSE","APPROVE","PUBLISH","ARCHIVE","DELIVER_REVIEW").contains(action)) policy.fresh(row);
        var payload = db.object(row.get("payload"));
        var rule = db.rule(number(batch, "rule_id"));
        String status = string(row, "status");
        if ("RECALCULATE".equals(action)) {
            scores.calculateOne(row,rule,actor);
            var recalculated=result(id);
            cases.append(number(row,"case_id"),actor,action,opinion,status,string(recalculated,"status"),key,digest,integer(recalculated,"expected_version"),null);
            db.audit(actor,action,"ASSESS",id,null);
            return get(auth,id);
        }
        String next = switch (action) {
            case "REMIND" -> {
                required(opinion,3,500,"催办方式与说明");
                payload.put("reminder",db.map("at",db.now(),"by",actor,"note",opinion));
                db.sql.update("""
                    INSERT INTO t_notice(notice_type,owner_id,dedup_key,status,biz_type,biz_id,org_id,message)
                    VALUES ('ASSESS_CONFIRM',?,?,'OPEN','ASSESS',?,?,?)
                    ON DUPLICATE KEY UPDATE status='OPEN',message=VALUES(message),closed_at=NULL,closed_by=NULL,resolution=NULL
                    """,row.get("emp_id"),"ASSESS_CONFIRM:"+id+":"+row.get("current_revision"),String.valueOf(id),row.get("org_id"),"请核对 "+row.get("assess_year")+" 年考核结果。"+opinion);
                yield status;
            }
            case "DELIVER_REVIEW" -> {
                required(opinion,10,500,"送达凭证编号、送达方式及授权继续办理依据");
                state(payload.get("reminder")!=null,"请先记录催办，再凭送达或授权依据继续复核。");
                payload.put("delivery",db.map("at",db.now(),"by",actor,"basis",opinion,"本人确认",false));
                yield "REVIEWED";
            }
            case "CONFIRM" -> "CONFIRMED";
            case "OBJECT" -> {
                required(opinion, 1, 500, "异议内容");
                if ("PUBLISHED".equals(status)) state(db.now().isBefore(
                    Leave.time(string(payload, "publication_until"), "公示截止时间")), "公示异议期已结束。");
                payload.put("objected_from", status);
                db.sql.update("UPDATE t_assess_result SET result_status='04',lock_version=lock_version+1 WHERE result_id=?", id);
                yield "OBJECTED";
            }
            case "RESOLVE" -> {
                required(opinion, 2, 500, "复核答复与送达说明");
                String origin = string(payload, "objected_from");
                payload.remove("objected_from");
                if ("PROPOSED".equals(origin)) {
                    payload.remove("proposed_grade");
                    payload.remove("eligible");
                    payload.remove("veto");
                }
                db.sql.update("UPDATE t_assess_result SET result_status=?,lock_version=lock_version+1 WHERE result_id=?",
                    "PUBLISHED".equals(origin) ? "03" : "02", id);
                yield "PUBLISHED".equals(origin) ? origin : "REVIEWED";
            }
            case "PROPOSE" -> {
                required(opinion, 2, 500, "学院评议意见");
                require(form.eligible() != null && form.veto() != null, "请核验优秀资格和否决项。");
                db.sql.update("UPDATE t_assess_quota SET grading_started=TRUE WHERE assess_year=? AND org_id=?",row.get("assess_year"),row.get("quota_org_id"));
                String grade = validateGrade(form.grade(), row, rule, form.eligible(), form.veto());
                payload.put("eligible", form.eligible());
                payload.put("veto", form.veto());
                payload.put("proposed_grade", grade);
                yield "PROPOSED";
            }
            case "APPROVE" -> {
                required(opinion, 2, 500, "审定意见");
                String grade = validateGrade(form.grade(), row, rule, Boolean.TRUE.equals(payload.get("eligible")), Boolean.TRUE.equals(payload.get("veto")));
                if (grade.equals("A")) verifyQuota(row, batch, form.tieConfirmed());
                db.sql.update("UPDATE t_assess_result SET grade=?,lock_version=lock_version+1 WHERE result_id=?", grade, id);
                yield "APPROVED";
            }
            case "PUBLISH" -> {
                for (var peer : db.rows(RESULTS+" WHERE r.batch_id=?",row.get("batch_id"))) {
                    if (!"ARCHIVED".equals(peer.get("status"))) policy.fresh(peer);
                }
                state(db.count("""
                    SELECT COUNT(*) FROM t_assess_result r JOIN t_case c ON c.biz_type='ASSESS' AND c.biz_id=CAST(r.result_id AS CHAR)
                    WHERE r.batch_id=? AND (c.status='OBJECTED' OR (r.current_revision=1 AND r.grade IS NULL))
                    """, row.get("batch_id")) == 0, "本批次仍有未审定结果或待处理异议。");
                var now = db.now();
                payload.put("published_at", now.toString());
                payload.put("publication_until", now.plusMinutes(publicationMinutes).toString());
                db.sql.update("""
                    UPDATE t_assess_result SET public_status='01',result_status='03',lock_version=lock_version+1 WHERE result_id=?
                    """, id);
                yield "PUBLISHED";
            }
            case "ARCHIVE" -> {
                state(!db.now().isBefore(Leave.time(string(payload, "publication_until"), "公示截止时间")), "公示尚未结束。");
                db.sql.update("""
                    UPDATE t_assess_result SET public_status='02',result_status='01',lock_version=lock_version+1 WHERE result_id=?
                    """, id);
                yield "ARCHIVED";
            }
            case "START_REVISION" -> {
                required(opinion, 3, 500, "更正原因");
                state(db.count("""
                    SELECT COUNT(*) FROM t_snapshot s JOIN t_trace t ON t.result_id=? AND t.snapshot_id=s.supersedes_id
                    WHERE s.emp_id=? AND s.source_period=? AND t.trace_id IN
                      (SELECT jt.id FROM JSON_TABLE(?, '$.trace_ids[*]' COLUMNS (id VARCHAR(20) PATH '$')) jt)
                    """, id, row.get("emp_id"), row.get("assess_year"), db.encode(payload)) > 0, "当前归档依据尚无新版本。");
                payload = db.map("profile", payload.get("profile"), "previous_revision", row.get("current_revision"),
                    "archived_grade", row.get("grade"), "appointment", payload.get("appointment"));
                db.sql.update("""
                    UPDATE t_assess_result SET current_revision=current_revision+1,public_status='00',result_status='04',
                        grade=NULL,total_score=NULL,teach_score=NULL,research_score=NULL,service_score=NULL,
                        attend_score=NULL,duty_score=NULL,lock_version=lock_version+1 WHERE result_id=?
                    """, id);
                yield "REVISION";
            }
            default -> throw Problem.invalid("未知的考核动作。");
        };
        if (List.of("CONFIRM","DELIVER_REVIEW").contains(action)) {
            db.sql.update("""
                UPDATE t_notice SET status='CLOSED',closed_at=?,closed_by=?,resolution=?
                WHERE notice_type='ASSESS_CONFIRM' AND dedup_key=? AND status='OPEN'
                """,db.now(),actor,"CONFIRM".equals(action) ? "本人已完成核对确认。" : "已记录送达依据，转入人事复核。",
                "ASSESS_CONFIRM:"+id+":"+row.get("current_revision"));
        }
        db.sql.update("UPDATE t_case SET status=?,payload=?,expected_version=expected_version+1 WHERE case_id=?",
            next, db.encode(payload), row.get("case_id"));
        cases.append(number(row, "case_id"), actor, action, opinion, status, next, key, digest,
            integer(row, "expected_version") + 1, db.map("grade", form.grade(), "tie_reviewed", form.tieConfirmed()));
        db.audit(actor, action, "ASSESS", id, db.map("status", next));
        if (next.equals("ARCHIVED")) saveHistory(result(id), payload, rule, actor);
        return get(auth, id);
    }

    private Map<String, Object> result(int id) {
        return db.one(RESULTS + " WHERE r.result_id=?", id);
    }

    private void visible(Map<String, Object> row, Access access) {
        access.need(string(row, "emp_id"), string(row, "org_id"), "SELF", "HR", "COLLEG", "LEAD");
    }

    private List<String> actions(Map<String, Object> row, Access access) {
        String emp = string(row, "emp_id");
        String org = string(row, "org_id");
        boolean own = access.actor().equals(emp) && access.can(emp, org, "SELF");
        boolean hr = !own && access.can(emp, org, "HR");
        boolean college = !own && access.can(emp, org, "COLLEG","HR");
        boolean lead = !own && access.can(emp, org, "LEAD");
        String status=string(row,"status");
        if (hr && !List.of("ARCHIVED","OBJECTED").contains(status) && policy.stale(row)) return List.of("RECALCULATE");
        return switch (status) {
            case "CALCULATED" -> own ? List.of("CONFIRM","OBJECT") : hr ? List.of("REMIND","DELIVER_REVIEW") : List.of();
            case "CONFIRMED", "REVIEWED" -> own ? List.of("OBJECT") : college ? List.of("PROPOSE") : List.of();
            case "OBJECTED" -> hr ? List.of("RESOLVE") : List.of();
            case "PROPOSED" -> lead ? List.of("APPROVE") : own ? List.of("OBJECT") : List.of();
            case "APPROVED" -> hr ? List.of("PUBLISH") : List.of();
            case "PUBLISHED" -> hr ? List.of("ARCHIVE") : own ? List.of("OBJECT") : List.of();
            case "ARCHIVED" -> hr ? List.of("START_REVISION") : List.of();
            default -> List.of();
        };
    }

    private Map<String, Object> detail(Map<String, Object> row, Access access) {
        boolean stale=policy.stale(row);
        var available=actions(row,access);
        var payload = db.object(row.remove("payload"));
        var rule = db.rule(number(row, "rule_id"));
        rule.put("payload", db.decode(rule.get("payload")));
        row.put("workflow", payload);
        row.put("rule", rule);
        row.put("available_actions", available);
        row.put("source_changed",stale);
        row.put("quota",db.one("SELECT q.*,o.org_name FROM t_assess_quota q JOIN t_org o ON o.org_id=q.org_id WHERE q.assess_year=? AND q.org_id=?",row.get("assess_year"),row.get("quota_org_id")));
        row.put("sources", evidence(row.get("result_id"), payload));
        row.put("history", db.rows("""
            SELECT revision,archived_at,archived_by,supersedes_revision,digest,payload FROM t_result_history
            WHERE result_id=? ORDER BY revision DESC
            """, row.get("result_id")).stream().peek(record -> record.put("payload", db.decode(record.get("payload")))).toList());
        row.put("actions", history(row.get("case_id")));
        return row;
    }

    private List<Map<String, Object>> evidence(Object result, Map<String, Object> payload) {
        var rows = db.rows("""
            SELECT t.trace_id,t.rule_version,s.source_system,s.source_record,s.source_version,s.acquired_at,s.digest,s.metric_code,s.payload
            FROM t_trace t JOIN t_snapshot s ON s.snapshot_id=t.snapshot_id
            JOIN JSON_TABLE(?, '$.trace_ids[*]' COLUMNS (id VARCHAR(20) PATH '$')) jt ON jt.id=t.trace_id
            WHERE t.result_id=? ORDER BY s.metric_code
            """, db.encode(payload), result);
        rows.forEach(item -> item.put("payload", db.decode(item.get("payload"))));
        return rows;
    }

    private List<Map<String, Object>> history(Object caseId) {
        return db.rows("""
            SELECT a.action_code,a.operator_id,e.emp_name AS operator_name,a.opinion,a.acted_at,a.from_status,a.to_status,a.evidence
            FROM t_case_action a LEFT JOIN t_employee e ON e.emp_id=a.operator_id WHERE a.case_id=? ORDER BY a.action_id
            """, caseId);
    }

    private String validateGrade(String grade, Map<String, Object> row, Map<String, Object> rule, boolean eligible, boolean veto) {
        require(grade != null && List.of("A","B","C","D").contains(grade), "请选择考核等级。");
        var policy = db.decode(rule.get("payload"));
        BigDecimal score = decimal(row.get("total_score"), "综合得分");
        boolean pass = switch (grade) {
            case "A" -> !veto && eligible && score.compareTo(policy.path("a").decimalValue()) >= 0;
            case "B" -> !veto && score.compareTo(policy.path("b").decimalValue()) >= 0;
            case "C" -> !veto && score.compareTo(policy.path("c").decimalValue()) >= 0 && score.compareTo(policy.path("b").decimalValue()) < 0;
            default -> veto || score.compareTo(policy.path("c").decimalValue()) < 0;
        };
        require(pass, "等级与综合得分、资格或否决条件不符。");
        return grade;
    }

    private void verifyQuota(Map<String, Object> row, Map<String, Object> batch, Boolean tieConfirmed) {
        var pool=policy.lock(row);
        int quota = integer(pool, "quota_a");
        int used = db.count("""
            SELECT COUNT(*) FROM t_assess_result r JOIN t_case c ON c.biz_type='ASSESS' AND c.biz_id=CAST(r.result_id AS CHAR)
            WHERE r.assess_year=? AND r.quota_org_id=? AND r.result_id<>? AND (r.grade='A' OR
                (c.status<>'ARCHIVED' AND JSON_UNQUOTE(JSON_EXTRACT(c.payload,'$.archived_grade'))='A'))
            """, row.get("assess_year"),row.get("quota_org_id"), row.get("result_id"));
        state(used < quota, "同年度同学院的 A 级名额已用完（含其他批次及待更正保留名额）。");
        int tied = db.count("""
            SELECT COUNT(*) FROM t_assess_result r JOIN t_case c ON c.biz_type='ASSESS' AND c.biz_id=CAST(r.result_id AS CHAR)
            WHERE r.assess_year=? AND r.quota_org_id=? AND r.result_id<>? AND r.total_score=? AND (r.grade IS NULL OR r.grade<>'A')
            AND COALESCE(JSON_UNQUOTE(JSON_EXTRACT(c.payload,'$.eligible')),'true')='true'
            AND COALESCE(JSON_UNQUOTE(JSON_EXTRACT(c.payload,'$.veto')),'false')<>'true'
            """, row.get("assess_year"),row.get("quota_org_id"), row.get("result_id"), row.get("total_score"));
        state(tied < quota - used || Boolean.TRUE.equals(tieConfirmed), "优秀名额边界存在同分，请人工审定并填写意见。");
    }

    private void saveHistory(Map<String, Object> row, Map<String, Object> payload, Map<String, Object> rule, String actor) {
        var sources = evidence(row.get("result_id"), payload);
        state(!sources.isEmpty(), "归档前必须保留完整来源依据。");
        row.remove("payload");
        String body = db.encode(db.map("result", row, "profile", payload.get("profile"), "rule_version", rule.get("version_no"),
            "rule", db.decode(rule.get("payload")), "sources", sources, "actions", history(row.get("case_id")),
            "published_at", payload.get("published_at"), "publication_until", payload.get("publication_until")));
        int revision = integer(row, "current_revision");
        db.sql.update("""
            INSERT INTO t_result_history(result_id,revision,payload,archived_by,rule_id,digest,supersedes_revision) VALUES (?,?,?,?,?,?,?)
            """, row.get("result_id"), revision, body, actor, rule.get("rule_id"), db.hash(body), revision == 1 ? null : revision - 1);
        exchange.outgoing("ASSESS", "assess-" + row.get("result_id") + "-r" + revision, row.get("result_id").toString(), actor,
            db.map("emp_id", row.get("emp_id"), "year", row.get("assess_year"), "grade", row.get("grade"), "revision", revision));
    }
}

