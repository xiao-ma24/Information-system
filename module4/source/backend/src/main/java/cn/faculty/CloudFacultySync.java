package cn.faculty;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static cn.faculty.Core.string;

@Component
@ConditionalOnProperty(name = "faculty.cloud.enabled", havingValue = "true")
class CloudFacultySync {
    private static final Logger LOG = LoggerFactory.getLogger(CloudFacultySync.class);
    private final Core db;
    private final CloudMasterRecords master;
    private final FinancePayroll finance;
    private final TransactionTemplate transaction;
    private final TransactionTemplate snapshotTransaction;
    private final ReentrantLock localLock = new ReentrantLock();
    private final String url;
    private final Properties credentials = new Properties();
    private volatile boolean ready;

    CloudFacultySync(Core db, CloudMasterRecords master, FinancePayroll finance, PlatformTransactionManager manager,
            @Value("${faculty.cloud.url:}") String url, @Value("${faculty.cloud.username:}") String username,
            @Value("${faculty.cloud.password:}") String password) {
        this.db = db;
        this.master = master;
        this.finance = finance;
        this.url = url;
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.snapshotTransaction = new TransactionTemplate(manager);
        this.snapshotTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        if (!url.startsWith("jdbc:mysql://") || username.isBlank() || password.isBlank()) {
            throw new IllegalArgumentException("Configure FACULTY_SOURCE_DB_URL, FACULTY_SOURCE_DB_USER and FACULTY_SOURCE_DB_PASSWORD");
        }
        credentials.setProperty("user", username);
        credentials.setProperty("password", password);
        credentials.setProperty("connectTimeout", "5000");
        credentials.setProperty("socketTimeout", "15000");
        credentials.setProperty("allowMultiQueries", "false");
        credentials.setProperty("allowLoadLocalInfile", "false");
    }

    @EventListener(ApplicationReadyEvent.class)
    void ready() {
        refresh();
        ready = true;
    }

    @Scheduled(initialDelayString = "${faculty.cloud.interval-ms:300000}",
               fixedDelayString = "${faculty.cloud.interval-ms:300000}")
    void scheduled() {
        if (ready) refresh();
    }

    boolean refresh() {
        if (!localLock.tryLock()) return false;
        try {
            return Boolean.TRUE.equals(transaction.execute(state -> synchronize()));
        } catch (RuntimeException failure) {
            warn("Faculty cloud synchronization", failure);
            return false;
        } finally {
            localLock.unlock();
        }
    }

    private boolean synchronize() {
        String schema = db.sql.queryForObject("SELECT DATABASE()", String.class);
        if (!"faculty_runtime".equals(schema)) {
            throw new IllegalStateException("Cloud synchronization requires the faculty_runtime database");
        }
        db.one("SELECT sync_id FROM t_cloud_sync WHERE sync_id=1 FOR UPDATE");
        var started = db.now();
        Map<String, Integer> totals;
        SourceSnapshot snapshot;
        try {
            snapshot = readCloud();
            totals = snapshotTransaction.execute(state -> applySnapshot(snapshot.faculty()));
        } catch (RuntimeException failure) {
            db.sql.update("UPDATE t_cloud_sync SET last_attempt=?,outcome='ERROR' WHERE sync_id=1", started);
            if (finance.enabled()) finance.recordFailure(started);
            warn("Faculty cloud synchronization", failure);
            return false;
        }
        if (finance.enabled()) applyPayroll(snapshot.payroll(), started);
        db.sql.update("UPDATE t_cloud_sync SET last_attempt=?,last_success=?,outcome='OK',counts=? WHERE sync_id=1",
            started, db.now(), db.encode(totals));
        LOG.info("Faculty cloud synchronization completed. Counts {}", totals);
        return true;
    }

    private void applyPayroll(List<FinancePayroll.Payment> payroll, LocalDateTime started) {
        if (payroll == null) {
            finance.recordFailure(started);
            return;
        }
        try {
            snapshotTransaction.executeWithoutResult(state -> finance.replace(payroll, started));
        } catch (RuntimeException failure) {
            finance.recordFailure(started);
            warn("Finance payroll synchronization", failure);
        }
    }

