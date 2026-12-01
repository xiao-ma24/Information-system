package cn.faculty;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class FinancePayroll {
    static final int SYNC_ID = 2;
    private static final String SELECT_LATEST = """
        SELECT emp_id,gross_pay,pay_month
        FROM (
            SELECT e.emp_id,p.gross_pay,p.pay_month,
                ROW_NUMBER() OVER (
                    PARTITION BY e.emp_id
                    ORDER BY p.pay_month DESC,p.pay_date DESC,p.batch_no DESC
                ) AS row_num
            FROM finance_mgmt.fin_payroll p
            JOIN faculty_mgmt.t_employee e ON e.emp_id=p.emp_id AND CAST(e.emp_id AS BINARY)=CAST(p.emp_id AS BINARY)
            WHERE p.pay_month<=? AND REGEXP_LIKE(p.pay_month,'^[0-9]{4}-(0[1-9]|1[0-2])$')
        ) payroll
        WHERE row_num=1
        """;

    private final Core db;
    private final boolean enabled;

    FinancePayroll(Core db, @Value("${faculty.finance-payroll.enabled:false}") boolean enabled) {
        this.db = db;
        this.enabled = enabled;
    }

    boolean enabled() {
        return enabled;
    }

    List<Payment> read(Connection connection) throws SQLException {
        try (var statement = connection.prepareStatement(SELECT_LATEST)) {
            statement.setQueryTimeout(15);
            statement.setString(1, YearMonth.from(db.today()).toString());
            try (var rows = statement.executeQuery()) {
                var payments = new ArrayList<Payment>();
                while (rows.next()) {
                    payments.add(new Payment(rows.getString("emp_id"), rows.getBigDecimal("gross_pay"), rows.getString("pay_month")));
                }
                return payments;
            }
        }
    }

    // The runtime transaction keeps the previous payroll visible until the new copy is complete.
    void replace(List<Payment> payments, LocalDateTime started) {
        db.sql.update("DELETE FROM t_finance_payroll");
        if (!payments.isEmpty()) {
            var batches = payments.stream().map(p -> new Object[]{p.employee(), p.gross(), p.period()}).toList();
            db.sql.batchUpdate("INSERT INTO t_finance_payroll(emp_id,gross_pay,pay_month) VALUES (?,?,?)", batches);
        }
        db.sql.update("UPDATE t_cloud_sync SET last_attempt=?,last_success=?,outcome='OK',counts=? WHERE sync_id=?",
            started, db.now(), db.encode(Map.of("matched_employees", payments.size())), SYNC_ID);
    }

    void recordFailure(LocalDateTime started) {
        db.sql.update("UPDATE t_cloud_sync SET last_attempt=?,outcome='ERROR' WHERE sync_id=?", started, SYNC_ID);
    }

    Map<String, Object> profile(String employee) {
        return db.one("""
            SELECT e.phone,e.birth_date,p.salary,p.salary_period,s.outcome AS finance_payroll_status
            FROM t_employee e JOIN v_employee_salary p ON p.emp_id=e.emp_id
            JOIN t_cloud_sync s ON s.sync_id=? WHERE e.emp_id=?
            """, SYNC_ID, employee);
    }

    record Payment(String employee, BigDecimal gross, String period) {}
}
