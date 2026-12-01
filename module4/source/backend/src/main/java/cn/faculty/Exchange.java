package cn.faculty;

import static cn.faculty.Core.*;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/exchanges")
class Exchange {
    private static final Map<String, String> SYSTEMS = Map.of("TEACH","DEMO_EDU","RESEARCH","DEMO_RESEARCH",
        "SERVICE","DEMO_SERVICE","ATTEND","DEMO_ATTEND","DUTY","DEMO_DUTY");
    private final Core db;
    private final Identity identity;
    private final AssessmentPolicy policy;
    private final FinancePayroll finance;

    Exchange(Core db, Identity identity, AssessmentPolicy policy, FinancePayroll finance) {
        this.db = db;
        this.identity = identity;
        this.policy = policy;
        this.finance = finance;
    }

    record Source(String messageId, String empId, String year, String metric, BigDecimal value,
                  String sourceRecord, Integer sequence, String correctionReason) {}
    record Salary(String messageId, String empId, String period, BigDecimal salary) {}

    @PostMapping("/sources")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    ResponseEntity<Map<String, Object>> source(Authentication auth, @RequestBody Source form) {
        String actor = auth.getName();
        String employee = required(form.empId(), 10, 10, "工号");
        String year = year(form.year());
        require(Integer.parseInt(year) <= db.today().getYear(), "考核年度不能在未来。");
        String metric = form.metric();
        require(metric != null && SYSTEMS.containsKey(metric), "请选择来源指标。");
        String system = SYSTEMS.get(metric);
        var person = db.employee(employee, true);
        db.access(actor).need(employee, string(person, "org_id"), "HR");
        for (var result : db.rows("SELECT assess_year,quota_org_id FROM t_assess_result WHERE emp_id=? AND assess_year=?",employee,year)) policy.lock(result);
        String message = required(form.messageId(), 3, 76, "消息号");
        String sourceRecord = required(form.sourceRecord(), 3, 72, "来源记录号");
        require(form.sequence() != null && form.sequence() >= 1 && form.sequence() <= 99999, "来源版本须为正整数。");
        require(form.value() != null && form.value().signum() >= 0 && form.value().compareTo(new BigDecimal("99999999")) <= 0
            && form.value().stripTrailingZeros().scale() <= 4, "指标值须为 0–99999999，最多四位小数。");
        String reason = optional(form.correctionReason(), 250, "更正原因");
        if (form.sequence() > 1) require(reason != null, "更新来源版本需登记更正原因。");
        var payload = db.map("employee", employee, "year", year, "metric", metric, "value",
            form.value().stripTrailingZeros().toPlainString(), "unit", "DEMO_POINTS",
            "record", sourceRecord, "sequence", form.sequence(), "reason", reason, "schema_version", 1);
        String body = db.encode(payload);
        String digest = db.hash(body);
        var prior = reserve(message, system, "SOURCE", employee, year, digest, actor);
        if (prior != null) return prior;
        var latest = db.rows("""
            SELECT snapshot_id,source_record,sequence_no,digest FROM t_snapshot WHERE emp_id=? AND source_period=?
            AND metric_code=? ORDER BY sequence_no DESC LIMIT 1
            """, employee, year, metric);
        var same = db.rows("""
            SELECT snapshot_id,emp_id,source_period,metric_code,digest FROM t_snapshot WHERE source_system=?
            AND source_record=? AND sequence_no=?
            """, system, sourceRecord, form.sequence());
        long snapshot;
        if (!same.isEmpty()) {
            if (!digest.equals(same.getFirst().get("digest"))) return reject(message, actor, "同一来源记录和版本包含不同内容。");
            snapshot = number(same.getFirst(), "snapshot_id");
        } else {
            Map<String, Object> old = latest.isEmpty() ? null : latest.getFirst();
            if ((old == null && form.sequence() != 1) || (old != null && (!sourceRecord.equals(old.get("source_record"))
                    || form.sequence() != integer(old, "sequence_no") + 1))) {
                return reject(message, actor, "来源版本需按同一记录号逐次递增。");
            }
            snapshot = db.insert("""
                INSERT INTO t_snapshot(source_system,source_record,source_version,sequence_no,emp_id,source_period,
                    metric_code,payload,digest,supersedes_id)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """, system, sourceRecord, "V" + form.sequence(), form.sequence(), employee, year, metric, body, digest,
                old == null ? null : old.get("snapshot_id"));
        }
        boolean correction = form.sequence() > 1 && db.count("""
            SELECT COUNT(*) FROM t_assess_result WHERE emp_id=? AND assess_year=? AND result_status='01'
            """, employee, year) > 0;
        if (correction) db.sql.update("""
            INSERT INTO t_notice(notice_type,owner_id,dedup_key,status,biz_type,biz_id,org_id,message)
            VALUES ('ASSESS_REVISION',?,?,'OPEN','ASSESS',?,?,?)
            ON DUPLICATE KEY UPDATE dedup_key=dedup_key
            """, employee, "ASSESS:" + snapshot, employee, person.get("org_id"), year + " 年考核收到更正来源，待人事复核。");
        return complete(message, actor, "ACCEPTED", db.map("snapshot_id", snapshot, "correction_review", correction));
    }