    private Map<String, Integer> applySnapshot(Map<CloudFacultyTable, Map<String, RemoteRow>> source) {
        var rows = withPrevious(source);
        master.applyOrganizations(rows.get(CloudFacultyTable.ORG));
        rows.get(CloudFacultyTable.EMPLOYEE).forEach(master::applyEmployee);
        rows.get(CloudFacultyTable.USER).forEach(master::applyUser);
        var orgByEmployee = new HashMap<String, String>();
        db.rows("SELECT emp_id,org_id FROM t_employee").forEach(row ->
            orgByEmployee.put(string(row, "emp_id"), string(row, "org_id")));
        var workflows = workflowScopes();
        var totals = new LinkedHashMap<String, Integer>();
        rows.forEach((table, records) -> {
            saveRows(table, records, orgByEmployee, workflows.getOrDefault(table, Map.of()));
            totals.put(table.name, records.size());
        });
        return totals;
    }

    private void warn(String operation, Throwable failure) {
        Throwable cause = failure;
        while (cause.getCause() != null) cause = cause.getCause();
        // Driver and SQL error messages may contain connection details or row values.
        LOG.warn("{} failed [{}]", operation, cause.getClass().getSimpleName());
    }

    private SourceSnapshot readCloud() {
        try (var connection = DriverManager.getConnection(url, credentials)) {
            connection.setReadOnly(true);
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            try (var statement = connection.createStatement()) {
                statement.setQueryTimeout(15);
                try (var database = statement.executeQuery("SELECT DATABASE()")) {
                    if (!database.next() || !"faculty_mgmt".equals(database.getString(1))) {
                        throw new IllegalStateException("Cloud synchronization source must be faculty_mgmt");
                    }
                }
                statement.execute("START TRANSACTION WITH CONSISTENT SNAPSHOT, READ ONLY");
                var snapshot = new EnumMap<CloudFacultyTable, Map<String, RemoteRow>>(CloudFacultyTable.class);
                for (var table : CloudFacultyTable.values()) snapshot.put(table, readTable(statement, table));
                List<FinancePayroll.Payment> payroll = null;
                if (finance.enabled()) {
                    try {
                        payroll = finance.read(connection);
                    } catch (SQLException failure) {
                        warn("Finance payroll read", failure);
                    }
                }
                // Closing the read-only connection ends the snapshot even if the last query timed out.
                return new SourceSnapshot(snapshot, payroll);
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Could not read the faculty cloud snapshot", failure);
        }
    }

    private Map<String, RemoteRow> readTable(java.sql.Statement sql, CloudFacultyTable table) throws SQLException {
        var rows = new LinkedHashMap<String, RemoteRow>();
        var columns = table.sourceColumns(finance.enabled());
        try (var records = sql.executeQuery(table.readSql(columns))) {
            while (records.next()) {
                var fields = new LinkedHashMap<String, Object>();
                for (var column : columns) fields.put(column, records.getString(column));
                String key = string(fields, table.key);
                if (key == null || key.length() > 40 || rows.containsKey(key)) {
                    throw new IllegalStateException("Invalid primary key in " + table.name);
                }
                String identity = table == CloudFacultyTable.EMPLOYEE ? records.getString("id_card") : null;
                rows.put(key, new RemoteRow(fields, identity));
            }
        }
        return rows;
    }

    private Map<CloudFacultyTable, Map<String, CloudMasterRecords.ImportRow>> withPrevious(
            Map<CloudFacultyTable, Map<String, RemoteRow>> source) {
        var old = new HashMap<String, Map<String, Map<String, Object>>>();
        for (var rows : db.rows("SELECT source_table,source_key,emp_id,org_id,payload,CAST(present AS SIGNED) AS present,issues FROM t_cloud_record")) {
            old.computeIfAbsent(string(rows, "source_table"), ignored -> new HashMap<>())
                .put(string(rows, "source_key"), rows);
        }
        var result = new EnumMap<CloudFacultyTable, Map<String, CloudMasterRecords.ImportRow>>(CloudFacultyTable.class);
        source.forEach((table, records) -> {
            var previous = old.getOrDefault(table.name, Map.of());
            var next = new LinkedHashMap<String, CloudMasterRecords.ImportRow>();
            records.forEach((id, record) -> {
                var saved = previous.get(id);
                var priorFields = saved == null ? null : db.object(saved.get("payload"));
                var priorIssues = new ArrayList<String>();
                if (saved != null) db.decode(saved.get("issues")).forEach(node -> priorIssues.add(node.asText()));
                next.put(id, new CloudMasterRecords.ImportRow(record.fields(), priorFields, priorIssues, record.identity(), saved));
            });
            result.put(table, next);
        });
        return result;
    }

    private void saveRows(CloudFacultyTable table, Map<String, CloudMasterRecords.ImportRow> records,
                          Map<String, String> orgByEmployee, Map<String, WorkflowScope> workflows) {
        var removed = new ArrayList<Object[]>();
        for (var oldKey : db.sql.queryForList(
                "SELECT source_key FROM t_cloud_record WHERE source_table=? AND present=TRUE", String.class, table.name)) {
            if (!records.containsKey(oldKey)) removed.add(new Object[]{ table.name, oldKey });
        }
        if (!removed.isEmpty()) {
            db.sql.batchUpdate("""
                UPDATE t_cloud_record SET present=FALSE,issues=JSON_ARRAY('云端已删除，本地记录保留供核对')
                WHERE source_table=? AND source_key=?
                """, removed);
        }
        var copies = new ArrayList<Object[]>();
        records.forEach((id, row) -> {
            if (id.isBlank() && row.issues.isEmpty()) row.issues.add("云端记录缺少有效编号");
            String employee = table.owner(row.source);
            String org = table == CloudFacultyTable.ORG ? id : orgByEmployee.get(employee);
            var workflow = workflows.get(id);
            if (workflow != null) {
                if (workflow.employee.equals(employee)) {
                    org = workflow.org;
                } else {
                    row.issues.add("云端工号与本地办理记录不同");
                    employee = null;
                    org = null;
                }
            }
            var prior = row.priorRecord;
            if (prior != null && ((Number) prior.get("present")).intValue() == 1 && row.source.equals(row.previous)
                    && row.issues.equals(row.previousIssues) && Objects.equals(employee, prior.get("emp_id"))
                    && Objects.equals(org, prior.get("org_id"))) return;
            copies.add(new Object[]{ table.name, id, employee, org, db.encode(row.source), db.encode(row.issues) });
        });
        if (!copies.isEmpty()) {
            db.sql.batchUpdate("""
                INSERT INTO t_cloud_record(source_table,source_key,emp_id,org_id,payload,present,issues)
                VALUES (?,?,?,?,?,TRUE,?) AS current_row
                ON DUPLICATE KEY UPDATE emp_id=current_row.emp_id,org_id=current_row.org_id,
                    payload=current_row.payload,present=TRUE,issues=current_row.issues
                """, copies);
        }
    }

    private Map<CloudFacultyTable, Map<String, WorkflowScope>> workflowScopes() {
        var scopes = new EnumMap<CloudFacultyTable, Map<String, WorkflowScope>>(CloudFacultyTable.class);
        for (var row : db.rows("""
                SELECT biz_type,biz_id,emp_id,org_id FROM t_case
                WHERE biz_type IN ('LEAVE','TRAINING','ABROAD','ASSESS','JOIN','MOVE')
                """)) {
            var table = switch (string(row, "biz_type")) {
                case "LEAVE" -> CloudFacultyTable.LEAVE;
                case "TRAINING" -> CloudFacultyTable.TRAINING;
                case "ABROAD" -> CloudFacultyTable.ABROAD;
                case "ASSESS" -> CloudFacultyTable.ASSESSMENT;
                case "JOIN", "MOVE" -> CloudFacultyTable.MOVEMENT;
                default -> throw new IllegalStateException("Unexpected case type");
            };
            scopes.computeIfAbsent(table, ignored -> new HashMap<>()).put(string(row, "biz_id"),
                new WorkflowScope(string(row, "emp_id"), string(row, "org_id")));
        }
        return scopes;
    }

    private record WorkflowScope(String employee, String org) {}
    private record RemoteRow(Map<String, Object> fields, String identity) {}
    private record SourceSnapshot(Map<CloudFacultyTable, Map<String, RemoteRow>> faculty,
                                  List<FinancePayroll.Payment> payroll) {}
}
