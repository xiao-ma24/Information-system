package com.m05.finance.repo;

import com.m05.finance.auth.CurrentUser;
import com.m05.finance.auth.Perms;
import com.m05.finance.common.ApiException;
import com.m05.finance.common.StatusCodes;
import com.m05.finance.dto.Dtos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class FinanceRepository {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final JdbcTemplate jdbc;

    public FinanceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------- 用户与登录 ----------

    public Dtos.User findUser(String username) {
        List<UserRow> list = jdbc.query(
                "SELECT username, name, user_no AS no, role_code AS roleCode, dept FROM sys_user WHERE username = ?",
                new DataClassRowMapper<>(UserRow.class), username);
        if (list.isEmpty()) {
            return null;
        }
        UserRow row = list.get(0);
        return new Dtos.User(row.username(), row.name(), row.no(), row.roleCode(),
                Perms.label(row.roleCode()), row.dept(), Perms.of(row.roleCode()));
    }

    public Dtos.User authenticate(String username, String passwordHash) {
        List<UserRow> list = jdbc.query(
                "SELECT username, name, user_no AS no, role_code AS roleCode, dept FROM sys_user " +
                        "WHERE username = ? AND password_hash = ?",
                new DataClassRowMapper<>(UserRow.class), username, passwordHash);
        if (list.isEmpty()) {
            return null;
        }
        UserRow row = list.get(0);
        return new Dtos.User(row.username(), row.name(), row.no(), row.roleCode(),
                Perms.label(row.roleCode()), row.dept(), Perms.of(row.roleCode()));
    }

    public List<Dtos.User> users() {
        List<UserRow> rows = jdbc.query(
                "SELECT username, name, user_no AS no, role_code AS roleCode, dept FROM sys_user ORDER BY username",
                new DataClassRowMapper<>(UserRow.class));
        List<Dtos.User> result = new ArrayList<>();
        for (UserRow row : rows) {
            result.add(new Dtos.User(row.username(), row.name(), row.no(), row.roleCode(),
                    Perms.label(row.roleCode()), row.dept(), Perms.of(row.roleCode())));
        }
        return result;
    }

    // ---------- 收费与缴费 ----------

    public List<Dtos.Bill> bills(String username, String status) {
        String sql = "SELECT id, item, period, amount, status, due_date AS due, pay_no AS payNo " +
                "FROM fee_bill WHERE username = ?";
        if (status != null && !status.isBlank()) {
            return jdbc.query(sql + " AND status = ? ORDER BY due_date", new DataClassRowMapper<>(Dtos.Bill.class),
                    username, status);
        }
        return jdbc.query(sql + " ORDER BY due_date", new DataClassRowMapper<>(Dtos.Bill.class), username);
    }

    @Transactional
    public String payBill(String id, String username, String channel) {
        List<Dtos.Bill> bills = jdbc.query(
                "SELECT id, item, period, amount, status, due_date AS due, pay_no AS payNo " +
                        "FROM fee_bill WHERE id = ? AND username = ?",
                new DataClassRowMapper<>(Dtos.Bill.class), id, username);
        if (bills.isEmpty()) {
            throw ApiException.notFound("账单不存在或不属于当前用户");
        }
        Dtos.Bill bill = bills.get(0);
        List<ChargeBalance> charges = jdbc.query(
                "SELECT student_id AS studentId, receivable_amount - received_amount AS remaining " +
                        "FROM fin_charge WHERE charge_no = ? FOR UPDATE",
                new DataClassRowMapper<>(ChargeBalance.class), id);
        if (charges.isEmpty()) {
            throw ApiException.notFound("账单不存在或不属于当前用户");
        }
        ChargeBalance charge = charges.get(0);
        if (charge.remaining().signum() <= 0) {
            throw ApiException.bad("该账单已缴清，不能重复缴费");
        }
        String payNo = nextPayNo();
        String payChannel = channel == null || channel.isBlank() ? "线上支付" : channel;
        jdbc.update("UPDATE fin_charge SET received_amount = receivable_amount, arrears_amount = 0, " +
                        "audit_status = '02', pay_method = ?, income_no = ? WHERE charge_no = ?",
                payChannel, payNo, id);
        jdbc.update("UPDATE m05_charge_ext SET pay_no = ? WHERE charge_no = ?", payNo, id);
        jdbc.update("INSERT INTO fin_income_record (income_no, income_date, income_item, income_period, " +
                        "payer_id, reported_amount, received_amount, source_dept, std_flag, subject_code, " +
                        "voucher_no, audit_status) VALUES (?, ?, ?, ?, ?, ?, ?, '财务处', 1, '1002', NULL, '02')",
                payNo, LocalDate.now(), bill.item(), bill.period(), charge.studentId(),
                charge.remaining(), charge.remaining());
        jdbc.update("INSERT INTO m05_income_ext (income_no, channel, paid_at, pay_status) VALUES (?, ?, ?, '01')",
                payNo, payChannel, now());
        return payNo;
    }

    public List<Dtos.Payment> payments(String username, boolean all) {
        String sql = "SELECT id, pay_no AS no, item, amount, channel, paid_at AS time, status FROM payment_record ";
        if (all) {
            return jdbc.query(sql + "ORDER BY paid_at DESC", new DataClassRowMapper<>(Dtos.Payment.class));
        }
        return jdbc.query(sql + "WHERE username = ? ORDER BY paid_at DESC",
                new DataClassRowMapper<>(Dtos.Payment.class), username);
    }

    /** 学籍系统按学号查询缴费结清情况；口径为“本人全部账单均已缴”才视为结清。 */
    public Dtos.FeeStatus feeStatusByStudentNo(String studentNo) {
        Dtos.User user = studentByNo(studentNo);
        if (user == null) {
            throw ApiException.notFound("学号不存在或不是学生账号");
        }
        List<Dtos.Bill> bills = bills(user.username(), null);

        int unpaid = 0;
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal unpaidAmount = BigDecimal.ZERO;
        BigDecimal paidAmount = BigDecimal.ZERO;
        for (Dtos.Bill bill : bills) {
            BigDecimal amount = bill.amount() == null ? BigDecimal.ZERO : bill.amount();
            total = total.add(amount);
            if ("已缴".equals(bill.status())) {
                paidAmount = paidAmount.add(amount);
            } else {
                unpaid++;
                unpaidAmount = unpaidAmount.add(amount);
            }
        }
        List<Dtos.Payment> payments = payments(user.username(), false);
        String lastPaidAt = payments.isEmpty() ? null : payments.get(0).time();
        return new Dtos.FeeStatus(user.no(), user.name(), unpaid == 0, bills.size(), unpaid,
                total, unpaidAmount, paidAmount, lastPaidAt, now(), bills);
    }

    public Dtos.User studentByNo(String studentNo) {
        if (studentNo == null || studentNo.isBlank()) {
            return null;
        }
        List<UserRow> users = jdbc.query(
                "SELECT username, name, user_no AS no, role_code AS roleCode, dept " +
                        "FROM sys_user WHERE user_no = ? AND role_code = 'student'",
                new DataClassRowMapper<>(UserRow.class), studentNo.trim());
        if (users.isEmpty()) {
            return null;
        }
        UserRow row = users.get(0);
        return new Dtos.User(row.username(), row.name(), row.no(), row.roleCode(),
                Perms.label(row.roleCode()), row.dept(), Perms.of(row.roleCode()));
    }

    /**
     * 财务审核时的预算余额提醒：金额、余额与执行率均由预算账号实时计算，
     * 不写入单据状态，避免提醒动作反过来改变业务数据。
     */
    public Dtos.BudgetCheck budgetCheck(String documentId) {
        Dtos.Doc doc = document(documentId);
        if (doc.account() == null || doc.account().isBlank()) {
            return new Dtos.BudgetCheck(null, false, null, null, null, doc.amount(), null,
                    true, BigDecimal.ZERO, "该单据未关联预算账号，不占用预算额度");
        }
        List<Dtos.Account> accounts = jdbc.query(
                "SELECT code, unit, project, quota, used, balance, status, open_date AS date " +
                        "FROM budget_account WHERE code = ?",
                new DataClassRowMapper<>(Dtos.Account.class), doc.account());
        if (accounts.isEmpty()) {
            return new Dtos.BudgetCheck(doc.account(), false, null, null, null, doc.amount(), null,
                    false, BigDecimal.ZERO, "预算账号不存在，请先核对账号或重新选择");
        }
        Dtos.Account account = accounts.get(0);
        BigDecimal requested = doc.amount() == null ? BigDecimal.ZERO : doc.amount();
        BigDecimal balance = account.balance() == null ? BigDecimal.ZERO : account.balance();
        BigDecimal after = balance.subtract(requested);
        BigDecimal rate = account.quota() == null || account.quota().signum() == 0
                ? BigDecimal.ZERO
                : account.used().multiply(new BigDecimal("100")).divide(account.quota(), 1, RoundingMode.HALF_UP);
        boolean enough = after.compareTo(BigDecimal.ZERO) >= 0;
        String message = enough
                ? "余额充足，通过后剩余 " + after.toPlainString() + " 元"
                : "额度不足，缺口 " + after.abs().toPlainString() + " 元；通过后将透支，请先追加额度或退回";
        return new Dtos.BudgetCheck(doc.account(), true, account.quota(), account.used(), balance,
                requested, after, enough, rate, message);
    }

    /** 未缴费名单：按学生汇总待缴账单，并计算逾期笔数、金额与最长逾期天数。 */
    public List<Dtos.UnpaidStudent> unpaidStudents(String keyword, boolean overdueOnly) {
        String k = keyword == null ? "" : keyword.trim();
        LocalDate today = LocalDate.now();
        List<Dtos.User> students = users().stream().filter(u -> "student".equals(u.roleCode())).toList();
        List<Dtos.UnpaidStudent> result = new ArrayList<>();
        for (Dtos.User student : students) {
            if (!k.isEmpty() && !(student.no().contains(k) || student.name().contains(k) || student.dept().contains(k))) {
                continue;
            }
            List<Dtos.Bill> bills = bills(student.username(), null);
            List<Dtos.Bill> unpaid = bills.stream().filter(b -> "待缴".equals(b.status())).toList();
            if (unpaid.isEmpty()) {
                continue;
            }
            BigDecimal totalUnpaid = BigDecimal.ZERO;
            BigDecimal overdueAmount = BigDecimal.ZERO;
            int overdueCount = 0;
            int maxDays = 0;
            String oldestDue = null;
            for (Dtos.Bill bill : unpaid) {
                BigDecimal amount = bill.amount() == null ? BigDecimal.ZERO : bill.amount();
                totalUnpaid = totalUnpaid.add(amount);
                if (bill.due() == null || bill.due().isBlank()) {
                    continue;
                }
                try {
                    LocalDate due = LocalDate.parse(bill.due().substring(0, 10));
                    if (due.isBefore(today)) {
                        overdueCount++;
                        overdueAmount = overdueAmount.add(amount);
                        int days = (int) ChronoUnit.DAYS.between(due, today);
                        maxDays = Math.max(maxDays, days);
                        if (oldestDue == null || due.isBefore(LocalDate.parse(oldestDue))) {
                            oldestDue = due.toString();
                        }
                    }
                } catch (RuntimeException ignored) {
                    // 历史数据的日期格式不规范时不阻断名单查询
                }
            }
            if (overdueOnly && overdueCount == 0) {
                continue;
            }
            List<Dtos.Payment> payments = payments(student.username(), false);
            String lastPaidAt = payments.isEmpty() ? null : payments.get(0).time();
            result.add(new Dtos.UnpaidStudent(student.no(), student.name(), student.dept(), bills.size(),
                    unpaid.size(), totalUnpaid, overdueCount, overdueAmount, oldestDue, maxDays,
                    lastPaidAt, unpaid));
        }
        result.sort(Comparator.comparing(Dtos.UnpaidStudent::overdueCount).reversed()
                .thenComparing(Dtos.UnpaidStudent::totalUnpaid, Comparator.reverseOrder())
                .thenComparing(Dtos.UnpaidStudent::studentNo));
        return result;
    }

    public int unpaidStudentCount() {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(DISTINCT u.username) FROM sys_user u JOIN fee_bill b ON b.username = u.username " +
                        "WHERE u.role_code = 'student' AND b.status = '待缴'", Integer.class);
        return count == null ? 0 : count;
    }

    // ---------- 单据 ----------

    public List<Dtos.Doc> documents(String username, boolean all, String type, String status) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, username, doc_type AS type, applicant, applicant_no AS applicantNo, dept, summary, " +
                        "amount, account, inbound_no AS inboundNo, invoice_no AS invoiceNo, asset_amount AS assetAmount, " +
                        "status, created_at AS createdAt FROM fin_document WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (!all) {
            sql.append(" AND username = ?");
            args.add(username);
        }
        if (type != null && !type.isBlank()) {
            sql.append(" AND doc_type = ?");
            args.add(type);
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND status = ?");
            args.add(status);
        }
        sql.append(" ORDER BY created_at DESC");
        List<DocRow> rows = jdbc.query(sql.toString(), new DataClassRowMapper<>(DocRow.class), args.toArray());
        List<Dtos.Doc> result = new ArrayList<>();
        for (DocRow row : rows) {
            result.add(withDetails(toDoc(row)));
        }
        return result;
    }

    public Dtos.Doc document(String id) {
        List<DocRow> rows = jdbc.query(
                "SELECT id, username, doc_type AS type, applicant, applicant_no AS applicantNo, dept, summary, " +
                        "amount, account, inbound_no AS inboundNo, invoice_no AS invoiceNo, asset_amount AS assetAmount, " +
                        "status, created_at AS createdAt FROM fin_document WHERE id = ?",
                new DataClassRowMapper<>(DocRow.class), id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("单据不存在");
        }
        return withDetails(toDoc(rows.get(0)));
    }

    @Transactional
    public Dtos.Doc createDocument(CurrentUser user, Dtos.CreateDocReq req) {
        if (req == null || req.type() == null || req.summary() == null || req.summary().isBlank()) {
            throw ApiException.bad("单据类型与事由不能为空");
        }
        if (req.amount() == null || req.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.bad("金额必须大于 0");
        }
        String id = nextDocId("02".equals(req.type()) ? "A" : "R");
        String createdAt = now();
        LocalDateTime submittedAt = LocalDateTime.now();
        String account = req.account() == null || req.account().isBlank() ? null : req.account().trim();
        String projectId = null;
        if (account != null) {
            List<String> projects = jdbc.queryForList(
                    "SELECT project FROM budget_account WHERE code = ?", String.class, account);
            if (!projects.isEmpty()) {
                projectId = projects.get(0);
            }
        }
        String studentId = "02".equals(req.type()) && "student".equals(user.role()) ? user.businessId() : null;
        jdbc.update("INSERT INTO fin_expense_claim (claim_no, claim_type, applicant, student_id, project_id, " +
                        "account_no, claim_amount, audit_status, submitted_at, summary, payee_name, payee_account, " +
                        "activity_id, pay_batch_no, quota_check, student_check, voucher_no) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, '00', ?, ?, ?, '', NULL, NULL, ?, ?, NULL)",
                id, req.type(), user.businessId(), studentId, projectId, account, req.amount(), submittedAt,
                req.summary(), user.name(), account == null ? "不适用" : "通过", studentId == null ? "不适用" : "通过");
        jdbc.update("INSERT INTO m05_expense_claim_ext (claim_no, applicant_user, applicant_no, dept, inbound_no, " +
                        "invoice_no, asset_amount, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                id, user.userId(), user.businessId(), user.dept(), req.inboundNo(), req.invoiceNo(),
                req.assetAmount(), createdAt);
        if (req.items() != null) {
            for (Dtos.DocItem item : req.items()) {
                jdbc.update("INSERT INTO m05_expense_claim_item (claim_no, subject, note, amount) VALUES (?, ?, ?, ?)",
                        id, item.subject(), item.note(), item.amount() == null ? BigDecimal.ZERO : item.amount());
            }
        }
        addHistory(id, "创建单据", user.name(), "");
        return document(id);
    }

    @Transactional
    public Dtos.Doc submitDocument(String id, String username) {
        int rows = jdbc.update("UPDATE fin_expense_claim SET audit_status = '01' WHERE claim_no = ? " +
                        "AND audit_status = '00' AND applicant IN " +
                        "(SELECT user_no FROM sys_user WHERE username = ?)",
                id, username);
        if (rows == 0) {
            throw ApiException.bad("只有本人的草稿可以提交");
        }
        addHistory(id, "提交受理", username, "");
        return document(id);
    }

    @Transactional
    public Dtos.Doc withdrawDocument(String id, String username) {
        int rows = jdbc.update(
                "UPDATE fin_expense_claim SET audit_status = '04' WHERE claim_no = ? AND audit_status IN ('00','01') " +
                        "AND applicant IN (SELECT user_no FROM sys_user WHERE username = ?)",
                id, username);
        if (rows == 0) {
            throw ApiException.bad("当前状态不可撤回");
        }
        addHistory(id, "申请人撤回", username, "申请人主动撤回");
        return document(id);
    }

    public List<Dtos.Doc> documentsByStatus(String status) {
        return documents(null, true, null, status);
    }

    public List<Dtos.Doc> documentsByDeptAndStatus(String dept, String status) {
        if (dept == null || dept.isBlank()) {
            return List.of();
        }
        return documents(null, true, null, status).stream()
                .filter(d -> dept.equals(d.dept()))
                .toList();
    }

    public List<Dtos.Doc> documentsByDept(String dept) {
        if (dept == null || dept.isBlank()) {
            return List.of();
        }
        return documents(null, true, null, null).stream()
                .filter(d -> dept.equals(d.dept()))
                .toList();
    }

    @Transactional
    public Dtos.Doc decide(String id, String fromStatus, String toStatus, String node, String operator, String opinion) {
        String fromCode = StatusCodes.claimCode(fromStatus);
        String toCode = StatusCodes.claimCode(toStatus);
        int rows = jdbc.update("UPDATE fin_expense_claim SET audit_status = ? WHERE claim_no = ? AND audit_status = ?",
                toCode, id, fromCode);
        if (rows == 0) {
            throw ApiException.bad("单据状态已变化，请刷新后重试");
        }
        addHistory(id, node, operator, opinion);
        return document(id);
    }

    // ---------- 工资条 ----------

    public List<Dtos.Payslip> payslips(String employeeNo, String month) {
        // 工资条使用已关联的财务员工编号，支持校园登录名与工号不同的账号。
        String sql = "SELECT 0 AS id, p.emp_id AS username, " +
                "p.pay_month AS payMonth, p.batch_no AS batch, p.gross_pay AS gross, " +
                "p.social_insurance AS social, p.income_tax AS tax, p.other_deduct AS other, " +
                "p.net_pay AS net, p.pay_date AS paidAt FROM fin_payroll p WHERE p.emp_id = ?";
        List<PayslipRow> rows;
        if (month != null && !month.isBlank()) {
            rows = jdbc.query(sql + " AND p.pay_month = ? ORDER BY p.pay_month DESC",
                    new DataClassRowMapper<>(PayslipRow.class), employeeNo, month);
        } else {
            rows = jdbc.query(sql + " ORDER BY p.pay_month DESC", new DataClassRowMapper<>(PayslipRow.class), employeeNo);
        }
        List<Dtos.Payslip> result = new ArrayList<>();
        for (PayslipRow row : rows) {
            result.add(new Dtos.Payslip(row.payMonth(), row.username(), row.batch(), row.gross(), row.social(),
                    row.tax(), row.other(), row.net(), row.paidAt(), List.of()));
        }
        return result;
    }

    // ---------- 预算账号与对账 ----------

    public List<Dtos.Account> accounts() {
        return jdbc.query("SELECT code, unit, project, quota, used, balance, status, open_date AS date " +
                        "FROM budget_account ORDER BY code",
                new DataClassRowMapper<>(Dtos.Account.class));
    }

    public List<Dtos.Recon> recons() {
        return jdbc.query("SELECT id, payer, amount, happened_at AS time, result, record_no AS recordNo " +
                        "FROM bank_recon ORDER BY happened_at DESC",
                new DataClassRowMapper<>(Dtos.Recon.class));
    }

    public Dtos.Recon settle(String id, String recordNo) {
        int rows = jdbc.update("UPDATE bank_recon SET result = '已匹配', record_no = ? WHERE id = ?", recordNo, id);
        if (rows == 0) {
            throw ApiException.notFound("到账流水不存在");
        }
        return jdbc.query("SELECT id, payer, amount, happened_at AS time, result, record_no AS recordNo " +
                        "FROM bank_recon WHERE id = ?",
                new DataClassRowMapper<>(Dtos.Recon.class), id).get(0);
    }

    // ---------- 编号与辅助 ----------

    private String nextDocId(String prefix) {
        String year = String.valueOf(LocalDateTime.now().getYear());
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM fin_document WHERE doc_type = ?", Integer.class, "A".equals(prefix) ? "02" : "01");
        int seq = (count == null ? 0 : count) + 1;
        return prefix + year + String.format("%011d", seq);
    }

    private String nextPayNo() {
        String month = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        Integer max = jdbc.queryForObject(
                "SELECT COALESCE(MAX(CAST(SUBSTRING(pay_no, 9) AS DECIMAL(12, 0))), 0) FROM payment_record " +
                        "WHERE pay_no LIKE ?", Integer.class, "SF" + month + "%");
        int seq = (max == null ? 0 : max) + 1;
        return "SF" + month + String.format("%08d", seq);
    }

    private void addHistory(String documentId, String node, String operator, String opinion) {
        String statusId = "BS" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);
        jdbc.update("INSERT INTO fin_biz_status (status_id, biz_no, biz_type, node_name, handler, handle_time, " +
                        "opinion, status_flag, writeback_flag) VALUES (?, ?, 'claim', ?, ?, ?, ?, 1, 0)",
                statusId, documentId, node, operator, LocalDateTime.now(), opinion == null ? "" : opinion);
    }

    private Dtos.Doc withDetails(Dtos.Doc doc) {
        List<Dtos.DocItem> items = jdbc.query(
                "SELECT subject, note, amount FROM fin_document_item WHERE document_id = ? ORDER BY id",
                new DataClassRowMapper<>(Dtos.DocItem.class), doc.id());
        List<Dtos.DocHistory> history = jdbc.query(
                "SELECT node, `operator` AS `by`, happened_at AS `time`, opinion FROM fin_document_history " +
                        "WHERE document_id = ? ORDER BY happened_at",
                new DataClassRowMapper<>(Dtos.DocHistory.class), doc.id());
        return new Dtos.Doc(doc.id(), doc.username(), doc.type(), doc.applicant(), doc.applicantNo(), doc.dept(),
                doc.summary(), doc.amount(), doc.account(), doc.inboundNo(), doc.invoiceNo(), doc.assetAmount(),
                doc.status(), doc.createdAt(), items, history);
    }

    private Dtos.Doc toDoc(DocRow row) {
        return new Dtos.Doc(row.id(), row.username(), row.type(), row.applicant(), row.applicantNo(), row.dept(),
                row.summary(), row.amount(), row.account(), row.inboundNo(), row.invoiceNo(), row.assetAmount(),
                row.status(), row.createdAt(), List.of(), List.of());
    }

    private String now() {
        return LocalDateTime.now().format(MINUTE);
    }

    public record UserRow(String username, String name, String no, String roleCode, String dept) {
    }

    private record ChargeBalance(String studentId, BigDecimal remaining) {
    }

    public record DocRow(String id, String username, String type, String applicant, String applicantNo,
                          String dept, String summary, BigDecimal amount, String account, String inboundNo,
                          String invoiceNo, BigDecimal assetAmount, String status, String createdAt) {
    }

    public record PayslipRow(Long id, String username, String payMonth, String batch, BigDecimal gross,
                              BigDecimal social, BigDecimal tax, BigDecimal other, BigDecimal net, String paidAt) {
    }
}