    @PostMapping("/salary")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    ResponseEntity<Map<String, Object>> salary(Authentication auth, @RequestBody Salary form) {
        String actor = auth.getName();
        String employee = required(form.empId(), 10, 10, "工号");
        var person = db.employee(employee, true);
        db.access(actor).need(employee, string(person, "org_id"), "HR");
        state(!finance.enabled(), "工资由财务系统提供。");
        String message = required(form.messageId(), 3, 76, "消息号");
        YearMonth month;
        try { month = YearMonth.parse(required(form.period(), 7, 7, "工资期间")); }
        catch (DateTimeParseException error) { throw Problem.invalid("工资期间格式为 YYYY-MM。"); }
        require(!month.isAfter(YearMonth.from(db.today())), "工资期间不能在未来。");
        BigDecimal amount = form.salary();
        require(amount == null || (amount.signum() >= 0 && amount.compareTo(new BigDecimal("99999999.99")) <= 0
            && amount.stripTrailingZeros().scale() <= 2), "工资金额须为非负数，最多两位小数。");
        String digest = identity.lookup(db.encode(db.map("employee", employee, "period", month.toString(),
            "value", amount == null ? null : amount.stripTrailingZeros().toPlainString())));
        var prior = reserve(message, "DEMO_FIN", "SALARY", employee, month.toString(), digest, actor);
        if (prior != null) return prior;
        var latest = db.rows("""
            SELECT source_period FROM t_exchange WHERE direction='IN' AND biz_type='SALARY'
            AND biz_id=? AND status='ACCEPTED' ORDER BY source_period DESC LIMIT 1
            """, employee);
        if (!latest.isEmpty()) {
            int comparison = month.compareTo(YearMonth.parse(string(latest.getFirst(), "source_period")));
            if (comparison < 0) return reject(message, actor, "旧期间回执不能覆盖当前工资。");
            BigDecimal current = (BigDecimal) db.one("SELECT salary FROM t_employee WHERE emp_id=?", employee).get("salary");
            if (comparison == 0 && !equalAmounts(current, amount) && current != null) {
                return reject(message, actor, "同一工资期间金额变化，需由财务提供更正依据。");
            }
        }
        db.sql.update("UPDATE t_employee SET salary=?,lock_version=lock_version+1 WHERE emp_id=?", amount, employee);
        return complete(message, actor, "ACCEPTED", db.map("period", month.toString(), "provided", amount != null));
    }

