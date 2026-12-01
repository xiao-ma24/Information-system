package cn.faculty;

import static cn.faculty.Core.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/assessment-rules")
class RuleAdministration {
    private final Core db;

    RuleAdministration(Core db) {
        this.db = db;
    }

    record Publication(LocalDate effectiveFrom, JsonNode configuration, String reason) {}

    @GetMapping
    Map<String, Object> list(Authentication auth, @RequestParam(required = false) String year,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "20") int size) {
        db.access(auth.getName()).need(null, null, "HR");
        LocalDate cutoff = year == null ? null : selectionDate(db, Exchange.year(year));
        var rows = db.rows("""
            SELECT r.rule_id,r.version_no,r.effective_from,r.published_at,r.payload,e.emp_name AS publisher
            FROM t_rule r LEFT JOIN t_employee e ON e.emp_id=r.published_by WHERE r.rule_type='ASSESS'
                AND (? IS NULL OR r.effective_from<=?)
            ORDER BY r.effective_from DESC,r.rule_id DESC LIMIT ? OFFSET ?
            """, cutoff, cutoff, pageSize(size), pageOffset(page, size));
        rows.forEach(row -> row.put("payload", db.decode(row.get("payload"))));
        return db.map("items", rows, "total", db.count("""
            SELECT COUNT(*) FROM t_rule WHERE rule_type='ASSESS' AND (? IS NULL OR effective_from<=?)
            """, cutoff, cutoff));
    }

    static LocalDate selectionDate(Core db, String year) {
        LocalDate yearEnd = LocalDate.of(Integer.parseInt(year), 12, 31);
        return yearEnd.isBefore(db.today()) ? yearEnd : db.today();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> publish(Authentication auth, @RequestBody Publication form) {
        String actor = auth.getName();
        db.access(actor).need(null, null, "HR");
        LocalDate date = form.effectiveFrom();
        require(date != null && !date.isBefore(db.today()) && date.getYear() <= 2099, "生效日期须为今天或之后。");
        String reason = required(form.reason(), 3, 200, "发布依据");
        JsonNode baseline = db.decode(db.rule("ASSESS", date).get("payload"));
        JsonNode configuration = form.configuration();
        validate(configuration, baseline);
        String version = "AS-" + date.getYear() + "-R" + db.sequence("AS", String.valueOf(date.getYear()), 4);
        long id = db.insert("""
            INSERT INTO t_rule(rule_type,version_no,effective_from,payload,published_by,is_demo) VALUES ('ASSESS',?,?,?,?,TRUE)
            """, version, date, db.encode(configuration), actor);
        db.audit(actor, "PUBLISH_RULE", "ASSESS_RULE", id, db.map("version_no", version, "effective_from", date, "reason", reason));
        return db.map("rule_id", id, "version_no", version, "effective_from", date);
    }

    private void validate(JsonNode policy, JsonNode baseline) {
        require(policy != null && policy.isObject() && policy.size() == 6, "考核方案字段不完整。");
        BigDecimal a = bound(policy.path("a"), BigDecimal.valueOf(100), 2, "A级门槛");
        BigDecimal b = bound(policy.path("b"), BigDecimal.valueOf(100), 2, "B级门槛");
        BigDecimal c = bound(policy.path("c"), BigDecimal.valueOf(100), 2, "C级门槛");
        require(a.compareTo(b) > 0 && b.compareTo(c) > 0 && c.signum() > 0, "等级门槛须满足 0 < C < B < A ≤ 100。");
        bound(policy.path("quotaRate"), BigDecimal.ONE, 4, "A级名额比例");
        JsonNode targets = policy.path("target");
        sameFields(targets, baseline.path("target"), "指标目标");
        targets.properties().forEach(entry -> require(bound(entry.getValue(), new BigDecimal("99999999"), 4,
            "指标目标 " + entry.getKey()).signum() > 0, "指标目标须大于零。"));
        JsonNode profiles = policy.path("profiles");
        sameFields(profiles, baseline.path("profiles"), "岗位模板");
        profiles.properties().forEach(profile -> {
            sameFields(profile.getValue(), baseline.path("profiles").path(profile.getKey()), "岗位模板 " + profile.getKey());
            BigDecimal sum = profile.getValue().properties().stream()
                .map(entry -> bound(entry.getValue(), BigDecimal.ONE, 4, "指标权重 " + entry.getKey()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            require(sum.compareTo(BigDecimal.ONE) == 0, "每个岗位模板的权重合计须为 100%。");
        });
    }

    private void sameFields(JsonNode actual, JsonNode reference, String label) {
        require(actual.isObject() && actual.size() == reference.size()
            && reference.properties().stream().allMatch(entry -> actual.has(entry.getKey())), label + "的字段不完整。");
    }

    private BigDecimal bound(JsonNode node, BigDecimal limit, int scale, String label) {
        require(node.isNumber(), label + "须为数字。");
        BigDecimal value = node.decimalValue();
        require(value.signum() >= 0 && value.compareTo(limit) <= 0 && value.stripTrailingZeros().scale() <= scale,
            label + "超出允许范围或精度。");
        return value;
    }
}
