package cn.faculty;

import static cn.faculty.Core.*;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

@Component
class Leave {
    private static final Set<LocalTime> BOUNDARIES = Set.of(LocalTime.of(8,0),LocalTime.NOON,LocalTime.of(18,0));
    private final Core db;
    private final Exchange exchange;

    Leave(Core db, Exchange exchange) {
        this.db = db;
        this.exchange = exchange;
    }

    Cases.Transition act(Map<String, Object> row, String actor, String action, String opinion, Map<String, Object> input) {
        var payload = db.object(row.get("payload"));
        String serial = string(row, "biz_id");
        String employee = string(row, "emp_id");
        Long ruleId = Cases.ruleId(row);
        return switch (action) {
            case "SUBMIT" -> submit(row, payload, false);
            case "EXTEND" -> {
                String reason=required(opinion,10,500,"延期原因");
                LocalDateTime end=time(string(input,"endTime"),"延期结束时间");
                require(end.isAfter(time(string(payload,"endTime"),"原批准结束时间")),"延期结束时间须晚于原批准结束时间。");
                var proposed=new java.util.LinkedHashMap<>(payload);
                proposed.put("endTime",end.toString());
                var checked=submit(row,proposed,true);
                payload.put("extension",db.map("endTime",end.toString(),"days",checked.data().get("days"),
                    "ruleVersion",checked.data().get("ruleVersion"),"ruleId",checked.rule(),"reason",reason));
                yield new Cases.Transition("EXT_PENDING",checked.node(),ruleId,payload,
                    db.map("approved_before",db.one("SELECT end_time,days,approve_level FROM t_leave WHERE leave_id=?",serial),"requested",payload.get("extension")));
            }
            case "EXT_APPROVE" -> {
                required(opinion,1,500,"延期审核意见");
                var extension=db.object(db.encode(payload.get("extension")));
                var proposed=new java.util.LinkedHashMap<>(payload);
                proposed.put("endTime",extension.get("endTime"));
                var checked=submit(row,proposed,true);
                state(java.util.Objects.equals(checked.node(),row.get("current_node")),"审批岗位发生变化，请退回延期后重新提交，以重新确定审核人。");
                var before=db.one("SELECT end_time,days,approve_level FROM t_leave WHERE leave_id=?",serial);
                String level=switch(checked.node()){case "DEPT" -> "01";case "COLLEG" -> "02";default -> "03";};
                db.sql.update("UPDATE t_leave SET end_time=?,days=?,approve_level=?,lock_version=lock_version+1 WHERE leave_id=?",
                    time(string(extension,"endTime"),"延期结束时间"),checked.data().get("days"),level,serial);
                payload.put("endTime",extension.get("endTime"));
                payload.put("days",checked.data().get("days"));
                payload.put("ruleVersion",checked.data().get("ruleVersion"));
                payload.remove("extension");
                yield new Cases.Transition("APPROVED",null,checked.rule(),payload,db.map("before",before,
                    "after",db.one("SELECT end_time,days,approve_level FROM t_leave WHERE leave_id=?",serial),"application",extension));
            }
            case "EXT_RETURN","EXT_REJECT","EXT_CANCEL" -> {
                if (!"EXT_CANCEL".equals(action)) required(opinion,1,500,"延期审核意见");
                var extension=payload.remove("extension");
                yield new Cases.Transition("APPROVED",null,ruleId,payload,db.map("extension",extension,"original_approval_retained",true));
            }
            case "APPROVE", "RETURN", "REJECT" -> {
                if (!"APPROVE".equals(action)) required(opinion, 1, 500, "处理意见");
                String status = switch (action) {
                    case "APPROVE" -> "APPROVED";
                    case "RETURN" -> "RETURNED";
                    default -> "REJECTED";
                };
                String code = switch (action) {
                    case "APPROVE" -> "APPR";
                    case "RETURN" -> "RETURN";
                    default -> "REJECT";
                };
                db.sql.update("UPDATE t_leave SET leave_status=?,lock_version=lock_version+1 WHERE leave_id=?", code, serial);
                yield new Cases.Transition(status, null, ruleId, payload, null);
            }
            case "CLOSE_REQUEST" -> {
                LocalDateTime actual = time(string(input, "actualEnd"), "实际返岗时间");
                var leave = db.one("SELECT start_time,end_time,leave_type FROM t_leave WHERE leave_id=?", serial);
                LocalDateTime start = time(string(leave, "start_time"), "申请开始时间");
                LocalDateTime end = time(string(leave, "end_time"), "申请结束时间");
                require(!actual.isBefore(start) && !actual.isAfter(db.now()), "实际返岗时间须在开始时间与当前时间之间。");
                state(!actual.isAfter(end), "超出准假区间，请先办理延期审核。");
                if (actual.equals(start)) required(opinion, 1, 500, "提前返岗说明");
                var rule = db.decode(db.rule(ruleId).get("payload"));
                var occupied = days(start, actual, rule, string(leave, "leave_type"));
                payload.put("actualEnd", actual.toString());
                payload.put("actualDays", occupied);
                yield new Cases.Transition("CLOSE_PENDING", "VERIFY", ruleId, payload,
                    db.map("return_date", actual.toLocalDate(), "actual_days", occupied));
            }
            case "CLOSE_VERIFY" -> {
                required(opinion, 1, 500, "销假核验意见");
                require(db.count("""
                    SELECT COUNT(*) FROM t_attachment a WHERE a.case_id=? AND a.scan_status='VALIDATED'
                    AND a.created_at >= (SELECT MAX(acted_at) FROM t_case_action WHERE case_id=? AND action_code IN ('APPROVE','EXT_APPROVE'))
                    """, row.get("case_id"), row.get("case_id")) > 0, "销假核验前请上传准假后的演示返岗证明。");
                var actual = time(string(payload, "actualEnd"), "实际返岗时间");
                BigDecimal days = decimal(payload.get("actualDays"), "实际请假天数");
                db.sql.update("""
                    UPDATE t_leave SET leave_status='CLOSED',back_date=?,actual_days=?,lock_version=lock_version+1 WHERE leave_id=?
                    """, actual.toLocalDate(), days, serial);
                var outcome = db.map("emp_id", employee, "leave_id", serial, "back_date", actual.toLocalDate(), "actual_days", days);
                exchange.outgoing("ATTENDANCE", "leave-" + serial, serial, actor, outcome);
                yield new Cases.Transition("CLOSED", null, ruleId, payload, outcome);
            }
            default -> throw Problem.invalid("未知的请假办理动作。");
        };
    }

