package cn.faculty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Component;

import static cn.faculty.Core.string;

@Component
class CloudMasterRecords {
    private static final Set<String> STAFF_STATUS = Set.of("01", "04", "05");
    private static final Set<String> LOGIN_STATUS = Set.of("00", "01", "02");
    private final Core db;
    private final Identity identity;

    CloudMasterRecords(Core db, Identity identity) {
        this.db = db;
        this.identity = identity;
    }

    void applyOrganizations(Map<String, ImportRow> rows) {
        Set<String> known = new HashSet<>(db.sql.queryForList("SELECT org_id FROM t_org", String.class));
        var pending = new LinkedHashMap<>(rows);
        boolean advanced;
        do {
            advanced = false;
            var iterator = pending.entrySet().iterator();
            while (iterator.hasNext()) {
                var entry = iterator.next();
                var parent = string(entry.getValue().source, "parent_id");
                if (parent != null && !known.contains(parent)) continue;
                applyOrganization(entry.getKey(), entry.getValue());
                if (entry.getValue().issues.isEmpty() || known.contains(entry.getKey())) known.add(entry.getKey());
                iterator.remove();
                advanced = true;
            }
        } while (advanced && !pending.isEmpty());
        pending.values().forEach(row -> row.issues.add("上级机构尚未同步"));
    }

    private void applyOrganization(String id, ImportRow row) {
        String name = string(row.source, "org_name");
        if (!id.matches("[A-Za-z0-9]{1,6}") || name == null || name.isBlank()) {
            row.issues.add("机构编号或名称无效");
            return;
        }
        var rows = db.rows("""
            SELECT org_name,parent_id,leader FROM t_org WHERE org_id=? FOR UPDATE
            """, id);
        String parent = string(row.source, "parent_id");
        if (rows.isEmpty()) {
            if (cycle(id, parent)) {
                row.issues.add("上级机构关系会形成循环");
                return;
            }
            db.sql.update("INSERT INTO t_org(org_id,org_name,parent_id,leader) VALUES (?,?,?,?)",
                id, name, parent, row.source.get("leader"));
            return;
        }
        var changes = changes(CloudFacultyTable.ORG, row, rows.getFirst());
        if (changes.containsKey("parent_id") && cycle(id, parent)) {
            changes.remove("parent_id");
            row.issues.add("parent_id 会形成循环");
        }
        update(CloudFacultyTable.ORG, id, changes);
    }

    private boolean cycle(String id, String parent) {
        var seen = new HashSet<String>();
        for (var ancestor = parent; ancestor != null; ) {
            if (ancestor.equals(id) || !seen.add(ancestor)) return true;
            ancestor = db.sql.queryForObject("SELECT parent_id FROM t_org WHERE org_id=?", String.class, ancestor);
        }
        return false;
    }

    void applyEmployee(String id, ImportRow row) {
        String post = string(row.source, "post_type");
        String status = string(row.source, "emp_status");
        String org = string(row.source, "org_id");
        String name = string(row.source, "emp_name");
        if (!id.matches("E[0-9]{9}") || name == null || name.isBlank() || post == null || !post.matches("[0-9]{2}")
                || status == null || !STAFF_STATUS.contains(status)
                || (row.source.get("salary") != null && new BigDecimal(string(row.source, "salary")).signum() < 0)
                || !validDate(string(row.source, "work_date"))
                || db.count("SELECT COUNT(*) FROM t_org WHERE org_id=?", org) == 0) {
            row.issues.add("工号、姓名、机构、岗位、在职状态、参加工作日期或工资需要核对");
            return;
        }
        var rows = db.rows("""
            SELECT emp_name,org_id,post_type,post_level,title_code,edu_level,work_date,emp_status,phone,salary,teacher_type,id_lookup
            FROM t_employee WHERE emp_id=? FOR UPDATE
            """, id);
        var dictionary = db.rows("""
            SELECT assessment_family FROM t_dict WHERE dict_type='POST' AND code=?
            """, post);
        if (dictionary.isEmpty()) {
            db.sql.update("""
                INSERT INTO t_dict(dict_type,code,name,sort_order)
                VALUES ('POST',?,?,?) ON DUPLICATE KEY UPDATE code=code
                """, post, "岗位代码 " + post + "（待核对）", Integer.parseInt(post));
        }
        String family = dictionary.isEmpty() ? null : string(dictionary.getFirst(), "assessment_family");
        if (family == null) row.issues.add("岗位代码 " + post + " 的名称及考核类别待核对");
        if (rows.isEmpty()) {
            addEmployee(id, row);
            return;
        }
        var current = rows.getFirst();
        var changes = changes(CloudFacultyTable.EMPLOYEE, row, current);
        // The supplied legacy identity is kept encrypted and can be compared without revealing its value.
        var token = row.identityToken;
        var currentLookup = string(current, "id_lookup");
        if (token != null && !token.isBlank()) {
            var lookup = identity.lookup(token);
            if (!lookup.equals(currentLookup)) {
                row.issues.add("身份核验号变更需人工核对");
            }
        }
        if (changes.containsKey("post_type") && !"TEACHER".equals(family)) changes.put("teacher_type", null);
        update(CloudFacultyTable.EMPLOYEE, id, changes);
        // A changed post or institution does not grant a cloud role locally. Expire stale unit grants.
        if (changes.containsKey("org_id") || changes.containsKey("emp_status")) {
            db.sql.update("""
                UPDATE t_user_scope SET valid_to=GREATEST(valid_from,?)
                WHERE user_id=? AND role_code<>'SELF' AND (valid_to IS NULL OR valid_to>?)
                AND (? OR scope_mode IN ('ORG','TREE'))
                """, db.now(), id, db.now(), changes.containsKey("emp_status"));
            db.sql.update("""
                UPDATE t_user SET user_status=IF(?='04','02',user_status),lock_version=lock_version+1 WHERE user_id=?
                """, changes.get("emp_status"), id);
        }
    }

