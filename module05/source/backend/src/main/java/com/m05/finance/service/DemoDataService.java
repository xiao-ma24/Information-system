package com.m05.finance.service;

import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 演示数据管理：批量生成学生与账单，并允许在页面上逐条改、删。
 * 生成的学生账号统一以 demo 开头，删除接口只允许删除这类账号，避免误删种子学生。
 */
@Service
public class DemoDataService {

    private static final String PASSWORD_123456 =
            "8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter COMPACT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final JdbcTemplate jdbc;

    public DemoDataService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Dtos.DemoSummary summary() {
        return new Dtos.DemoSummary(count("sys_user", "role_code = 'student'"),
                count("fee_bill", null),
                count("fee_bill", "status = '待缴'"),
                count("payment_record", null),
                count("fin_document", null),
                count("budget_account", null));
    }

    public List<Dtos.DemoStudent> students() {
        return jdbc.query("SELECT u.username, u.user_no AS no, u.name, u.dept, " +
                        "COUNT(b.id) AS billCount, " +
                        "SUM(CASE WHEN b.status = '待缴' THEN 1 ELSE 0 END) AS unpaidCount, " +
                        "SUM(CASE WHEN b.status = '待缴' THEN b.amount ELSE 0 END) AS unpaidAmount " +
                        "FROM sys_user u LEFT JOIN fee_bill b ON b.username = u.username " +
                        "WHERE u.role_code = 'student' AND u.username LIKE 'demo%' " +
                        "GROUP BY u.username, u.user_no, u.name, u.dept ORDER BY u.username",
                new DataClassRowMapper<>(Dtos.DemoStudent.class));
    }

    public List<Dtos.Bill> bills() {
        return jdbc.query("SELECT id, item, period, amount, status, due_date AS due, pay_no AS payNo " +
                "FROM fee_bill ORDER BY username, due_date, id",
                new DataClassRowMapper<>(Dtos.Bill.class));
    }

    @Transactional
    public Dtos.DemoSummary generate(int studentCount, int billsPerStudent) {
        int students = Math.max(1, Math.min(20, studentCount));
        int bills = Math.max(1, Math.min(5, billsPerStudent));
        int seq = nextDemoSequence();
        LocalDate today = LocalDate.now();
        for (int i = 0; i < students; i++) {
            int n = seq + i;
            String username = "demo" + String.format("%03d", n);
            String studentNo = "2026" + String.format("%06d", 900000 + n);
            String name = "演示学生" + String.format("%02d", n);
            String dept = n % 2 == 0 ? "经济管理学院" : "计算机学院";
            while (existsUser(username) || existsStudentNo(studentNo)) {
                n++;
                username = "demo" + String.format("%03d", n);
                studentNo = "2026" + String.format("%06d", 900000 + n);
            }
            if (!existsPerson("P" + studentNo)) {
                jdbc.update("INSERT INTO sys_person (person_id) VALUES (?)", "P" + studentNo);
            }
            if (!existsStudent(studentNo)) {
                jdbc.update("INSERT INTO std_student (student_id) VALUES (?)", studentNo);
            }
            jdbc.update("INSERT INTO fin_sys_user (user_account, user_name, password_hash, role_type, account_status, " +
                            "data_scope, person_id) VALUES (?, ?, ?, 'student', '00', '01', ?)",
                    username, name, PASSWORD_123456, "P" + studentNo);
            jdbc.update("INSERT INTO m05_user_profile (user_account, user_no, dept) VALUES (?, ?, ?)",
                    username, studentNo, dept);
            for (int b = 0; b < bills; b++) {
                String id = "DB" + COMPACT.format(LocalDateTime.now()) + String.format("%03d%02d", n, b);
                String item;
                BigDecimal amount;
                String status;
                LocalDate due;
                if (b == 0) {
                    item = "学费（演示）";
                    amount = new BigDecimal("4800.00");
                    status = "待缴";
                    due = today.minusDays(35);
                } else if (b == 1) {
                    item = "住宿费（演示）";
                    amount = new BigDecimal("1200.00");
                    status = "待缴";
                    due = today.plusDays(25);
                } else if (b == 2) {
                    item = "教材费（演示）";
                    amount = new BigDecimal("300.00");
                    status = "已缴";
                    due = today.minusDays(60);
                } else {
                    item = "考试费（演示）" + (b - 2);
                    amount = new BigDecimal("100.00");
                    status = "待缴";
                    due = today.minusDays(10 + b);
                }
                String payNo = null;
                if ("已缴".equals(status)) {
                    payNo = "SF" + COMPACT.format(LocalDateTime.now()) + String.format("%03d%02d", n, b);
                    jdbc.update("INSERT INTO fin_income_record (income_no, income_date, income_item, income_period, " +
                                    "payer_id, reported_amount, received_amount, source_dept, std_flag, subject_code, " +
                                    "voucher_no, audit_status) VALUES (?, ?, ?, '2026-2027', ?, ?, ?, '财务处', 1, " +
                                    "'1002', NULL, '01')",
                            payNo, today, item, studentNo, amount, amount);
                    jdbc.update("INSERT INTO m05_income_ext (income_no, channel, paid_at, pay_status) " +
                                    "VALUES (?, '演示支付', ?, '01')", payNo, now());
                }
                jdbc.update("INSERT INTO fin_charge (charge_no, student_id, charge_item, charge_period, " +
                                "receivable_amount, received_amount, arrears_amount, pay_method, audit_status, " +
                                "income_no, invoice_no) VALUES (?, ?, ?, '2026-2027', ?, ?, ?, ?, ?, ?, NULL)",
                        id, studentNo, item, amount, "已缴".equals(status) ? amount : BigDecimal.ZERO,
                        "已缴".equals(status) ? BigDecimal.ZERO : amount,
                        "已缴".equals(status) ? "演示支付" : "", "已缴".equals(status) ? "02" : "01", payNo);
                jdbc.update("INSERT INTO m05_charge_ext (charge_no, due_date, pay_no) VALUES (?, ?, ?)",
                        id, due.toString(), payNo);
            }
        }
        return summary();
    }

