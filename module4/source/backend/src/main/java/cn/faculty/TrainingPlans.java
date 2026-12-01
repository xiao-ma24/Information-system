package cn.faculty;

import static cn.faculty.Core.*;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/training-plans")
class TrainingPlans {
    private final Core db;

    TrainingPlans(Core db) {
        this.db = db;
    }

    record Draft(String name, String trainType, LocalDate startDate, List<String> employees) {}

    @GetMapping
    List<Map<String, Object>> eligible(Authentication auth, @RequestParam(required = false) String empId) {
        String employee = empId == null || empId.isBlank() ? auth.getName() : required(empId, 10, 10, "工号");
        var person = db.employee(employee, false);
        db.access(auth.getName()).need(employee, string(person, "org_id"), "SELF", "HR", "COLLEG");
        return db.rows("""
            SELECT p.plan_id,p.name,p.train_type,p.start_date,p.published_at,t.train_id
            FROM t_training_plan p JOIN t_training_roster r ON r.plan_id=p.plan_id
            JOIN t_employee e ON e.emp_id=r.emp_id AND e.emp_status='01'
            LEFT JOIN t_training t ON t.plan_id=p.plan_id AND t.emp_id=r.emp_id
            WHERE r.emp_id=? AND p.published_at IS NOT NULL
            ORDER BY p.start_date DESC,p.plan_id DESC
            """, employee);
    }

    @GetMapping("/manage")
    Map<String, Object> plans(Authentication auth, @RequestParam(defaultValue = "1") int page,
                              @RequestParam(defaultValue = "20") int size) {
        db.access(auth.getName()).need(null, null, "HR");
        var items = db.rows("""
            SELECT p.*,u.emp_name AS publisher,
                (SELECT COUNT(*) FROM t_training_roster r WHERE r.plan_id=p.plan_id) AS roster_count
            FROM t_training_plan p LEFT JOIN t_employee u ON u.emp_id=p.published_by
            ORDER BY p.plan_id DESC LIMIT ? OFFSET ?
            """, pageSize(size), pageOffset(page, size));
        return db.map("items", items, "total", db.count("SELECT COUNT(*) FROM t_training_plan"));
    }