    private Cases.Transition submit(Map<String, Object> row, Map<String, Object> payload, boolean extension) {
        String employee = string(row, "emp_id");
        String serial = string(row, "biz_id");
        state("01".equals(db.employee(employee, false).get("emp_status")), "当前人员身份不能提交请假。");
        String type = string(payload, "leaveType");
        db.code("LEAVE_TYPE", type);
        LocalDateTime start = time(string(payload, "startTime"), "开始时间");
        LocalDateTime end = time(string(payload, "endTime"), "结束时间");
        require(end.isAfter(start), "结束时间须晚于开始时间。");
        String reason = required(string(payload, "reason"), 10, 200, "请假事由");
        var rule = db.rule("LEAVE", start.toLocalDate());
        var config = db.decode(rule.get("payload"));
        BigDecimal days = days(start, end, config, type);
        require(days.signum() > 0 && days.compareTo(new BigDecimal("999.5")) <= 0, "核定请假天数须在 0.5–999.5 天之间。");
        if (contains(config.path("proofTypes"), type)) {
            require(db.count("SELECT COUNT(*) FROM t_attachment WHERE case_id=? AND scan_status='VALIDATED'",
                row.get("case_id")) > 0, "此假别需要先上传演示证明材料。");
        }
        state(db.count("""
            SELECT COUNT(*) FROM t_leave l JOIN t_case c ON c.biz_type='LEAVE' AND c.biz_id=l.leave_id
            WHERE l.emp_id=? AND l.leave_id<>? AND l.leave_status IN ('SUBMIT','APPR')
            AND l.start_time<? AND GREATEST(l.end_time,COALESCE(CAST(JSON_UNQUOTE(JSON_EXTRACT(c.payload,'$.extension.endTime')) AS DATETIME),l.end_time))>?
            """, employee, serial, end, start) == 0, "所选时段与现有待审或已批准的请假重叠。");
        int tier = days.compareTo(config.path("tier1").decimalValue()) <= 0 ? 1
            : days.compareTo(config.path("tier2").decimalValue()) <= 0 ? 2 : 3;
        String org = string(row, "org_id");
        if (tier == 1 && db.count("""
            SELECT COUNT(*) FROM t_user_scope s JOIN t_user u ON u.user_id=s.user_id
            WHERE s.role_code='DEPT' AND s.org_scope=? AND s.valid_from<=? AND (s.valid_to IS NULL OR s.valid_to>?)
            AND u.user_status='00' AND u.user_id<>?
            """, org, db.now(), db.now(), employee) == 0) tier = 2;
        if (tier == 2 && db.count("""
            WITH RECURSIVE ancestors AS (SELECT org_id,parent_id FROM t_org WHERE org_id=?
            UNION ALL SELECT o.org_id,o.parent_id FROM t_org o JOIN ancestors a ON o.org_id=a.parent_id)
            SELECT COUNT(*) FROM t_user_scope s JOIN t_user u ON u.user_id=s.user_id
            WHERE s.role_code='COLLEG' AND s.org_scope IN (SELECT org_id FROM ancestors) AND s.valid_from<=?
            AND (s.valid_to IS NULL OR s.valid_to>?) AND u.user_status='00' AND u.user_id<>?
            """, org, db.now(), db.now(), employee) == 0) tier = 3;
        String level = "0" + tier;
        String node = switch (tier) { case 1 -> "DEPT"; case 2 -> "COLLEG"; default -> "HR"; };
        if (tier == 3 && db.count("""
            SELECT COUNT(*) FROM t_user_scope s JOIN t_user u ON u.user_id=s.user_id
            WHERE s.role_code='HR' AND s.scope_mode='ALL' AND s.valid_from<=? AND (s.valid_to IS NULL OR s.valid_to>?)
                AND u.user_status='00' AND u.user_id<>?
            """, db.now(), db.now(), employee) == 0) node = "LEAD";
        if (!extension) {
        if (db.count("SELECT COUNT(*) FROM t_leave WHERE leave_id=?", serial) == 0) {
            db.sql.update("""
                INSERT INTO t_leave(leave_id,emp_id,leave_type,start_time,end_time,days,reason,approve_level,leave_status)
                VALUES (?,?,?,?,?,?,?,?,'SUBMIT')
                """, serial, employee, type, start, end, days, reason, level);
        } else {
            db.sql.update("""
                UPDATE t_leave SET leave_type=?,start_time=?,end_time=?,days=?,reason=?,approve_level=?,leave_status='SUBMIT',
                    lock_version=lock_version+1 WHERE leave_id=?
                """, type, start, end, days, reason, level, serial);
        }
        }
        payload.put("days", days);
        payload.put("ruleVersion", rule.get("version_no"));
        return new Cases.Transition("PENDING", node, number(rule, "rule_id"), payload,
            db.map("days", days, "approval_node", node, "rule_version", rule.get("version_no")));
    }