    @Transactional
    public Dtos.Bill updateBill(String id, Dtos.DemoBillUpdateReq req) {
        if (req == null || req.amount() == null || req.amount().signum() <= 0) {
            throw ApiException.bad("金额必须大于 0");
        }
        if (req.item() == null || req.item().isBlank()) {
            throw ApiException.bad("收费项目不能为空");
        }
        if (req.status() == null || (!"待缴".equals(req.status()) && !"已缴".equals(req.status()))) {
            throw ApiException.bad("状态只能是待缴或已缴");
        }
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT id, username, pay_no FROM fee_bill WHERE id = ?", id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("账单不存在");
        }
        String payNo = req.payNo();
        if (req.status().equals("已缴") && (payNo == null || payNo.isBlank())) {
            payNo = "SF" + COMPACT.format(LocalDateTime.now()) + String.format("%04d", (int) (System.nanoTime() % 10000));
        }
        if (req.status().equals("待缴")) {
            payNo = null;
        }
        BigDecimal amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        jdbc.update("UPDATE fin_charge SET charge_item = ?, charge_period = ?, receivable_amount = ?, " +
                        "received_amount = ?, arrears_amount = ?, pay_method = ?, audit_status = ? WHERE charge_no = ?",
                req.item().trim(), req.period() == null ? "2026-2027" : req.period().trim(),
                amount, "已缴".equals(req.status()) ? amount : BigDecimal.ZERO,
                "已缴".equals(req.status()) ? BigDecimal.ZERO : amount,
                "已缴".equals(req.status()) ? "手工调整" : "",
                "已缴".equals(req.status()) ? "02" : "01", id);
        jdbc.update("UPDATE m05_charge_ext SET due_date = ?, pay_no = ? WHERE charge_no = ?",
                req.due() == null ? null : req.due().trim(), payNo, id);
        return jdbc.query("SELECT id, item, period, amount, status, due_date AS due, pay_no AS payNo " +
                        "FROM fee_bill WHERE id = ?",
                new DataClassRowMapper<>(Dtos.Bill.class), id).get(0);
    }

    @Transactional
    public void deleteBill(String id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT pay_no FROM fee_bill WHERE id = ?", id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("账单不存在");
        }
        Object payNo = rows.get(0).get("pay_no");
        if (payNo != null && !String.valueOf(payNo).isBlank()) {
            jdbc.update("DELETE FROM m05_income_ext WHERE income_no = ?", String.valueOf(payNo));
            jdbc.update("DELETE FROM fin_income_record WHERE income_no = ?", String.valueOf(payNo));
        }
        jdbc.update("DELETE FROM m05_charge_ext WHERE charge_no = ?", id);
        jdbc.update("DELETE FROM fin_charge WHERE charge_no = ?", id);
    }

    @Transactional
    public void deleteStudent(String username) {
        if (username == null || !username.startsWith("demo")) {
            throw ApiException.bad("只允许删除批量生成的演示学生账号");
        }
        List<String> studentNos = jdbc.queryForList(
                "SELECT user_no FROM sys_user WHERE username = ? AND role_code = 'student'", String.class, username);
        if (studentNos.isEmpty()) {
            throw ApiException.notFound("演示学生不存在");
        }
        String studentNo = studentNos.get(0);
        jdbc.update("DELETE FROM m05_charge_ext WHERE charge_no IN " +
                "(SELECT charge_no FROM fin_charge WHERE student_id = ?)", studentNo);
        jdbc.update("DELETE FROM fin_charge WHERE student_id = ?", studentNo);
        jdbc.update("DELETE FROM m05_income_ext WHERE income_no IN " +
                "(SELECT income_no FROM fin_income_record WHERE payer_id = ?)", studentNo);
        jdbc.update("DELETE FROM fin_income_record WHERE payer_id = ?", studentNo);
        int deleted = jdbc.update("DELETE FROM fin_sys_user WHERE user_account = ? AND role_type = 'student'", username);
        if (deleted == 0) {
            throw ApiException.notFound("演示学生不存在");
        }
        jdbc.update("DELETE FROM m05_user_profile WHERE user_account = ?", username);
        jdbc.update("DELETE FROM std_student WHERE student_id = ?", studentNo);
        jdbc.update("DELETE FROM sys_person WHERE person_id = ?", "P" + studentNo);
    }

    private int count(String table, String condition) {
        String sql = "SELECT COUNT(*) FROM " + table + (condition == null ? "" : " WHERE " + condition);
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private int nextDemoSequence() {
        Integer max = jdbc.queryForObject(
                "SELECT COALESCE(MAX(CAST(SUBSTRING(username, 5) AS INT)), 0) FROM sys_user WHERE username LIKE 'demo%'",
                Integer.class);
        return (max == null ? 0 : max) + 1;
    }

    private boolean existsUser(String username) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE username = ?", Integer.class, username);
        return count != null && count > 0;
    }

    private boolean existsStudentNo(String studentNo) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE user_no = ?", Integer.class, studentNo);
        return count != null && count > 0;
    }

    private boolean existsPerson(String personId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM sys_person WHERE person_id = ?", Integer.class, personId);
        return count != null && count > 0;
    }

    private boolean existsStudent(String studentId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM std_student WHERE student_id = ?", Integer.class, studentId);
        return count != null && count > 0;
    }

    private String now() {
        return LocalDateTime.now().format(STAMP);
    }
}