    @GetMapping("/{id}/roster")
    List<Map<String, Object>> roster(Authentication auth, @PathVariable long id) {
        db.access(auth.getName()).need(null, null, "HR");
        db.one("SELECT plan_id FROM t_training_plan WHERE plan_id=?", id);
        return db.rows("""
            SELECT e.emp_id,e.emp_name,o.org_name FROM t_training_roster r
            JOIN t_employee e ON e.emp_id=r.emp_id JOIN t_org o ON o.org_id=e.org_id
            WHERE r.plan_id=? ORDER BY e.emp_id
            """, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> draft(Authentication auth, @RequestBody Draft form) {
        String actor = auth.getName();
        db.access(actor).need(null, null, "HR");
        long id = db.insert("""
            INSERT INTO t_training_plan(name,train_type,start_date,created_by) VALUES (?,?,?,?)
            """, required(form.name(), 1, 60, "培训名称"), checkedType(form.trainType()), startDate(form.startDate()), actor);
        replaceRoster(id, form.employees());
        db.audit(actor, "DRAFT_ROSTER", "TRAINING_PLAN", id, null);
        return db.map("plan_id", id);
    }

    @PutMapping("/{id}")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> edit(Authentication auth, @PathVariable long id, @RequestBody Draft form) {
        String actor = auth.getName();
        db.access(actor).need(null, null, "HR");
        unpublished(id);
        db.sql.update("UPDATE t_training_plan SET name=?,train_type=?,start_date=? WHERE plan_id=?",
            required(form.name(), 1, 60, "培训名称"), checkedType(form.trainType()), startDate(form.startDate()), id);
        replaceRoster(id, form.employees());
        db.audit(actor, "EDIT_ROSTER", "TRAINING_PLAN", id, null);
        return db.map("plan_id", id);
    }

    @PostMapping("/{id}/publish")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> publish(Authentication auth, @PathVariable long id) {
        String actor = auth.getName();
        db.access(actor).need(null, null, "HR");
        var plan = db.one("SELECT plan_id,published_at FROM t_training_plan WHERE plan_id=? FOR UPDATE", id);
        if (plan.get("published_at") != null) return published(id);
        state(db.count("SELECT COUNT(*) FROM t_training_roster WHERE plan_id=?", id) > 0, "名单不能为空。");
        state(db.count("""
            SELECT COUNT(*) FROM t_training_roster r JOIN t_employee e ON e.emp_id=r.emp_id
            WHERE r.plan_id=? AND e.emp_status<>'01'
            """, id) == 0, "名单含已离岗人员，请修改草稿后发布。");
        db.sql.update("UPDATE t_training_plan SET published_at=?,published_by=? WHERE plan_id=?", db.now(), actor, id);
        db.audit(actor, "PUBLISH_ROSTER", "TRAINING_PLAN", id, null);
        return published(id);
    }

    private Map<String, Object> published(long id) {
        return db.one("""
            SELECT p.plan_id,p.published_at,e.emp_name AS publisher FROM t_training_plan p
            JOIN t_employee e ON e.emp_id=p.published_by WHERE p.plan_id=?
            """, id);
    }

    @GetMapping("/overseas")
    List<Map<String, Object>> overseas(Authentication auth) {
        return db.rows("""
            SELECT t.train_id,t.train_name,t.start_date,c.case_id
            FROM t_training t JOIN t_case c ON c.biz_type='TRAINING' AND c.biz_id=t.train_id
            WHERE t.emp_id=? AND t.train_type='04' AND c.status='REGISTERED'
            ORDER BY t.start_date DESC,t.train_id DESC
            """, auth.getName());
    }

    Map<String, Object> requirePublishedMember(String value, String employee) {
        String plan = required(value, 1, 19, "已发布培训");
        require(plan.matches("[1-9][0-9]{0,17}"), "请选择已发布的培训。");
        var found = db.rows("""
            SELECT p.plan_id,p.name,p.train_type,p.start_date
            FROM t_training_plan p JOIN t_training_roster r ON r.plan_id=p.plan_id
            JOIN t_employee e ON e.emp_id=r.emp_id
            WHERE p.plan_id=? AND r.emp_id=? AND p.published_at IS NOT NULL AND e.emp_status='01'
            """, Long.parseLong(plan), employee);
        if (found.isEmpty()) throw Problem.conflict("仅已发布名单内的在职人员可以申请这项培训。");
        return found.getFirst();
    }

    private void unpublished(long id) {
        state(db.one("SELECT published_at FROM t_training_plan WHERE plan_id=? FOR UPDATE", id).get("published_at") == null,
            "名单已发布。如需调整，请新建名单。");
    }

    private void replaceRoster(long id, List<String> roster) {
        require(roster != null && !roster.isEmpty() && roster.size() <= 500, "请填写 1 至 500 名参训人员。");
        var employees = new LinkedHashSet<String>();
        for (String value : roster) {
            String employee = required(value, 10, 10, "参训工号");
            require(employee.matches("E[0-9]{9}") && employees.add(employee), "名单包含无效或重复工号。");
            if (db.count("SELECT COUNT(*) FROM t_employee WHERE emp_id=? AND emp_status='01'", employee) == 0) {
                throw Problem.invalid("名单包含不存在或已离岗的工号。");
            }
        }
        db.sql.update("DELETE FROM t_training_roster WHERE plan_id=?", id);
        db.sql.batchUpdate("INSERT INTO t_training_roster(plan_id,emp_id) VALUES (?,?)",
            employees.stream().map(employee -> new Object[]{id, employee}).toList());
    }

    private String checkedType(String type) {
        db.code("TRAIN_TYPE", type);
        return type;
    }

    private LocalDate startDate(LocalDate date) {
        require(date != null && date.getYear() >= 2000 && date.getYear() <= 2099, "请选择培训开始日期。");
        return date;
    }
}
