package cn.faculty;

import static cn.faculty.Core.*;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cases")
class Cases {
    private static final String FIELDS = """
        SELECT c.case_id,c.biz_type,c.biz_id,c.emp_id,c.org_id,c.current_node,c.status,c.expected_version,c.payload,c.rule_id,
               c.opened_by,c.updated_at,e.emp_name,o.org_name
        FROM t_case c JOIN t_employee e ON c.emp_id=e.emp_id JOIN t_org o ON c.org_id=o.org_id
        """;
    private final Core db;
    private final Leave leave;
    private final OtherCases other;
    private final TrainingPlans plans;
    private static final List<String> REVIEWERS = List.of("DEPT","COLLEG","HR","LEAD");
    private static final String[] LEAVE_CLOSERS = {"DEPT","COLLEG","HR","LEAD"};
    private static final String[] ASSESS_PROPOSERS = {"COLLEG","HR"};

    Cases(Core db, Leave leave, OtherCases other, TrainingPlans plans) {
        this.db = db;
        this.leave = leave;
        this.other = other;
        this.plans = plans;
    }

    record Draft(String type, String empId, Map<String, Object> payload, String requestKey) {}
    record Edit(Map<String, Object> payload, Integer expectedVersion) {}
    record Action(String action, String opinion, Integer expectedVersion, String requestKey, Map<String, Object> data) {}
    record Transition(String status, String node, Long rule, Map<String, Object> data, Map<String, Object> evidence) {}

    @GetMapping
    Map<String, Object> list(Authentication auth, @RequestParam(defaultValue = "") String type,
            @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        var filter = db.access(auth.getName()).filter("c.emp_id", "c.org_id", "SELF", "HR", "COLLEG", "DEPT", "LEAD");
        String condition = " WHERE c.biz_type IN ('LEAVE','TRAINING','ABROAD','MOVE') AND "
            + filter.where() + " AND (?='' OR c.biz_type=?) AND (?='' OR c.status=?) AND (c.status<>'DRAFT' OR c.opened_by=?)";
        int total = db.count("SELECT COUNT(*) FROM t_case c" + condition, filter.with(type, type, status, status, auth.getName()));
        var items = db.rows(FIELDS + condition + " ORDER BY c.updated_at DESC,c.case_id DESC LIMIT ? OFFSET ?",
            filter.with(type, type, status, status, auth.getName(), pageSize(size), pageOffset(page, size)));
        items.forEach(row -> row.remove("payload"));
        return db.map("items", items, "total", total, "page", page, "size", size);
    }

    @GetMapping("/inbox")
    Map<String, Object> inbox(Authentication auth, @RequestParam(defaultValue = "1") int page,
                              @RequestParam(defaultValue = "20") int size) {
        var access = db.access(auth.getName());
        if (!access.any("HR","COLLEG","DEPT","LEAD")) throw Problem.forbidden();
        var pending = new java.util.ArrayList<Filter>();
        for (String role : REVIEWERS) pending.add(new Filter("c.status IN ('PENDING','EXT_PENDING') AND c.current_node=?", List.of(role))
            .and(access.filter("c.emp_id", "c.org_id", role)));
        pending.add(new Filter("c.biz_type='LEAVE' AND c.status='CLOSE_PENDING'", List.of())
            .and(access.filter("c.emp_id", "c.org_id", LEAVE_CLOSERS)));
        pending.add(new Filter("c.biz_type='TRAINING' AND c.status='REGISTERED'", List.of())
            .and(access.filter("c.emp_id", "c.org_id", "HR")));
        pending.add(new Filter("c.biz_type='ABROAD' AND c.status IN ('PERMIT_PENDING','APPROVED','OUT')", List.of())
            .and(access.filter("c.emp_id", "c.org_id", "HR")));
        pending.add(new Filter("c.biz_type='ASSESS' AND c.status IN ('CONFIRMED','REVIEWED')", List.of())
            .and(access.filter("c.emp_id", "c.org_id", ASSESS_PROPOSERS)));
        pending.add(new Filter("c.biz_type='ASSESS' AND c.status='PROPOSED'", List.of())
            .and(access.filter("c.emp_id", "c.org_id", "LEAD")));
        pending.add(new Filter("c.biz_type='ASSESS' AND c.status IN ('CALCULATED','OBJECTED','APPROVED','PUBLISHED')", List.of())
            .and(access.filter("c.emp_id", "c.org_id", "HR")));
        var filter = new Filter("c.emp_id<>? AND (c.biz_type='ASSESS' OR c.opened_by<>?) AND c.biz_type IN ('LEAVE','TRAINING','ABROAD','MOVE','ASSESS')",
            List.of(access.actor(),access.actor())).and(Filter.any(pending));
        var items = db.rows("""
            SELECT c.case_id,c.biz_type,c.biz_id,c.status,c.updated_at,e.emp_name,o.org_name
            FROM t_case c JOIN t_employee e ON c.emp_id=e.emp_id JOIN t_org o ON c.org_id=o.org_id WHERE
            """ + filter.where() + " ORDER BY c.updated_at DESC,c.case_id DESC LIMIT ? OFFSET ?",
            filter.with(pageSize(size), pageOffset(page, size)));
        return db.map("items", items, "total", db.count("SELECT COUNT(*) FROM t_case c WHERE " + filter.where(), filter.with()),
            "page", page, "size", size);
    }

