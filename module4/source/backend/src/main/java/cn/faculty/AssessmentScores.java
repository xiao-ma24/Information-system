package cn.faculty;

import static cn.faculty.Core.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/assess-batches")
class AssessmentScores {
    static final String RESULTS = """
        SELECT r.*,c.case_id,c.org_id,c.status,c.expected_version,c.payload,b.batch_no,b.rule_id,o.org_name,e.emp_name
        FROM t_assess_result r JOIN t_assess_batch b ON b.batch_id=r.batch_id
        JOIN t_case c ON c.biz_type='ASSESS' AND c.biz_id=CAST(r.result_id AS CHAR)
        JOIN t_employee e ON e.emp_id=r.emp_id JOIN t_org o ON o.org_id=c.org_id
        """;
    private final Core db;
    private final Cases cases;
    private final AssessmentPolicy policy;

    AssessmentScores(Core db, Cases cases, AssessmentPolicy policy) {
        this.db = db;
        this.cases = cases;
        this.policy = policy;
    }

    record Member(String empId, String profile) {}
    record Batch(String year, String orgId, List<Member> members, Long ruleId) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> batch(Authentication auth, @RequestBody Batch input) {
        String actor = auth.getName();
        String year = Exchange.year(input.year());
        require(Integer.parseInt(year) <= db.today().getYear(), "考核年度不能在未来。");
        String org = required(input.orgId(), 6, 6, "参评机构");
        var access = db.access(actor);
        access.need(null, org, "HR");
        db.one("SELECT org_id FROM t_org WHERE org_id=? FOR UPDATE", org);
        require(input.members() != null && !input.members().isEmpty() && input.members().size() <= 500, "请添加 1–500 名参评人员。");
        LocalDate ruleDate = RuleAdministration.selectionDate(db, year);
        var rule = db.rule("ASSESS", ruleDate);
        if (input.ruleId() != null) {
            var selected = db.one("SELECT rule_type,effective_from FROM t_rule WHERE rule_id=?", input.ruleId());
            require("ASSESS".equals(selected.get("rule_type")) && !((LocalDate) selected.get("effective_from")).isAfter(ruleDate),
                "所选规则尚未生效或不适用该年度。");
            rule = db.rule(input.ruleId());
        }
        var policy = db.decode(rule.get("payload"));
        var units = db.rows("""
            WITH RECURSIVE units AS (SELECT org_id,parent_id FROM t_org WHERE org_id=?
            UNION ALL SELECT o.org_id,o.parent_id FROM t_org o JOIN units u ON o.parent_id=u.org_id)
            SELECT org_id FROM units
            """, org).stream().map(row -> string(row, "org_id")).toList();
        var roster = new LinkedHashMap<String, Map<String, Object>>();
        for (var member : input.members()) {
            require(member != null, "请填写参评人员。");
            String employee = required(member.empId(), 10, 10, "工号");
            var person = db.employee(employee, false);
            String employeeOrg = string(person, "org_id");
            require(units.contains(employeeOrg) && access.can(employee, employeeOrg, "HR"), "参评人员超出所选机构范围。");
            require("01".equals(person.get("emp_status")), "课程演示批次只纳入在职人员。");
            String template = profile(person, member.profile(), ruleDate);
            require(policy.path("profiles").has(template), "该岗位尚无已发布考核模板。");
            require(roster.put(employee, db.map("org_id", employeeOrg, "profile", template, "quota_org_id", this.policy.college(employeeOrg),
                "appointment", "DUAL".equals(template) ? appointment(employee,ruleDate) : null)) == null, "参评名单包含重复工号。");
        }
        var rate = policy.path("quotaRate").decimalValue();
        int quota = 0;
        var scopes = roster.values().stream().map(m -> string(m,"quota_org_id")).distinct().sorted().toList();
        for (String scope : scopes) {
            db.sql.update("INSERT INTO t_assess_quota(assess_year,org_id,quota_rate) VALUES (?,?,?) ON DUPLICATE KEY UPDATE org_id=org_id",year,scope,rate);
            var pool=db.one("SELECT * FROM t_assess_quota WHERE assess_year=? AND org_id=? FOR UPDATE",year,scope);
            state(!Boolean.TRUE.equals(pool.get("grading_started")),"该年度该学院已开始评议，请先完整冻结该学院名单，不能追加批次扩大名额。");
            state(decimal(pool.get("quota_rate"),"名额比例").compareTo(rate)==0,"同年度同学院须使用相同优秀名额比例。");
            int additions=(int)roster.values().stream().filter(m -> scope.equals(m.get("quota_org_id"))).count();
            int count=integer(pool,"roster_size")+additions;
            int limit=rate.multiply(BigDecimal.valueOf(count)).intValue();
            db.sql.update("UPDATE t_assess_quota SET roster_size=?,quota_a=? WHERE assess_year=? AND org_id=?",count,limit,year,scope);
            quota += rate.multiply(BigDecimal.valueOf(additions)).intValue();
        }
        String number = "ZS" + year + db.sequence("ZS", year, 2);
        long id = db.insert("""
            INSERT INTO t_assess_batch(batch_no,assess_year,rule_id,org_id,quota_a,roster_frozen,roster_size,status,created_by)
            VALUES (?,?,?,?,?,TRUE,?,'FROZEN',?)
            """, number, year, rule.get("rule_id"), org, quota, roster.size(), actor);
        for (var member : roster.entrySet()) {
            String employee = member.getKey();
            long result = db.insert("INSERT INTO t_assess_result(emp_id,assess_year,batch_id,quota_org_id) VALUES (?,?,?,?)", employee, year, id, member.getValue().get("quota_org_id"));
            db.sql.update("""
                INSERT INTO t_case(biz_type,biz_id,emp_id,org_id,status,payload,rule_id,opened_by)
                VALUES ('ASSESS',?,?,?,'NEW',?,?,?)
                """, String.valueOf(result), employee, member.getValue().get("org_id"),
                db.encode(db.map("profile", member.getValue().get("profile"), "appointment", member.getValue().get("appointment"))), rule.get("rule_id"), actor);
        }
        db.audit(actor, "FREEZE_ROSTER", "ASSESS_BATCH", id, db.map("roster_size", roster.size(), "quota_a", quota));
        return db.map("batch_id", id, "batch_no", number, "quota_a", quota, "roster_size", roster.size());
    }

