package cn.faculty;

import static cn.faculty.Core.*;

import java.time.LocalDate;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

@Component
class Operations {
    private final Core db;
    private final Cases cases;
    private final Exchange exchange;
    private final TransactionTemplate transaction;
    private final boolean enabled;

    Operations(Core db, Cases cases, Exchange exchange, PlatformTransactionManager manager,
               @Value("${faculty.jobs-enabled}") boolean enabled) {
        this.db = db;
        this.cases = cases;
        this.exchange = exchange;
        this.transaction = new TransactionTemplate(manager);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.enabled = enabled;
    }

    @Scheduled(initialDelay = 35_000, fixedDelay = 60_000)
    void scheduled() {
        if (enabled) run(null);
    }

    Map<String, Object> run(String actor) {
        if (actor != null) db.access(actor).need(null, null, "HR");
        long job = db.insert("INSERT INTO t_job_run(job_name,status) VALUES ('DUE_BUSINESS','RUNNING')");
        int movements = 0;
        int notices = 0;
        int failed = 0;
        var pending = db.rows("""
            SELECT c.case_id FROM t_case c JOIN t_movement m ON m.move_id=c.biz_id
            WHERE c.biz_type='MOVE' AND c.status='SCHEDULED' AND m.effect_date<=? ORDER BY m.effect_date,c.case_id
            """, db.today());
        for (var candidate : pending) {
            try {
                if (Boolean.TRUE.equals(transaction.execute(context -> apply(number(candidate, "case_id"), actor)))) movements++;
            } catch (RuntimeException error) {
                failed++;
                db.audit(actor, "MOVEMENT_CHECK", "CASE", candidate.get("case_id"),
                    db.map("action_pending", true, "error", error.getClass().getSimpleName()));
            }
        }
        try {
            notices = java.util.Objects.requireNonNull(transaction.execute(context -> refreshAbroad()));
        } catch (RuntimeException error) {
            failed++;
        }
        db.sql.update("""
            UPDATE t_job_run SET status=?,finished_at=?,affected_count=?,message=? WHERE job_id=?
            """, failed == 0 ? "OK" : "PARTIAL", db.now(), movements + notices, "待复查项 " + failed, job);
        return db.map("job_id", job, "applied_movements", movements, "new_notices", notices, "failed", failed);
    }

    boolean apply(long caseId, String actor) {
        var initial = cases.find(caseId, false);
        String employee = string(initial, "emp_id");
        var person = db.employee(employee, true);
        var row = cases.find(caseId, true);
        if (!"SCHEDULED".equals(row.get("status"))) return false;
        var movement = db.one("""
            SELECT move_id,move_type,effect_date,approve_id,target_org_id,target_post_type FROM t_movement WHERE move_id=?
            """, row.get("biz_id"));
        LocalDate effective = (LocalDate) movement.get("effect_date");
        if (effective.isAfter(db.today())) return false;
        var payload = db.object(row.get("payload"));
        String type = string(movement, "move_type");
        String before = string(person, "emp_status");
        state(type.equals("REHIRE") ? !before.equals("01") : before.equals("01"), "人员状态变化，异动待人工核验。");
        String org = string(person, "org_id");
        String post = string(person, "post_type");
        String teacher = string(person, "teacher_type");
        if (type.equals("POST") || type.equals("REHIRE")) {
            org = string(movement, "target_org_id");
            post = string(movement, "target_post_type");
            teacher = "TEACHER".equals(db.assessmentFamily(post)) ? string(payload, "targetTeacherType") : null;
        }
        String status = switch (type) { case "EXIT" -> "04"; case "RETIRE" -> "05"; default -> "01"; };
        db.sql.update("""
            UPDATE t_employee SET org_id=?,post_type=?,teacher_type=?,emp_status=?,lock_version=lock_version+1 WHERE emp_id=?
            """, org, post, teacher, status, employee);
        if ("EXIT".equals(type) || "RETIRE".equals(type) || "REHIRE".equals(type) || "POST".equals(type)) {
            if (!"REHIRE".equals(type)) db.sql.update("""
                UPDATE t_user_scope SET valid_to=GREATEST(valid_from,?) WHERE user_id=? AND role_code<>'SELF' AND (valid_to IS NULL OR valid_to>?)
                """, db.now(), employee, db.now());
            db.sql.update("UPDATE t_user SET user_status=?,lock_version=lock_version+1 WHERE user_id=?",
                type.equals("EXIT") ? "02" : "00", employee);
        }
        payload.put("appliedAt", db.now().toString());
        db.sql.update("UPDATE t_case SET status='CLOSED',payload=?,expected_version=expected_version+1 WHERE case_id=?",
            db.encode(payload), caseId);
        var evidence = db.map("emp_id", employee, "move_id", movement.get("move_id"), "before_status", before,
            "after_status", status, "before_org", person.get("org_id"), "org_id", org, "post_type", post, "effect_date", effective);
        cases.append(caseId, actor, "EFFECT", null, "SCHEDULED", "CLOSED", "EFFECT-" + caseId, null,
            integer(row, "expected_version") + 1, evidence);
        db.audit(actor, "EFFECT", "MOVE", movement.get("move_id"), evidence);
        exchange.outgoing("MOVEMENT", "movement-" + row.get("biz_id"), employee, actor, evidence);
        return true;
    }