    void cancel(String serial) {
        db.sql.update("UPDATE t_leave SET leave_status='CANCEL',lock_version=lock_version+1 WHERE leave_id=?", serial);
    }

    private BigDecimal days(LocalDateTime from, LocalDateTime to, JsonNode config, String type) {
        require(!to.isBefore(from) && BOUNDARIES.contains(from.toLocalTime()) && BOUNDARIES.contains(to.toLocalTime()),
            "起止时间须使用 08:00、12:00 或 18:00 的半天边界。");
        require(java.time.temporal.ChronoUnit.DAYS.between(from.toLocalDate(), to.toLocalDate()) <= 1500, "日期区间过长。");
        int halves = 0;
        boolean calendar = contains(config.path("calendarDays"), type);
        for (LocalDate day = from.toLocalDate(); !day.isAfter(to.toLocalDate()); day = day.plusDays(1)) {
            boolean week = day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY;
            if (!calendar && !contains(config.path("workdays"), day.toString())
                    && (!week || contains(config.path("holidays"), day.toString()))) continue;
            if (!day.atTime(8,0).isBefore(from) && !day.atTime(12,0).isAfter(to)) halves++;
            if (!day.atTime(12,0).isBefore(from) && !day.atTime(18,0).isAfter(to)) halves++;
        }
        return BigDecimal.valueOf(halves * 5L, 1);
    }

    static LocalDateTime time(String value, String label) {
        try { return LocalDateTime.parse(value == null ? "" : value); }
        catch (DateTimeParseException error) { throw Problem.invalid(label + "格式无效。"); }
    }

    private boolean contains(JsonNode array, String value) {
        for (var item : array) if (item.asText().equals(value)) return true;
        return false;
    }
}