    @GetMapping
    Map<String, Object> batches(Authentication auth, @RequestParam(defaultValue = "1") int page,
                                @RequestParam(defaultValue = "20") int size) {
        var filter = db.access(auth.getName()).filter(null, "b.org_id", "HR", "COLLEG", "LEAD");
        var records = db.rows("""
            SELECT b.batch_id,b.batch_no,b.assess_year,b.org_id,o.org_name,b.quota_a,b.roster_size,b.status,b.lock_version,r.version_no
            FROM t_assess_batch b JOIN t_org o ON o.org_id=b.org_id JOIN t_rule r ON r.rule_id=b.rule_id WHERE
            """ + filter.where() + " ORDER BY b.assess_year DESC,b.batch_id DESC LIMIT ? OFFSET ?",
            filter.with(pageSize(size), pageOffset(page, size)));
        return db.map("items", records, "total", db.count("SELECT COUNT(*) FROM t_assess_batch b WHERE " + filter.where(), filter.with()));
    }

    @PostMapping("/{id}/calculate")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> calculate(Authentication auth, @PathVariable long id) {
        String actor = auth.getName();
        policy.lockBatch(id);
        var batch = db.one("SELECT org_id,rule_id,roster_frozen FROM t_assess_batch WHERE batch_id=? FOR UPDATE", id);
        var access = db.access(actor);
        access.need(null, string(batch, "org_id"), "HR");
        state(Boolean.TRUE.equals(batch.get("roster_frozen")), "参评名单尚未冻结。");
        var rule = db.rule(number(batch, "rule_id"));
        var rows = db.rows(RESULTS + " WHERE r.batch_id=? ORDER BY r.result_id", id);
        var missing = new ArrayList<Map<String, Object>>();
        int calculated = 0;
        int skipped = 0;
        for (var row : rows) {
            if (!List.of("NEW","MISSING","REVISION").contains(row.get("status")) &&
                    (List.of("ARCHIVED","OBJECTED").contains(row.get("status")) || !policy.stale(row))) {
                skipped++;
                continue;
            }
            access.need(string(row, "emp_id"), string(row, "org_id"), "HR");
            var outcome = calculateOne(row, rule, actor);
            if (outcome.isEmpty()) calculated++;
            else missing.add(db.map("emp_id", row.get("emp_id"), "metrics", outcome));
        }
        db.audit(actor, "CALCULATE", "ASSESS_BATCH", id, db.map("calculated", calculated, "missing", missing.size()));
        return db.map("calculated", calculated, "missing", missing, "skipped", skipped);
    }

