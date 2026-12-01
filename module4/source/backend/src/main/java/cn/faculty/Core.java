package cn.faculty;

import static java.util.Collections.nCopies;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class Core {
    final JdbcTemplate sql;
    final ObjectMapper json;
    final Clock clock;

    Core(JdbcTemplate sql, ObjectMapper json, Clock clock) {
        this.sql = sql;
        this.json = json;
        this.clock = clock;
    }

    List<Map<String, Object>> rows(String query, Object... args) {
        var records = sql.queryForList(query, args);
        for (var record : records) {
            record.replaceAll((key, value) -> switch (value) {
                case java.sql.Date date -> date.toLocalDate();
                case java.sql.Timestamp timestamp -> timestamp.toLocalDateTime();
                case null, default -> value;
            });
        }
        return records;
    }

    Map<String, Object> one(String query, Object... args) {
        var records = rows(query, args);
        if (records.isEmpty()) throw Problem.missing();
        return records.getFirst();
    }

    int count(String query, Object... args) {
        return Objects.requireNonNull(sql.queryForObject(query, Integer.class, args));
    }

    long insert(String query, Object... args) {
        var generated = new org.springframework.jdbc.support.GeneratedKeyHolder();
        sql.update(connection -> {
            var statement = connection.prepareStatement(query, java.sql.Statement.RETURN_GENERATED_KEYS);
            for (int index = 0; index < args.length; index++) {
                statement.setObject(index + 1, args[index]);
            }
            return statement;
        }, generated);
        return Objects.requireNonNull(generated.getKey()).longValue();
    }

    LocalDate today() {
        return LocalDate.now(clock);
    }

    LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    Map<String, Object> map(Object... values) {
        var result = new LinkedHashMap<String, Object>();
        for (int index = 0; index < values.length; index += 2) {
            result.put((String) values[index], values[index + 1]);
        }
        return result;
    }

    String encode(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not encode internal record", e);
        }
    }

    JsonNode decode(Object value) {
        try {
            return json.readTree(value.toString());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not decode stored record", e);
        }
    }

    Map<String, Object> object(Object value) {
        return json.convertValue(decode(value), new TypeReference<LinkedHashMap<String, Object>>() {});
    }

    String hash(String value) {
        return hash(value.getBytes(StandardCharsets.UTF_8));
    }

    String hash(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    void audit(String actor, String action, String type, Object id, Object details) {
        sql.update("""
            INSERT INTO t_audit(actor_id,action,object_type,object_id,result,details)
            VALUES (?,?,?,?,'OK',?)
            """, actor, action, type, id.toString(), details == null ? null : encode(details));
    }

    Map<String, Object> employee(String id, boolean lock) {
        return one("SELECT emp_id,org_id,emp_status,post_type,teacher_type FROM t_employee WHERE emp_id=?"
            + (lock ? " FOR UPDATE" : ""), id);
    }

    Map<String, Object> rule(String type, LocalDate date) {
        var rules = rows("""
            SELECT rule_id,rule_type,version_no,payload,is_demo FROM t_rule
            WHERE rule_type=? AND effective_from<=?
            ORDER BY effective_from DESC, rule_id DESC LIMIT 1
            """, type, date);
        if (rules.isEmpty()) throw Problem.conflict("该业务日期尚无已发布规则。");
        return rules.getFirst();
    }

    Map<String, Object> rule(long id) {
        return one("SELECT rule_id,rule_type,version_no,payload,is_demo FROM t_rule WHERE rule_id=?", id);
    }

    void code(String dictionary, String value) {
        if (value == null || count("""
            SELECT COUNT(*) FROM t_dict WHERE dict_type=? AND code=? AND enabled=TRUE
            AND (valid_from IS NULL OR valid_from<=?) AND (valid_to IS NULL OR valid_to>=?)
            """, dictionary, value, today(), today()) == 0) {
            throw Problem.invalid("请选择有效的业务类别。");
        }
    }

    String sequence(String prefix, String period, int width) {
        sql.update("""
            INSERT INTO t_code_seq(prefix,period,last_seq) VALUES (?,?,1)
            ON DUPLICATE KEY UPDATE last_seq=last_seq+1
            """, prefix, period);
        long number = number(one("SELECT last_seq FROM t_code_seq WHERE prefix=? AND period=?", prefix, period), "last_seq");
        if (Long.toString(number).length() > width) throw Problem.conflict("流水号已用尽。");
        return String.format(Locale.ROOT, "%0" + width + "d", number);
    }

    String daily(String prefix, int width) {
        String period = today().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE);
        return prefix + period + sequence(prefix, period, width);
    }

    String employeeId(LocalDate entryDate) {
        return "E" + entryDate.getYear() + sequence("E", "ALL", 5);
    }

    String assessmentFamily(String postType) {
        return string(one("SELECT assessment_family FROM t_dict WHERE dict_type='POST' AND code=?", postType),
            "assessment_family");
    }

    Access access(String actor) {
        var grants = rows("""
            SELECT role_code,scope_mode,org_scope FROM t_user_scope
            WHERE user_id=? AND valid_from<=? AND (valid_to IS NULL OR valid_to>?)
            """, actor, now(), now());
        var byParent = new LinkedHashMap<String, List<String>>();
        for (var organization : rows("SELECT org_id,parent_id FROM t_org")) {
            byParent.computeIfAbsent(string(organization, "parent_id"), ignored -> new ArrayList<>())
                .add(string(organization, "org_id"));
        }
        var scopes = new ArrayList<Scope>();
        for (var grant : grants) {
            String root = string(grant, "org_scope");
            String mode = string(grant, "scope_mode");
            Set<String> units = new HashSet<>();
            if (root != null) {
                units.add(root);
                if (mode.equals("TREE")) {
                    var queue = new java.util.ArrayDeque<String>();
                    queue.add(root);
                    while (!queue.isEmpty()) {
                        for (String child : byParent.getOrDefault(queue.remove(), List.of())) {
                            if (units.add(child)) queue.add(child);
                        }
                    }
                }
            }
            scopes.add(new Scope(string(grant, "role_code"), mode, units));
        }
        return new Access(actor, scopes);
    }

    static String string(Map<String, ?> record, String key) {
        Object value = record.get(key);
        return value == null ? null : value.toString();
    }

    static long number(Map<String, ?> record, String key) {
        return ((Number) record.get(key)).longValue();
    }

    static int integer(Map<String, ?> record, String key) {
        return Math.toIntExact(number(record, key));
    }

    static String required(String value, int min, int max, String label) {
        String text = value == null ? "" : value.strip();
        int characters = text.codePointCount(0, text.length());
        if (characters < min || characters > max) throw Problem.invalid(label + "需填写 " + min + "–" + max + " 个字符。");
        return text;
    }

    static String optional(String value, int max, String label) {
        return value == null || value.isBlank() ? null : required(value, 1, max, label);
    }

    static void require(boolean condition, String message) {
        if (!condition) throw Problem.invalid(message);
    }

    static void state(boolean condition, String message) {
        if (!condition) throw Problem.conflict(message);
    }

    static BigDecimal decimal(Object value, String label) {
        try {
            if (value == null) throw new NumberFormatException();
            return new BigDecimal(value.toString());
        } catch (NumberFormatException e) {
            throw Problem.invalid(label + "必须为有效数字。");
        }
    }

    static int pageSize(int size) {
        require(size >= 1 && size <= 100, "每页条数须在 1–100 之间。");
        return size;
    }

    static int pageOffset(int page, int size) {
        require(page >= 1 && page <= 100000, "页码超出范围。");
        return (page - 1) * pageSize(size);
    }

    private record Scope(String role, String mode, Set<String> orgs) {}

    record Filter(String where, List<Object> args) {
        Filter and(Filter other) {
            var combined = new ArrayList<>(args);
            combined.addAll(other.args());
            return new Filter("(" + where + ") AND (" + other.where() + ")", combined);
        }

        static Filter any(List<Filter> filters) {
            var conditions = new ArrayList<String>();
            var arguments = new ArrayList<Object>();
            for (var filter : filters) {
                conditions.add("(" + filter.where() + ")");
                arguments.addAll(filter.args());
            }
            return new Filter(String.join(" OR ", conditions), arguments);
        }

        Object[] with(Object... extras) {
            var all = new ArrayList<>(args);
            all.addAll(Arrays.asList(extras));
            return all.toArray();
        }
    }

    record Access(String actor, List<Scope> grants) {
        Set<String> roles() {
            var result = new java.util.TreeSet<String>();
            for (Scope scope : grants) result.add(scope.role());
            return result;
        }

        boolean any(String... roles) {
            return grants.stream().anyMatch(scope -> Arrays.asList(roles).contains(scope.role()));
        }

        boolean can(String empId, String orgId, String... roles) {
            var requested = Arrays.asList(roles);
            return grants.stream().anyMatch(scope -> (requested.isEmpty() || requested.contains(scope.role()))
                && (scope.mode().equals("ALL") || (scope.mode().equals("SELF") && actor.equals(empId))
                    || scope.orgs().contains(orgId)));
        }

        void need(String empId, String orgId, String... roles) {
            if (!can(empId, orgId, roles)) throw Problem.forbidden();
        }

        Filter filter(String employeeColumn, String organizationColumn, String... roles) {
            var requested = Arrays.asList(roles);
            var units = new java.util.TreeSet<String>();
            boolean self = false;
            for (Scope scope : grants) {
                if (!requested.isEmpty() && !requested.contains(scope.role())) continue;
                if (scope.mode().equals("ALL")) return new Filter("1=1", List.of());
                if (scope.mode().equals("SELF") && employeeColumn != null) self = true;
                units.addAll(scope.orgs());
            }
            var clauses = new ArrayList<String>();
            var bound = new ArrayList<>();
            if (self) {
                clauses.add(employeeColumn + "=?");
                bound.add(actor);
            }
            if (!units.isEmpty()) {
                clauses.add(organizationColumn + " IN (" + String.join(",", nCopies(units.size(), "?")) + ")");
                bound.addAll(units);
            }
            return new Filter(clauses.isEmpty() ? "1=0" : "(" + String.join(" OR ", clauses) + ")", bound);
        }
    }
}

