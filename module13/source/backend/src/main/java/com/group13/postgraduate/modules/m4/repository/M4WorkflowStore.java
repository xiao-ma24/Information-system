package com.group13.postgraduate.modules.m4.repository;

import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.common.auth.BusinessModule;
import com.group13.postgraduate.common.auth.CurrentUserService;
import com.group13.postgraduate.common.auth.ManagementScope;
import com.group13.postgraduate.common.auth.Role;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.sql.Timestamp;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
@Profile("auth-mysql & cloud-mysql")
public class M4WorkflowStore {
    public record Scope(String unitId, String batchId, String actorId) {
        public ManagementScope management() {
            return new ManagementScope(BusinessModule.M4, unitId, batchId);
        }
    }
    public enum Level { MASTER, DOCTOR }
    public enum Operation {
        CATALOG_VIEW, QUALIFICATION_RECEIVE, CATALOG_DRAFT, CATALOG_PRECHECK, CATALOG_APPROVE, CATALOG_PUBLISH,
        MASTER_VIEW, MASTER_RECEIVE, MASTER_REVIEW, MASTER_SCORE, DOCTOR_VIEW, DOCTOR_RECEIVE,
        DOCTOR_CONDITION_DRAFT, DOCTOR_CONDITION_CONFIRM, DOCTOR_REVIEW, DOCTOR_SCORE,
        RULE_DRAFT, RULE_APPROVE, PLAN_RECEIVE, NOMINATION_RUN, NOMINATION_PRECHECK, NOMINATION_REVIEW,
        NOMINATION_PUBLISH, NOMINATION_UPSTREAM, CONFIRMATION_RECEIVE,
        ENTRY_VIEW, ENTRY_RECEIVE, ENTRY_ARRIVE, ENTRY_PRELIMINARY, ONLINE_CODE_RECEIVE,
        HANDOFF_VIEW, HANDOFF_PREVIEW, HANDOFF_FREEZE, HANDOFF_FILE
    }

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final CurrentUserService users;

    public M4WorkflowStore(@Qualifier("businessJdbcTemplate") JdbcTemplate jdbc,
            @Qualifier("businessDataSource") DataSource dataSource, CurrentUserService users) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        this.users = users;
    }

    public Scope scope(String unitId, String batchId) {
        var user = users.current();
        if (user.role() != Role.ADMIN || unitId == null || batchId == null || unitId.isBlank() || batchId.isBlank()
                || !user.managementScopes().contains(new ManagementScope(BusinessModule.M4, unitId, batchId))) {
            throw ApiException.forbidden();
        }
        return new Scope(unitId, batchId, user.userId());
    }

    public Scope scope(String unitId, String batchId, Operation operation) {
        var scope = scope(unitId, batchId);
        requireOperation(scope, operation);
        return scope;
    }

    public List<String> operations(Scope scope) {
        return jdbc.queryForList("""
                SELECT operation_code FROM m4_operation_grant
                WHERE actor_id = ? AND unit_id = ? AND batch_code = ?
                ORDER BY operation_code
                """, String.class, scope.actorId(), scope.unitId(), scope.batchId());
    }

    public boolean hasOperation(Scope scope, Operation operation) {
        return one("""
                SELECT operation_code FROM m4_operation_grant
                WHERE actor_id = ? AND unit_id = ? AND batch_code = ? AND operation_code = ?
                """, scope.actorId(), scope.unitId(), scope.batchId(), operation.name()).isPresent();
    }

    public void requireOperation(Scope scope, Operation operation) {
        if (!hasOperation(scope, operation)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "M4_OPERATION_FORBIDDEN", "当前账号无此业务环节的办理权限");
        }
    }

    public static Operation levelView(Level level) {
        return level == Level.MASTER ? Operation.MASTER_VIEW : Operation.DOCTOR_VIEW;
    }

    public <T> T change(Scope scope, Supplier<T> work) {
        return transactions.execute(status -> {
            jdbc.update("""
                    INSERT INTO m4_scope_lock (unit_id, batch_code) VALUES (?, ?)
                    ON DUPLICATE KEY UPDATE unit_id = m4_scope_lock.unit_id
                    """, scope.unitId(), scope.batchId());
            jdbc.queryForObject("""
                    SELECT unit_id FROM m4_scope_lock WHERE unit_id = ? AND batch_code = ? FOR UPDATE
                    """, String.class, scope.unitId(), scope.batchId());
            return work.get();
        });
    }

    public List<Map<String, Object>> rows(String sql, Object... args) {
        return jdbc.queryForList(sql, args).stream().map(row -> {
            Map<String, Object> result = new TreeMap<>();
            row.forEach((key, value) -> result.put(key.toLowerCase(Locale.ROOT), value));
            return result;
        }).toList();
    }

    public Optional<Map<String, Object>> one(String sql, Object... args) {
        var rows = rows(sql, args);
        if (rows.size() > 1) {
            throw conflict("匹配到多条来源记录，请核对版本和业务标识");
        }
        return rows.stream().findFirst();
    }

    public Map<String, Object> required(String sql, Object... args) {
        return one(sql, args).orElseThrow(ApiException::notFound);
    }

    public int update(String sql, Object... args) {
        return jdbc.update(sql, args);
    }

    public long insert(String sql, Object... args) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                statement.setObject(i + 1, args[i]);
            }
            return statement;
        }, keys);
        var key = keys.getKey();
        if (key == null) {
            throw new IllegalStateException("数据库没有返回记录编号");
        }
        return key.longValue();
    }

    public long nextArtifactId() {
        return insert("INSERT INTO m4_artifact_id (artifact_id) VALUES (DEFAULT)");
    }

    public static long id(Map<String, Object> row, String key) {
        return ((Number) row.get(key)).longValue();
    }

    public static int number(Map<String, Object> row, String key) {
        return ((Number) row.get(key)).intValue();
    }

    public static String string(Map<String, Object> row, String key) {
        return (String) row.get(key);
    }

    public static LocalDateTime time(Map<String, Object> row, String key) {
        var value = row.get(key);
        return value instanceof Timestamp stamp ? stamp.toLocalDateTime() : (LocalDateTime) value;
    }

    public static String requiredText(String value, int limit, String label) {
        if (value == null || value.isBlank() || value.length() > limit || value.codePoints().anyMatch(Character::isISOControl)) {
            throw invalid(label + "不能为空，且须为 " + limit + " 字符以内的单行文字");
        }
        return value;
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, "M4_WORKFLOW_CONFLICT", message);
    }

    public static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "M4_INVALID_INPUT", message);
    }

}