    @GetMapping
    Map<String, Object> list(Authentication auth, @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "20") int size) {
        var access = db.access(auth.getName());
        access.need(null, null, "HR");
        return db.map("items", db.rows("""
            SELECT message_id,direction,source_system,biz_type,biz_id,source_period,status,receipt,created_at
            FROM t_exchange ORDER BY exchange_id DESC LIMIT ? OFFSET ?
            """, pageSize(size), pageOffset(page, size)),
            "total", db.count("SELECT COUNT(*) FROM t_exchange"), "page", page, "size", size);
    }

    @PostMapping("/{message}/dispatch")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> dispatch(Authentication auth, @PathVariable String message) {
        String actor = auth.getName();
        db.access(actor).need(null, null, "HR");
        var row = db.one("""
            SELECT message_id,source_system,payload,status,receipt FROM t_exchange
            WHERE message_id=? AND direction='OUT' FOR UPDATE
            """, message);
        if ("DELIVERED".equals(row.get("status"))) return db.object(row.get("receipt"));
        state("QUEUED".equals(row.get("status")), "该消息当前不能发送。");
        var receipt = db.map("status", "DELIVERED", "message_id", message, "mode", "SIMULATED",
            "received_at", db.now(), "data", db.decode(row.get("payload")));
        db.sql.update("UPDATE t_exchange SET status='DELIVERED',receipt=? WHERE message_id=?", db.encode(receipt), message);
        db.audit(actor, "SIMULATE_DISPATCH", "EXCHANGE", message, null);
        return receipt;
    }

    void outgoing(String type, String id, String target, String actor, Map<String, Object> data) {
        String payload = db.encode(data);
        db.sql.update("""
            INSERT INTO t_exchange(message_id,direction,source_system,biz_type,biz_id,digest,payload,status,actor_id)
            VALUES (?,'OUT','DEMO_FACULTY',?,?,?,?,'QUEUED',?)
            ON DUPLICATE KEY UPDATE message_id=message_id
            """, id, type, target, db.hash(payload), payload, actor);
    }

    private ResponseEntity<Map<String, Object>> reserve(String message, String system, String type,
                                                         String employee, String period, String digest, String actor) {
        db.sql.update("""
            INSERT INTO t_exchange(message_id,direction,source_system,biz_type,biz_id,source_period,digest,status,actor_id)
            VALUES (?,'IN',?,?,?,?,?,'RECEIVING',?) ON DUPLICATE KEY UPDATE message_id=message_id
            """, message, system, type, employee, period, digest, actor);
        var old = db.one("SELECT digest,status,receipt,direction FROM t_exchange WHERE message_id=? FOR UPDATE", message);
        if (!digest.equals(old.get("digest")) || !"IN".equals(old.get("direction"))) {
            db.audit(actor, "EXCHANGE_CONFLICT", "EXCHANGE", message, null);
            return ResponseEntity.status(409).body(db.map("message", "同一消息号已用于不同内容。"));
        }
        if ("RECEIVING".equals(old.get("status"))) return null;
        return ResponseEntity.status("CONFLICT".equals(old.get("status")) ? 409 : 200).body(db.object(old.get("receipt")));
    }

    private ResponseEntity<Map<String, Object>> reject(String message, String actor, String reason) {
        return complete(message, actor, "CONFLICT", db.map("message", reason));
    }

    private ResponseEntity<Map<String, Object>> complete(String message, String actor, String status, Map<String, Object> extra) {
        var receipt = db.map("status", status, "mode", "SIMULATED", "message_id", message, "received_at", db.now());
        receipt.putAll(extra);
        db.sql.update("UPDATE t_exchange SET status=?,receipt=? WHERE message_id=?", status, db.encode(receipt), message);
        db.audit(actor, status.equals("ACCEPTED") ? "EXCHANGE_ACCEPT" : "EXCHANGE_CONFLICT", "EXCHANGE", message, null);
        return ResponseEntity.status(status.equals("ACCEPTED") ? 200 : 409).body(receipt);
    }

    static String year(String value) {
        require(value != null && value.matches("20[0-9]{2}"), "年度格式为 YYYY。");
        return value;
    }

    private boolean equalAmounts(BigDecimal left, BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }
}