    private int refreshAbroad() {
        return db.sql.update("""
            INSERT IGNORE INTO t_notice(notice_type,owner_id,dedup_key,biz_type,biz_id,org_id,message)
            SELECT 'ABROAD_OVERDUE',a.emp_id,CONCAT('ABROAD:',a.abroad_id,':',a.end_date),'ABROAD',a.abroad_id,
                   c.org_id,CONCAT('预计归国日 ',a.end_date,' 已达，请核验实际归国信息。')
            FROM t_abroad a JOIN t_case c ON c.biz_type='ABROAD' AND c.biz_id=a.abroad_id
            WHERE a.apply_status='OUT' AND a.end_date<=?
            """, db.today());
    }
}

@RestController
@RequestMapping("/api/v1")
class OperationsApi {
    private final Core db;
    private final Operations jobs;

    OperationsApi(Core db, Operations jobs) {
        this.db = db;
        this.jobs = jobs;
    }

    @PostMapping("/jobs/due")
    Map<String, Object> due(Authentication auth) {
        return jobs.run(auth.getName());
    }

    @GetMapping("/notices")
    Map<String, Object> notices(Authentication auth, @RequestParam(defaultValue = "1") int page,
                               @RequestParam(defaultValue = "20") int size) {
        var filter = db.access(auth.getName()).filter("n.owner_id", "n.org_id", "SELF","HR","COLLEG","DEPT","LEAD");
        String where = " FROM t_notice n JOIN t_employee e ON n.owner_id=e.emp_id WHERE " + filter.where();
        var items = db.rows("""
            SELECT n.notice_id,n.notice_type,n.owner_id,e.emp_name,n.status,n.biz_id,n.message,n.created_at,n.closed_at,n.resolution
            """ + where + " ORDER BY n.status='OPEN' DESC,n.notice_id DESC LIMIT ? OFFSET ?",
            filter.with(pageSize(size), pageOffset(page, size)));
        return db.map("items", items, "total", db.count("SELECT COUNT(*) " + where, filter.with()));
    }

    record Resolution(String opinion) {}

    @PostMapping("/notices/{id}/close")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    Map<String, Object> close(Authentication auth, @PathVariable long id, @RequestBody Resolution input) {
        var notice = db.one("SELECT owner_id,org_id,status,biz_type FROM t_notice WHERE notice_id=? FOR UPDATE", id);
        var access = db.access(auth.getName());
        access.need(string(notice, "owner_id"), string(notice, "org_id"),
            "ASSESS".equals(notice.get("biz_type")) ? new String[]{"HR"} : new String[]{"SELF","COLLEG","DEPT","HR"});
        state("OPEN".equals(notice.get("status")), "提醒已经处理。");
        String resolution = required(input.opinion(), 3, 500, "处理结论");
        db.sql.update("UPDATE t_notice SET status='CLOSED',closed_at=?,closed_by=?,resolution=? WHERE notice_id=?",
            db.now(), auth.getName(), resolution, id);
        db.audit(auth.getName(), "CLOSE_NOTICE", "NOTICE", id, null);
        return db.map("notice_id", id, "status", "CLOSED");
    }
}

