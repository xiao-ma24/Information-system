package cn.faculty;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(-1)
@ConditionalOnProperty(name = "faculty.verify-schema", havingValue = "true")
class DatabaseReadiness implements ApplicationRunner {
    private static final Set<String> REQUIRED_TABLES = Set.of(
        "t_org", "t_employee", "t_user", "t_user_scope", "t_dict", "t_rule", "t_code_seq",
        "t_case", "t_case_action", "t_attachment", "t_snapshot", "t_assess_batch", "t_leave",
        "t_training", "t_abroad", "t_assess_result", "t_trace", "t_result_history", "t_movement",
        "t_exchange", "t_notice", "t_audit", "t_job_run", "t_training_plan", "t_training_roster",
        "t_appointment", "t_assess_quota");

    private final JdbcTemplate jdbc;
    private final String expectedSchema;
    private final boolean cloudEnabled;
    private final FinancePayroll finance;

    DatabaseReadiness(JdbcTemplate jdbc, @Value("${faculty.expected-schema:}") String expectedSchema,
                      @Value("${faculty.cloud.enabled:false}") boolean cloudEnabled, FinancePayroll finance) {
        this.jdbc = jdbc;
        this.expectedSchema = expectedSchema;
        this.cloudEnabled = cloudEnabled;
        this.finance = finance;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!expectedSchema.isBlank()) {
            String database = jdbc.queryForObject("SELECT DATABASE()", String.class);
            if (!expectedSchema.equals(database)) {
                throw new IllegalStateException("Expected faculty runtime schema " + expectedSchema
                    + " but connected to " + database + ". Check FACULTY_RUNTIME_DB_URL.");
            }
        }
        List<String> existing = jdbc.queryForList("""
            SELECT table_name FROM information_schema.tables
            WHERE table_schema=DATABASE() AND table_type='BASE TABLE'
            """, String.class);
        var missing = new TreeSet<>(REQUIRED_TABLES);
        if (cloudEnabled) missing.addAll(Set.of("t_cloud_record", "t_cloud_sync"));
        missing.removeAll(existing);
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Class database schema is incomplete. Missing tables: "
                + String.join(", ", missing) + ". For cloud synchronization, apply cloud-sync-schema.sql to faculty_runtime.");
        }
        if (finance.enabled()) {
            if (!cloudEnabled || !existing.contains("t_finance_payroll") || !Integer.valueOf(1).equals(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
                    AND table_name='v_employee_salary' AND table_type='VIEW'
                    """, Integer.class))
                    || !Integer.valueOf(1).equals(jdbc.queryForObject("SELECT COUNT(*) FROM t_cloud_sync WHERE sync_id=?",
                        Integer.class, FinancePayroll.SYNC_ID))) {
                throw new IllegalStateException("Finance payroll requires cloud synchronization and finance-payroll-schema.sql in faculty_runtime.");
            }
        }
    }
}