    @GetMapping("/{id}")
    Map<String, Object> get(Authentication auth, @PathVariable long id) {
        var row = find(id, false);
        var access = db.access(auth.getName());
        visible(access, row);
        return detail(row, access);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> draft(Authentication auth, @RequestBody Draft form) {
        String actor = auth.getName();
        String type = required(form.type(), 4, 8, "业务类型");
        require(List.of("LEAVE","TRAINING","ABROAD","MOVE").contains(type), "该业务不接受此类申请。");
        String empId = form.empId() == null || form.empId().isBlank() ? actor : required(form.empId(), 10, 10, "工号");
        var access = db.access(actor);
        var person = db.employee(empId, true);
        String org = string(person, "org_id");
        if ("MOVE".equals(type)) access.need(empId, org, "HR");
        else if ("TRAINING".equals(type)) access.need(empId, org, "SELF", "HR", "COLLEG");
        else access.need(empId, org, "SELF");
        state("01".equals(person.get("emp_status")) || type.equals("MOVE"), "当前人员身份不能提交该业务。");
        Map<String, Object> data = clean(type, form.payload());
        String key = required(form.requestKey(), 8, 64, "请求号");
        String digest = db.hash(db.encode(db.map("type", type, "employee", empId, "payload", new java.util.TreeMap<>(data))));
        db.one("SELECT user_id FROM t_user WHERE user_id=? FOR UPDATE", actor);
        var previous = db.rows("SELECT case_id,request_digest FROM t_case WHERE opened_by=? AND request_key=?", actor, key);
        if (!previous.isEmpty()) {
            var receipt = previous.getFirst();
            state(digest.equals(receipt.get("request_digest")), "请求号已用于不同内容。");
            return get(auth, number(receipt, "case_id"));
        }
        if ("TRAINING".equals(type)) plans.requirePublishedMember(string(data, "planId"), empId);
        String serial = switch (type) {
            case "LEAVE" -> db.daily("LV", 6);
            case "ABROAD" -> db.daily("CG", 6);
            case "MOVE" -> db.daily("YD", 6);
            default -> {
                String year = String.valueOf(db.today().getYear());
                yield "PX" + year + db.sequence("PX", year, 6);
            }
        };
        long id = db.insert("""
            INSERT INTO t_case(biz_type,biz_id,emp_id,org_id,status,payload,opened_by,request_key,request_digest)
            VALUES (?,?,?,?,'DRAFT',?,?,?,?)
            """, type, serial, empId, org, db.encode(data), actor, key, digest);
        append(id, actor, "DRAFT", null, null, "DRAFT", null, null, 0, null);
        return get(auth, id);
    }

    @PutMapping("/{id}")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> edit(Authentication auth, @PathVariable long id, @RequestBody Edit form) {
        var access = db.access(auth.getName());
        var row = lock(id, access);
        if (!owner(access, row)) throw Problem.forbidden();
        String status = string(row, "status");
        state(List.of("DRAFT","RETURNED").contains(status), "此状态不能修改申请。");
        int version = expected(row, form.expectedVersion());
        Map<String, Object> data = clean(string(row, "biz_type"), form.payload());
        if ("TRAINING".equals(row.get("biz_type"))) {
            plans.requirePublishedMember(string(data, "planId"), string(row, "emp_id"));
        }
        advance(id, version, new Transition(status, null, null, data, null));
        append(id, auth.getName(), "EDIT", null, status, status, null, null, version + 1, null);
        return get(auth, id);
    }

    @PostMapping("/{id}/actions")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> action(Authentication auth, @PathVariable long id, @RequestBody Action form) {
        var access = db.access(auth.getName());
        var row = lock(id, access);
        String key = required(form.requestKey(), 8, 64, "请求号");
        String action = required(form.action(), 3, 24, "办理动作");
        String opinion = optional(form.opinion(), 500, "处理意见");
        var data = form.data() == null ? Map.<String, Object>of() : form.data();
        String digest = db.hash(db.encode(db.map("action", action, "opinion", opinion,
            "version", form.expectedVersion(), "data", new java.util.TreeMap<>(data))));
        var previous = db.rows("""
            SELECT operator_id,request_digest FROM t_case_action WHERE case_id=? AND request_key=?
            """, id, key);
        if (!previous.isEmpty()) {
            var receipt = previous.getFirst();
            if (!auth.getName().equals(receipt.get("operator_id"))) throw Problem.forbidden();
            state(digest.equals(receipt.get("request_digest")), "请求号已用于不同办理内容。");
            return detail(row, access);
        }
        int version = expected(row, form.expectedVersion());
        String status = string(row, "status");
        if (!allowed(access, row).contains(action)) throw Problem.forbidden();
        Transition transition;
        if ("CANCEL".equals(action)) {
            transition = new Transition("CANCELLED", null, ruleId(row), db.object(row.get("payload")), null);
            if ("LEAVE".equals(row.get("biz_type"))) leave.cancel(string(row, "biz_id"));
            if ("ABROAD".equals(row.get("biz_type"))) other.cancelAbroad(string(row, "biz_id"));
        } else if ("LEAVE".equals(row.get("biz_type"))) {
            transition = leave.act(row, access.actor(), action, opinion, data);
        } else {
            transition = other.act(row, access.actor(), action, opinion, data);
        }
        advance(id, version, transition);
        append(id, auth.getName(), action, opinion, status, transition.status(), key, digest, version + 1, transition.evidence());
        db.audit(auth.getName(), action, string(row, "biz_type"), row.get("biz_id"), db.map("case_id", id, "status", transition.status()));
        return get(auth, id);
    }

    Map<String, Object> find(long id, boolean lock) {
        return db.one(FIELDS + " WHERE c.biz_type IN ('LEAVE','TRAINING','ABROAD','MOVE') AND c.case_id=?" + (lock ? " FOR UPDATE OF c" : ""), id);
    }

    Map<String, Object> lock(long id, Access access) {
        var reference = find(id, false);
        visible(access, reference);
        db.employee(string(reference, "emp_id"), true);
        var row = find(id, true);
        visible(access, row);
        return row;
    }

    void visible(Access access, Map<String, Object> row) {
        access.need(string(row, "emp_id"), string(row, "org_id"), "SELF", "HR", "COLLEG", "DEPT", "LEAD");
        if ("DRAFT".equals(row.get("status")) && !access.actor().equals(row.get("opened_by"))) throw Problem.forbidden();
    }

    boolean uploadable(Access access, Map<String, Object> row) {
        String status = string(row, "status");
        if ("TRAINING".equals(row.get("biz_type"))) {
            if ("CLOSED".equals(status)) return allowed(access,row).contains("CORRECT_HOURS");
            return List.of("DRAFT","RETURNED","REGISTERED").contains(status)
                && access.can(string(row, "emp_id"), string(row, "org_id"), "SELF");
        }
        return owner(access, row) && List.of("DRAFT","RETURNED","APPROVED","OUT","CLOSE_PENDING","REGISTERED","EXT_PENDING","PERMIT_PENDING").contains(status)
            || !"CLOSED".equals(status) && allowed(access, row).stream().anyMatch(List.of("VERIFY","BACK","CLOSE_VERIFY","DEPART","CONFIRM_PERMIT")::contains);
    }

    private boolean owner(Access access, Map<String, Object> row) {
        String emp = string(row, "emp_id");
        String org = string(row, "org_id");
        if (!access.actor().equals(row.get("opened_by"))) return false;
        return switch (string(row, "biz_type")) {
            case "MOVE" -> access.can(emp, org, "HR");
            case "TRAINING" -> access.can(emp, org, "SELF", "HR", "COLLEG");
            case "LEAVE", "ABROAD" -> access.can(emp, org, "SELF");
            default -> false;
        };
    }

    private List<String> allowed(Access access, Map<String, Object> row) {
        String emp = string(row, "emp_id");
        String org = string(row, "org_id");
        String type = string(row, "biz_type");
        String status = string(row, "status");
        String node = string(row, "current_node");
        boolean owner = owner(access, row);
        boolean otherActor = !access.actor().equals(emp) && !access.actor().equals(row.get("opened_by"));
        if (List.of("DRAFT","RETURNED").contains(status) && owner) return List.of("SUBMIT","CANCEL");
        if ("PENDING".equals(status)) {
            if (otherActor && node != null && access.can(emp, org, node)) return List.of("APPROVE","RETURN","REJECT");
            return owner ? List.of("CANCEL") : List.of();
        }
        if ("LEAVE".equals(type) && "APPROVED".equals(status) && owner) return List.of("CLOSE_REQUEST","EXTEND");
        if ("LEAVE".equals(type) && "EXT_PENDING".equals(status)) {
            if (otherActor && node != null && access.can(emp,org,node)) return List.of("EXT_APPROVE","EXT_RETURN","EXT_REJECT");
            return owner ? List.of("EXT_CANCEL") : List.of();
        }
        if ("LEAVE".equals(type) && "CLOSE_PENDING".equals(status) && otherActor
                && access.can(emp, org, LEAVE_CLOSERS)) return List.of("CLOSE_VERIFY");
        if ("TRAINING".equals(type) && "REGISTERED".equals(status) && otherActor
                && access.can(emp, org, "HR")) return List.of("VERIFY");
        if ("TRAINING".equals(type) && "CLOSED".equals(status) && otherActor && access.can(emp,org,"HR")) return List.of("CORRECT_HOURS");
        if ("ABROAD".equals(type) && otherActor && access.can(emp, org, "HR")) {
            if ("PERMIT_PENDING".equals(status)) return List.of("CONFIRM_PERMIT");
            if ("APPROVED".equals(status)) return List.of("DEPART");
            if ("OUT".equals(status)) return List.of("BACK");
        }
        return List.of();
    }

    private Map<String, Object> detail(Map<String, Object> row, Access access) {
        long id = number(row, "case_id");
        row.put("payload", db.decode(row.get("payload")));
        row.put("available_actions", allowed(access, row));
        row.put("editable", owner(access, row) && List.of("DRAFT","RETURNED").contains(row.get("status")));
        row.put("uploadable", uploadable(access, row));
        row.put("history", db.rows("""
            SELECT a.action_id,a.action_code,a.operator_id,e.emp_name AS operator_name,a.opinion,a.acted_at,
                   a.from_status,a.to_status,a.evidence
            FROM t_case_action a LEFT JOIN t_employee e ON e.emp_id=a.operator_id
            WHERE a.case_id=? ORDER BY a.action_id
            """, id));
        row.put("attachments", db.rows("""
            SELECT attachment_id,file_name,byte_size,sha256,scan_status,created_at
            FROM t_attachment WHERE case_id=? ORDER BY attachment_id
            """, id));
        if ("TRAINING".equals(row.get("biz_type"))) row.put("travel", db.rows("""
            SELECT a.abroad_id,a.apply_status,a.actual_back_date,c.case_id,c.org_id
            FROM t_abroad a JOIN t_case c ON c.biz_type='ABROAD' AND c.biz_id=a.abroad_id
            WHERE a.training_id=?
            ORDER BY c.case_id DESC
            """, row.get("biz_id")).stream().filter(travel -> access.can(string(row, "emp_id"), string(travel, "org_id"),
                "SELF","HR","COLLEG","DEPT","LEAD")).toList());
        return row;
    }

    private Map<String, Object> clean(String type, Map<String, Object> data) {
        var value = data == null ? Map.<String, Object>of() : data;
        var fields = switch (type) {
            case "LEAVE" -> List.of("leaveType","startTime","endTime","reason");
            case "TRAINING" -> List.of("planId");
            case "ABROAD" -> List.of("abroadType","country","startDate","endDate","trainingId");
            case "MOVE" -> List.of("moveType","effectDate","reason","handover","assets","targetOrg","targetPost","targetTeacherType");
            default -> List.<String>of();
        };
        require(fields.containsAll(value.keySet()), "申请含无法识别的字段。");
        for (Object field : value.values()) {
            require(field == null || field instanceof String text && text.length() <= 250, "请检查申请字段的格式与长度。");
        }
        return value;
    }

    private int expected(Map<String, Object> row, Integer version) {
        if (!Objects.equals(integer(row, "expected_version"), version)) {
            throw Problem.conflict("单据已更新，请刷新后重新办理。");
        }
        return version;
    }

    private void advance(long id, int expected, Transition transition) {
        state(db.sql.update("""
            UPDATE t_case SET status=?,current_node=?,rule_id=?,payload=?,expected_version=expected_version+1
            WHERE case_id=? AND expected_version=?
            """, transition.status(), transition.node(), transition.rule(), db.encode(transition.data()), id, expected) == 1,
            "单据已更新，请刷新后重新办理。");
    }

    static Long ruleId(Map<String, Object> row) {
        return row.get("rule_id") == null ? null : number(row, "rule_id");
    }

    void append(long id, String actor, String action, String opinion, String from, String to,
                String key, String digest, int version, Map<String, Object> evidence) {
        db.sql.update("""
            INSERT INTO t_case_action(case_id,operator_id,action_code,opinion,from_status,to_status,request_key,
                request_digest,result_version,evidence) VALUES (?,?,?,?,?,?,?,?,?,?)
            """, id, actor, action, opinion, from, to, key, digest, version,
            evidence == null ? null : db.encode(evidence));
    }
}