    List<String> calculateOne(Map<String, Object> row, Map<String, Object> rule, String actor) {
        var payload = db.object(row.get("payload"));
        var policy = db.decode(rule.get("payload"));
        var weights = policy.path("profiles").path(string(payload, "profile"));
        state(weights.isObject(), "冻结岗位模板不存在。");
        var sources = new LinkedHashMap<String, Map<String, Object>>();
        db.rows("""
            SELECT snapshot_id,source_system,source_version,metric_code,payload
            FROM t_snapshot WHERE emp_id=? AND source_period=? ORDER BY sequence_no DESC
            """, row.get("emp_id"), row.get("assess_year"))
            .forEach(item -> sources.putIfAbsent(string(item, "metric_code"), item));
        var missing = new ArrayList<String>();
        var scores = new LinkedHashMap<String, BigDecimal>();
        var traceIds = new ArrayList<String>();
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        var indicators = weights.properties().iterator();
        while (indicators.hasNext()) {
            var item = indicators.next();
            String metric = item.getKey();
            BigDecimal weight = decimal(item.getValue(), "指标权重");
            state(weight.signum() >= 0, "指标权重无效。");
            weightSum = weightSum.add(weight);
            if (!sources.containsKey(metric)) { missing.add(metric); continue; }
            var source = sources.get(metric);
            BigDecimal raw = decimal(db.decode(source.get("payload")).path("value").asText(), "来源值");
            BigDecimal target = policy.path("target").path(metric).decimalValue();
            state(target.signum() > 0, "考核目标值必须大于 0。");
            BigDecimal score = raw.movePointRight(2).divide(target, 12, RoundingMode.HALF_UP).min(new BigDecimal("100"));
            scores.put(metric, score.setScale(2, RoundingMode.HALF_UP));
            sum = sum.add(score.multiply(weight));
        }
        state(weightSum.compareTo(BigDecimal.ONE) == 0, "岗位模板的指标权重之和须为 1。");
        if (!missing.isEmpty()) {
            if ("MISSING".equals(row.get("status")) && Objects.equals(payload.get("missing"), missing)) return missing;
            payload.put("missing", missing);
            update(row, actor, "MISSING", payload, db.map("missing", missing));
            return missing;
        }
        for (String metric : scores.keySet()) {
            var source = sources.get(metric);
            String id = db.daily("ZS", 10);
            db.sql.update("""
                INSERT INTO t_trace(trace_id,result_id,source_system,source_version,rule_version,snapshot_id,rule_id)
                VALUES (?,?,?,?,?,?,?)
                """, id, row.get("result_id"), source.get("source_system"), source.get("source_version"),
                rule.get("version_no"), source.get("snapshot_id"), rule.get("rule_id"));
            traceIds.add(id);
        }
        BigDecimal total = sum.setScale(2, RoundingMode.HALF_UP);
        db.sql.update("""
            UPDATE t_assess_result SET teach_score=?,research_score=?,service_score=?,attend_score=?,duty_score=?,
                total_score=?,grade=NULL,result_status='02',public_status='00',lock_version=lock_version+1 WHERE result_id=?
            """, scores.get("TEACH"), scores.get("RESEARCH"), scores.get("SERVICE"), scores.get("ATTEND"),
            scores.get("DUTY"), total, row.get("result_id"));
        for (String field : List.of("proposed_grade","eligible","veto","published_at","publication_until","objected_from","delivery","reminder")) payload.remove(field);
        payload.put("missing", missing);
        payload.put("trace_ids", traceIds);
        update(row, actor, "CALCULATED", payload, db.map("total", total));
        return missing;
    }

    private void update(Map<String, Object> row, String actor, String status, Map<String, Object> payload, Map<String, Object> evidence) {
        db.sql.update("UPDATE t_case SET status=?,payload=?,expected_version=expected_version+1 WHERE case_id=?",
            status, db.encode(payload), row.get("case_id"));
        cases.append(number(row, "case_id"), actor, "CALCULATE", null, string(row, "status"), status, null, null,
            integer(row, "expected_version") + 1, evidence);
    }

    private Map<String,Object> appointment(String employee, LocalDate date) {
        var records=db.rows("SELECT appointment_id,position_name,approval_ref,valid_from,valid_to,recorded_by FROM t_appointment WHERE emp_id=? AND revoked_at IS NULL AND valid_from<=? AND valid_to>=? ORDER BY appointment_id DESC LIMIT 1",employee,date,date);
        require(!records.isEmpty(),"选择双肩挑模板前，请在人事档案登记在该考核基准日有效的行政任职批准依据。");
        return records.getFirst();
    }

    private String profile(Map<String, Object> person, String explicit, LocalDate date) {
        if ("DUAL".equals(explicit) && "TEACHER".equals(db.assessmentFamily(string(person,"post_type")))) {
            appointment(string(person,"emp_id"),date);
            return "DUAL";
        }
        require(explicit == null || explicit.isBlank(), "仅有有效行政任职依据的教师可指定双肩挑模板。");
        String family = db.assessmentFamily(string(person, "post_type"));
        require(family != null, "该岗位尚无考核分类。");
        return switch (family) {
            case "ADMIN", "SUPPORT" -> family;
            case "TEACHER" -> switch (Objects.toString(person.get("teacher_type"), "")) {
                case "01" -> "TEACHING";
                case "02" -> "TEACH_RESEARCH";
                case "03" -> "RESEARCH";
                default -> throw Problem.invalid("参评人员缺少岗位类型。");
            };
            default -> throw Problem.invalid("该岗位尚无考核分类。");
        };
    }
}