    private boolean validDate(String value) {
        if (value == null) return false;
        try {
            return LocalDate.parse(value).getYear() >= 1000;
        } catch (DateTimeParseException invalid) {
            return false;
        }
    }

    private void addEmployee(String id, ImportRow row) {
        String token = row.identityToken;
        if (token == null || token.isBlank() || token.length() > 64) {
            row.issues.add("新档案的身份核验号需要核对");
            return;
        }
        String lookup = identity.lookup(token);
        if (db.count("SELECT COUNT(*) FROM t_employee WHERE id_lookup=?", lookup) != 0) {
            row.issues.add("身份核验号已关联其他本地工号");
            return;
        }
        var r = row.source;
        db.sql.update("""
            INSERT INTO t_employee(emp_id,emp_name,id_card,org_id,post_type,post_level,title_code,edu_level,
                work_date,emp_status,phone,salary,id_lookup) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
            """, id, r.get("emp_name"), identity.seal(token), r.get("org_id"), r.get("post_type"), r.get("post_level"),
            r.get("title_code"), r.get("edu_level"), r.get("work_date"), r.get("emp_status"), r.get("phone"), r.get("salary"), lookup);
        long sequence = Long.parseLong(id.substring(id.length()-5));
        db.sql.update("""
            INSERT INTO t_code_seq(prefix,period,last_seq) VALUES ('E','ALL',?)
            ON DUPLICATE KEY UPDATE last_seq=GREATEST(last_seq,?)
            """, sequence, sequence);
    }

    void applyUser(String id, ImportRow row) {
        String status = string(row.source, "user_status");
        if (!id.matches("E[0-9]{9}") || status == null || !LOGIN_STATUS.contains(status)
                || db.count("SELECT COUNT(*) FROM t_employee WHERE emp_id=?", id) == 0) {
            row.issues.add("账号状态或关联工号需要核对");
            return;
        }
        var rows = db.rows("SELECT user_status,role_code FROM t_user WHERE user_id=? FOR UPDATE", id);
        if (rows.isEmpty()) {
            db.sql.update("INSERT INTO t_user(user_id,login_name,role_code,user_status) VALUES (?,?,'EMP','02')", id, id);
            db.sql.update("INSERT INTO t_user_scope(user_id,role_code,scope_mode) VALUES (?,'SELF','SELF')", id);
            row.issues.add("新账号需在师资系统开通，云端角色仅供核对");
            return;
        }
        // Cloud status can revoke access. It never enables a local account or grants a role.
        var current = rows.getFirst();
        String currentStatus = string(current, "user_status");
        if (!"00".equals(status) && !"02".equals(currentStatus) && !status.equals(currentStatus)) {
            db.sql.update("UPDATE t_user SET user_status=?,lock_version=lock_version+1 WHERE user_id=?", status, id);
        }
        if ("00".equals(status) && !"00".equals(currentStatus)) row.issues.add("账号需在师资系统开通或恢复");
        if (!Objects.equals(row.source.get("role_code"), current.get("role_code"))) row.issues.add("云端角色与本地授权不同");
        if (!id.equals(row.source.get("login_name"))) row.issues.add("云端登录名与工号不同");
    }

    private Map<String, Object> changes(CloudFacultyTable table, ImportRow row, Map<String, Object> current) {
        var changes = new LinkedHashMap<String, Object>();
        for (String column : row.source.keySet()) {
            if (column.equals(table.key)) continue;
            String remote = string(row.source, column);
            String local = string(current, column);
            if (Objects.equals(remote, local)) continue;
            if (row.previous == null) {
                row.issues.add(column);
                continue;
            }
            String baseline = string(row.previous, column);
            if (Objects.equals(remote, baseline) && !row.previousIssues.contains(column)) continue;
            if (Objects.equals(local, baseline) && !row.previousIssues.contains(column)) {
                changes.put(column, remote);
            } else {
                row.issues.add(column);
            }
        }
        return changes;
    }

    private void update(CloudFacultyTable table, String id, Map<String, Object> changes) {
        if (changes.isEmpty()) return;
        var fields = new ArrayList<String>();
        var args = new ArrayList<>();
        changes.forEach((name, value) -> { fields.add(name + "=?"); args.add(value); });
        args.add(id);
        db.sql.update("UPDATE " + table.name + " SET " + String.join(",", fields)
            + ",lock_version=lock_version+1 WHERE " + table.key + "=?", args.toArray());
    }

    static final class ImportRow {
        final Map<String, Object> source;
        final Map<String, Object> previous;
        final List<String> previousIssues;
        final String identityToken;
        final Map<String, Object> priorRecord;
        final List<String> issues = new ArrayList<>();

        ImportRow(Map<String, Object> source, Map<String, Object> previous, List<String> previousIssues,
                  String identityToken, Map<String, Object> priorRecord) {
            this.source = source;
            this.previous = previous;
            this.previousIssues = previousIssues;
            this.identityToken = identityToken;
            this.priorRecord = priorRecord;
        }
    }
}
