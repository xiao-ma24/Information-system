package cn.faculty;

import static cn.faculty.Core.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class Employees {
    private static final String LIST_FIELDS = """
        SELECT e.emp_id,e.emp_name,e.org_id,o.org_name,e.post_type,e.teacher_type,e.emp_status
        FROM t_employee e JOIN t_org o ON o.org_id=e.org_id
        """;
    private final Core db;
    private final Identity identity;
    private final PasswordEncoder passwords;
    private final Exchange exchange;
    private final FinancePayroll finance;
    private final boolean cloudSync;

    Employees(Core db, Identity identity, PasswordEncoder passwords, Exchange exchange, FinancePayroll finance,
              @Value("${faculty.cloud.enabled:false}") boolean cloudSync) {
        this.db = db;
        this.identity = identity;
        this.passwords = passwords;
        this.exchange = exchange;
        this.finance = finance;
        this.cloudSync = cloudSync;
    }

    @GetMapping("/reference")
    Map<String, Object> reference() {
        return db.map("organizations", db.rows("SELECT org_id,org_name,parent_id FROM t_org ORDER BY org_id"),
            "dictionary", db.rows("""
                SELECT dict_type,code,name,assessment_family FROM t_dict WHERE enabled=TRUE
                AND (valid_from IS NULL OR valid_from<=?) AND (valid_to IS NULL OR valid_to>=?) ORDER BY dict_type,sort_order
                """, db.today(), db.today()), "today", db.today(), "cloud_sync", cloudSync, "finance_payroll", finance.enabled());
    }

    @GetMapping("/employees/me")
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    Map<String, Object> own(Authentication auth) {
        return profile(auth, auth.getName());
    }

    @GetMapping("/employees/{empId}")
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    Map<String, Object> profile(Authentication auth, @PathVariable String empId) {
        var access = db.access(auth.getName());
        var person = db.employee(empId, false);
        String org = string(person, "org_id");
        access.need(empId, org, "SELF", "HR", "DEPT", "COLLEG", "LEAD");
        var profile = db.one(LIST_FIELDS.replace("e.emp_status",
                "e.emp_status,e.post_level,e.title_code,e.edu_level,e.work_date,e.lock_version")
            + " WHERE e.emp_id=?", empId);
        boolean own = empId.equals(auth.getName());
        if (own || access.can(empId, org, "HR")) {
            profile.putAll(finance.enabled() ? finance.profile(empId) : db.one("""
                SELECT salary,phone,birth_date,(
                    SELECT MAX(source_period) FROM t_exchange
                    WHERE direction='IN' AND biz_type='SALARY' AND status='ACCEPTED' AND biz_id=e.emp_id
                ) AS salary_period FROM t_employee e WHERE emp_id=?
                """, empId));
            db.audit(auth.getName(), "VIEW_PROFILE", "EMPLOYEE", empId, null);
        }
        var version = profile.remove("lock_version");
        if (access.can(empId, org, "HR")) profile.put("edit_version", version);
        profile.put("active_leave", db.count("""
            SELECT COUNT(*) FROM t_leave WHERE emp_id=? AND leave_status='APPR' AND start_time<=? AND end_time>?
            """, empId, db.now(), db.now()) > 0);
        profile.put("active_abroad", db.count("SELECT COUNT(*) FROM t_abroad WHERE emp_id=? AND apply_status='OUT'", empId) > 0);
        return profile;
    }

    @GetMapping("/employees")
    Map<String, Object> list(Authentication auth, @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String org, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return search(db.access(auth.getName()), q, org, page, size);
    }

    private Map<String, Object> search(Access access, String query, String organization, int page, int size) {
        var filter = access.filter("e.emp_id", "e.org_id", "SELF", "HR", "DEPT", "COLLEG", "LEAD");
        String q = query.strip();
        require(q.length() <= 30, "搜索词太长。");
        if (!organization.isEmpty() && !access.can(null, organization, "HR", "DEPT", "COLLEG", "LEAD")) {
            throw Problem.forbidden();
        }
        String conditions = " WHERE " + filter.where() + """
             AND (?='' OR e.org_id=?) AND (?='' OR LOCATE(?,e.emp_id)>0 OR LOCATE(?,e.emp_name)>0)
            """;
        int total = db.count("SELECT COUNT(*) FROM t_employee e" + conditions,
            filter.with(organization, organization, q, q, q));
        var items = db.rows(LIST_FIELDS + conditions + " ORDER BY e.emp_id LIMIT ? OFFSET ?",
            filter.with(organization, organization, q, q, q, pageSize(size), pageOffset(page, size)));
        return db.map("items", items, "total", total, "page", page, "size", size);
    }

    record Hire(String empName, String identityCode, String approvalRef, String orgId, String postType,
                String teacherType, String postLevel, String titleCode, String education, String phone,
                LocalDate workDate, LocalDate birthDate, LocalDate effectiveDate, String requestKey) {}

    record Correction(Integer expectedVersion, String empName, String postLevel, String titleCode, String education,
                      String phone, LocalDate workDate, LocalDate birthDate, String reason) {}

    @PatchMapping("/employees/{empId}")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> correct(Authentication auth, @PathVariable String empId, @RequestBody Correction form) {
        String actor = auth.getName();
        var access = db.access(actor);
        var before = db.one("""
            SELECT org_id,lock_version,emp_name,post_level,title_code,edu_level,phone,work_date,birth_date
            FROM t_employee WHERE emp_id=? FOR UPDATE
            """, empId);
        access.need(empId, string(before, "org_id"), "HR");
        state(Objects.equals(integer(before, "lock_version"), form.expectedVersion()), "档案已更新，请刷新后重试。");
        String reason = required(form.reason(), 3, 200, "更正原因");
        require(form.workDate() != null && !form.workDate().isAfter(db.today()), "参加工作日期不能晚于当前日期。");
        require(form.birthDate() == null || form.birthDate().isBefore(form.workDate()), "出生日期须早于参加工作日期。");
        var after = db.map("emp_name", required(form.empName(), 1, 30, "姓名"),
            "post_level", optional(form.postLevel(), 4, "岗位等级"), "title_code", optional(form.titleCode(), 4, "职称代码"),
            "edu_level", optional(form.education(), 10, "学历"), "phone", optional(form.phone(), 20, "电话"),
            "work_date", form.workDate(), "birth_date", form.birthDate());
        var changes = new java.util.LinkedHashMap<String, Object>();
        after.forEach((field, value) -> {
            if (!Objects.equals(before.get(field), value)) changes.put(field, db.map("before", before.get(field), "after", value));
        });
        require(!changes.isEmpty(), "请至少更正一项档案资料。");
        db.sql.update("""
            UPDATE t_employee SET emp_name=?,post_level=?,title_code=?,edu_level=?,phone=?,work_date=?,birth_date=?,
                lock_version=lock_version+1 WHERE emp_id=?
            """, after.get("emp_name"), after.get("post_level"), after.get("title_code"), after.get("edu_level"),
            after.get("phone"), after.get("work_date"), after.get("birth_date"), empId);
        db.audit(actor, "CORRECT_PROFILE", "EMPLOYEE", empId, db.map("reason", reason, "changes", changes));
        return profile(auth, empId);
    }

    @GetMapping("/employees/{empId}/corrections")
    List<Map<String, Object>> corrections(Authentication auth, @PathVariable String empId) {
        db.access(auth.getName()).need(empId, string(db.employee(empId, false), "org_id"), "HR");
        var rows = db.rows("""
            SELECT a.audit_id,a.occurred_at,a.details,e.emp_name AS operator_name
            FROM t_audit a LEFT JOIN t_employee e ON e.emp_id=a.actor_id
            WHERE a.object_type='EMPLOYEE' AND a.object_id=? AND a.action='CORRECT_PROFILE'
            ORDER BY a.audit_id DESC LIMIT 100
            """, empId);
        rows.forEach(row -> row.put("details", db.decode(row.get("details"))));
        return rows;
    }

    @PostMapping("/employees")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> hire(Authentication auth, @RequestBody Hire form) {
        String actor = auth.getName();
        var access = db.access(actor);
        String org = required(form.orgId(), 6, 6, "所属机构");
        access.need(null, org, "HR");
        db.one("SELECT org_id FROM t_org WHERE org_id=?", org);
        String name = required(form.empName(), 1, 30, "姓名");
        String token = identity.normalized(form.identityCode());
        String reference = required(form.approvalRef(), 3, 64, "批准依据编号");
        String key = required(form.requestKey(), 8, 64, "请求号");
        String digest = identity.lookup(db.encode(form));
        db.one("SELECT user_id FROM t_user WHERE user_id=? FOR UPDATE", actor);
        var previous = db.rows("""
            SELECT emp_id,request_digest FROM t_case WHERE opened_by=? AND request_key=? AND biz_type='JOIN'
            """, actor, key);
        if (!previous.isEmpty()) {
            var receipt = previous.getFirst();
            state(digest.equals(receipt.get("request_digest")), "请求号已用于不同建档内容。");
            return db.map("emp_id", receipt.get("emp_id"), "login_name", receipt.get("emp_id"), "replayed", true);
        }
        db.code("POST", form.postType());
        String teacherType = optional(form.teacherType(), 2, "岗位类型");
        if ("TEACHER".equals(db.assessmentFamily(form.postType()))) db.code("TEACHER_TYPE", teacherType);
        else require(teacherType == null, "该人员类别无需选择教师岗位类型。");
        require(form.workDate() != null && !form.workDate().isAfter(db.today()), "参加工作日期不能晚于当前日期。");
        require(form.effectiveDate() != null && !form.effectiveDate().isAfter(db.today()) && !form.effectiveDate().isBefore(form.workDate()),
            "入职生效日期须在参加工作日与当前日期之间。");
        require(form.effectiveDate().getYear() >= 1000, "入职生效日期须使用四位年份。");
        require(form.birthDate() == null || form.birthDate().isBefore(form.workDate()), "出生日期须早于参加工作日期。");
        String lookup = identity.lookup(token);
        if (db.count("SELECT COUNT(*) FROM t_employee WHERE id_lookup=?", lookup) > 0) {
            throw Problem.conflict("同一核验身份已有档案，请进行人工核验。");
        }
        String id = db.employeeId(form.effectiveDate());
        String password = identity.initialPassword();
        try {
            db.sql.update("""
                INSERT INTO t_employee(emp_id,emp_name,id_card,org_id,post_type,post_level,title_code,edu_level,
                    work_date,emp_status,phone,birth_date,teacher_type,id_lookup)
                VALUES (?,?,?,?,?,?,?,?,?,'01',?,?,?,?)
                """, id, name, identity.seal(token), org, form.postType(), optional(form.postLevel(), 4, "岗位等级"),
                optional(form.titleCode(), 4, "职称代码"), optional(form.education(), 10, "学历"), form.workDate(),
                optional(form.phone(), 20, "电话"), form.birthDate(), teacherType, lookup);
        } catch (DuplicateKeyException duplicate) {
            throw Problem.conflict("身份或工号已登记，请进行人工核验。");
        }
        db.sql.update("INSERT INTO t_user(user_id,login_name,pwd_hash,role_code,user_status) VALUES (?,?,?,'NEW','00')",
            id, id, passwords.encode(password));
        db.sql.update("INSERT INTO t_user_scope(user_id,role_code,scope_mode,created_by) VALUES (?,'SELF','SELF',?)", id, actor);

        long caseId = recordHire(actor, id, org, form.postType(), form.effectiveDate(), reference, key, digest);
        return db.map("emp_id", id, "login_name", id, "case_id", caseId, "temporary_password", password);
    }

    long recordHire(String actor, String id, String org, String postType, LocalDate entryDate,
                    String reference, String key, String digest) {
        String movement = db.daily("YD", 6);
        db.sql.update("""
            INSERT INTO t_movement(move_id,emp_id,move_type,effect_date,reason,handover_flag,asset_return,approve_id)
            VALUES (?,?,'JOIN',?,'入职建档','2','02',?)
            """, movement, id, entryDate, actor);
        long caseId = db.insert("""
            INSERT INTO t_case(biz_type,biz_id,emp_id,org_id,status,payload,opened_by,request_key,request_digest)
            VALUES ('JOIN',?,?,?,'CLOSED',?,?,?,?)
            """, movement, id, org, db.encode(db.map("approval_ref", reference, "effective_date", entryDate)),
            actor, key, digest);
        db.sql.update("""
            INSERT INTO t_case_action(case_id,action_code,operator_id,to_status,result_version)
            VALUES (?,'OPEN_ACCOUNT',?,'CLOSED',0)
            """, caseId, actor);
        db.audit(actor, "HIRE", "EMPLOYEE", id, db.map("case_id", caseId));
        exchange.outgoing("EMPLOYEE", "hire-" + movement, id, actor,
            db.map("emp_id", id, "org_id", org, "post_type", postType, "effective_date", entryDate));
        return caseId;
    }
}

