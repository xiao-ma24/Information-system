package cn.faculty;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.transaction.annotation.Transactional;

import static cn.faculty.Core.*;

@RestController
@RequestMapping("/api/v1/cloud")
class CloudFacultyApi {
    private static final String[] STAFF = {"SELF", "HR", "COLLEG", "DEPT", "LEAD"};
    private final Core db;
    private final ObjectProvider<CloudFacultySync> sync;
    private final FinancePayroll finance;

    CloudFacultyApi(Core db, ObjectProvider<CloudFacultySync> sync, FinancePayroll finance) {
        this.db = db;
        this.sync = sync;
        this.finance = finance;
    }

    @GetMapping
    Map<String, Object> status(Authentication auth) {
        if (sync.getIfAvailable() == null) return Map.of("enabled", false);
        var state = db.one("SELECT last_attempt,last_success,outcome,counts FROM t_cloud_sync WHERE sync_id=1");
        var access = db.access(auth.getName());
        boolean manager = access.can(null, null, "HR");
        var tables = Arrays.stream(CloudFacultyTable.values())
            .filter(table -> table != CloudFacultyTable.USER || manager)
            .map(table -> db.map("value", table.name, "label", table.label, "columns", table.displayColumns(finance.enabled())))
            .toList();
        state.put("enabled", true);
        state.put("may_sync", manager);
        state.put("tables", tables);
        if (manager) {
            state.put("counts", db.decode(state.get("counts")));
            if (finance.enabled()) {
                state.put("finance_payroll", db.one("""
                    SELECT last_attempt,last_success,outcome FROM t_cloud_sync WHERE sync_id=?
                    """, FinancePayroll.SYNC_ID));
            }
        } else {
            state.remove("counts");
        }
        return state;
    }

    @PostMapping("/sync")
    Map<String, Object> sync(Authentication auth) {
        db.access(auth.getName()).need(null, null, "HR");
        var job = sync.getIfAvailable();
        if (job == null) throw Problem.missing();
        if (!job.refresh()) {
            throw Problem.conflict("本次同步未完成。请查看最近同步状态后重试。");
        }
        return status(auth);
    }

    @GetMapping("/records")
    @Transactional(readOnly = true)
    Map<String, Object> records(Authentication auth, @RequestParam String table,
            @RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(defaultValue = "false") boolean issues) {
        if (sync.getIfAvailable() == null) throw Problem.missing();
        var type = CloudFacultyTable.named(table);
        var access = db.access(auth.getName());
        boolean manager = access.can(null, null, "HR");
        if ((type == CloudFacultyTable.USER || issues) && !manager) throw Problem.forbidden();
        var scope = switch (type) {
            case ORG, USER -> new Filter("1=1", List.of());
            case ASSESSMENT -> access.filter("r.emp_id", "r.org_id", "SELF", "HR", "COLLEG", "LEAD");
            default -> access.filter("r.emp_id", "r.org_id", STAFF);
        };
        if (!manager && type != CloudFacultyTable.ORG) scope = scope.and(new Filter("r.emp_id IS NOT NULL", List.of()));
        var query = q.strip();
        require(query.length() <= 40, "查询条件最多40个字符。");
        boolean includePayroll = type == CloudFacultyTable.EMPLOYEE && finance.enabled();
        String join = includePayroll ? " LEFT JOIN v_employee_salary p ON p.emp_id=r.emp_id AND r.present=TRUE" : "";
        String conditions = """
             WHERE r.source_table=? AND (?='' OR LOCATE(?,r.source_key)>0 OR LOCATE(?,r.emp_id)>0)
            """ + (issues ? " AND JSON_LENGTH(r.issues)>0" : " AND r.present=TRUE")
            + " AND (" + scope.where() + ")";
        var parameters = new Filter("1=1", List.of(type.name, query, query, query)).and(scope);
        String fields = "SELECT r.source_key,r.emp_id,r.org_id,r.payload,r.present,r.issues"
            + (includePayroll ? ",p.salary AS finance_salary,p.salary_period AS finance_period,p.org_id AS finance_org" : "");
        var rows = db.rows(fields + " FROM t_cloud_record r" + join + conditions + " ORDER BY r.source_key LIMIT ? OFFSET ?",
            parameters.with(pageSize(size), pageOffset(page, size)));
        for (var row : rows) {
            var payload = db.object(row.get("payload"));
            if (type == CloudFacultyTable.EMPLOYEE) {
                addPrivateEmployeeFields(access, row, payload, includePayroll);
            }
            row.put("payload", payload);
            if (manager) row.put("issues", db.decode(row.get("issues")));
            else row.remove("issues");
        }
        return db.map("items", rows, "total", db.count("SELECT COUNT(*) FROM t_cloud_record r" + conditions, parameters.with()),
            "page", page, "size", size, "columns", type.displayColumns(finance.enabled()));
    }

    private void addPrivateEmployeeFields(Access access, Map<String, Object> row, Map<String, Object> payload,
                                          boolean includePayroll) {
        String employee = string(row, "emp_id");
        String org = string(row, "org_id");
        boolean own = access.actor().equals(employee);
        if (!own && !access.can(employee, org, "HR")) {
            payload.remove("phone");
            payload.remove("salary");
        }
        if (includePayroll) {
            var amount = row.remove("finance_salary");
            var period = row.remove("finance_period");
            String payrollOrg = (String) row.remove("finance_org");
            // A personnel move can change access before the cloud roster is refreshed.
            payload.remove("salary");
            if (own || access.can(employee, payrollOrg, "HR")) {
                payload.put("salary", amount);
                payload.put("salary_period", period);
            }
        }
    }
}
