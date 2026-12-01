package com.m05.finance.service;

import com.m05.finance.auth.CurrentUser;
import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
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
 * 工资核算服务：项目/费率/标准、月度批次、试算、部门确认、复核、审批、发放、工资条与归档。
 * 计算口径见《工资核算功能设计.md》第 4 节；费率、税率、标准均可从表里调整。
 */
@Service
public class PayrollService {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyyMM");
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final JdbcTemplate jdbc;

    public PayrollService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------- 项目、费率、标准 ----------

    public List<Dtos.PayrollItem> items() {
        return jdbc.query("SELECT code, name, direction, calc_type AS calcType, taxable, " +
                        "social_base AS socialBase, sort_no AS sortNo, enabled FROM payroll_item_def " +
                        "WHERE enabled = TRUE ORDER BY sort_no",
                new DataClassRowMapper<>(Dtos.PayrollItem.class));
    }

    public Dtos.PayrollRate rate() {
        List<Dtos.PayrollRate> rows = jdbc.query(
                "SELECT effective_from AS effectiveFrom, pension_rate AS pensionRate, medical_rate AS medicalRate, " +
                        "unemployment_rate AS unemploymentRate, housing_rate AS housingRate, tax_threshold AS taxThreshold, " +
                        "social_min AS socialMin, social_max AS socialMax, housing_min AS housingMin, " +
                        "housing_max AS housingMax, work_days AS workDays FROM payroll_rate " +
                        "WHERE status = '有效' ORDER BY effective_from DESC LIMIT 1",
                new DataClassRowMapper<>(Dtos.PayrollRate.class));
        if (rows.isEmpty()) {
            throw ApiException.bad("未配置工资费率，请先在工资规则中维护");
        }
        return rows.get(0);
    }

    public List<Map<String, Object>> taxBrackets() {
        return jdbc.query("SELECT upper_limit, rate, quick_deduction, sort_no FROM payroll_tax_bracket ORDER BY sort_no",
                (rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("upperLimit", rs.getBigDecimal("upper_limit"));
                    row.put("rate", rs.getBigDecimal("rate"));
                    row.put("quickDeduction", rs.getBigDecimal("quick_deduction"));
                    row.put("sortNo", rs.getInt("sort_no"));
                    return row;
                });
    }

    public List<Dtos.SalaryStandard> standards() {
        return jdbc.query("SELECT s.username, u.name, u.user_no AS no, u.dept, s.grade_level AS gradeLevel, " +
                        "s.base_salary AS baseSalary, " +
                        "s.post_salary AS postSalary, s.grade_salary AS gradeSalary, " +
                        "s.performance_base AS performanceBase, s.hourly_rate AS hourlyRate, s.title_coef AS titleCoef, " +
                        "s.allowance, s.social_base AS socialBase, s.housing_base AS housingBase, " +
                        "s.special_deduction AS specialDeduction, s.bank_account AS bankAccount, " +
                        "s.effective_from AS effectiveFrom, s.status " +
                        "FROM salary_standard s JOIN sys_user u ON u.username = s.username " +
                        "ORDER BY u.dept, u.username, s.effective_from DESC",
                new DataClassRowMapper<>(Dtos.SalaryStandard.class));
    }

    public Dtos.SalaryStandard standard(String username) {
        List<Dtos.SalaryStandard> rows = jdbc.query(
                "SELECT s.username, u.name, u.user_no AS no, u.dept, s.grade_level AS gradeLevel, " +
                        "s.base_salary AS baseSalary, " +
                        "s.post_salary AS postSalary, s.grade_salary AS gradeSalary, " +
                        "s.performance_base AS performanceBase, s.hourly_rate AS hourlyRate, s.title_coef AS titleCoef, " +
                        "s.allowance, s.social_base AS socialBase, s.housing_base AS housingBase, " +
                        "s.special_deduction AS specialDeduction, s.bank_account AS bankAccount, " +
                        "s.effective_from AS effectiveFrom, s.status " +
                        "FROM salary_standard s JOIN sys_user u ON u.username = s.username " +
                        "WHERE s.username = ? ORDER BY s.effective_from DESC LIMIT 1",
                new DataClassRowMapper<>(Dtos.SalaryStandard.class), username);
        if (rows.isEmpty()) {
            throw ApiException.notFound("该人员没有薪资标准");
        }
        return rows.get(0);
    }

    public List<Dtos.SalaryGrade> grades() {
        return jdbc.query("SELECT grade_level AS gradeLevel, grade_name AS gradeName, base_salary AS baseSalary, " +
                        "post_salary AS postSalary, grade_salary AS gradeSalary, performance_base AS performanceBase, " +
                        "hourly_rate AS hourlyRate, title_coef AS titleCoef, allowance, " +
                        "effective_from AS effectiveFrom, status FROM salary_grade ORDER BY grade_level",
                new DataClassRowMapper<>(Dtos.SalaryGrade.class));
    }

    /** 十级工资标准是标准值的来源，人员标准可按等级一键套用后再按个人情况微调。 */
    @Transactional
    public Dtos.SalaryGrade saveGrade(int level, Dtos.SalaryGrade req) {
        if (level < 1 || level > 10) {
            throw ApiException.bad("工资等级应在 1—10 级之间");
        }
        if (req == null || req.gradeName() == null || req.gradeName().isBlank()) {
            throw ApiException.bad("请填写等级名称");
        }
        BigDecimal base = nonNegative(req.baseSalary(), "基本工资");
        BigDecimal post = nonNegative(req.postSalary(), "岗位工资");
        BigDecimal grade = nonNegative(req.gradeSalary(), "薪级工资");
        BigDecimal performance = nonNegative(req.performanceBase(), "绩效基数");
        BigDecimal hourly = nonNegative(req.hourlyRate(), "课时单价");
        BigDecimal title = req.titleCoef() == null ? BigDecimal.ONE : req.titleCoef();
        if (title.compareTo(BigDecimal.ZERO) < 0 || title.compareTo(new BigDecimal("3")) > 0) {
            throw ApiException.bad("职称系数应在 0—3 之间");
        }
        BigDecimal allowance = nonNegative(req.allowance(), "津贴补贴");
        String effectiveFrom = req.effectiveFrom() == null || req.effectiveFrom().isBlank()
                ? LocalDate.now().toString() : req.effectiveFrom().trim();
        if (!effectiveFrom.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw ApiException.bad("生效日期格式应为 yyyy-MM-dd");
        }
        String status = req.status() == null || req.status().isBlank() ? "有效" : req.status().trim();
        int updated = jdbc.update("UPDATE salary_grade SET grade_name = ?, base_salary = ?, post_salary = ?, " +
                        "grade_salary = ?, performance_base = ?, hourly_rate = ?, title_coef = ?, allowance = ?, " +
                        "effective_from = ?, status = ? WHERE grade_level = ?",
                req.gradeName().trim(), base, post, grade, performance, hourly, title, allowance,
                effectiveFrom, status, level);
        if (updated == 0) {
            jdbc.update("INSERT INTO salary_grade (grade_level, grade_name, base_salary, post_salary, grade_salary, " +
                            "performance_base, hourly_rate, title_coef, allowance, effective_from, status) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    level, req.gradeName().trim(), base, post, grade, performance, hourly, title, allowance,
                    effectiveFrom, status);
        }
        return grades().stream().filter(g -> g.gradeLevel() == level).findFirst()
                .orElseThrow(() -> ApiException.notFound("工资等级保存失败"));
    }

    @Transactional
    public Dtos.SalaryStandard saveStandard(Dtos.SalaryStandardReq req) {
        if (req == null || req.username() == null || req.username().isBlank()) {
            throw ApiException.bad("人员账号不能为空");
        }
        String username = req.username().trim();
        List<Map<String, Object>> userRows = jdbc.queryForList(
                "SELECT role_code FROM sys_user WHERE username = ?", username);
        if (userRows.isEmpty()) {
            throw ApiException.notFound("人员账号不存在");
        }
        if ("student".equals(String.valueOf(userRows.get(0).get("role_code")))) {
            throw ApiException.bad("学生不参与工资核算");
        }
        String effectiveFrom = req.effectiveFrom() == null || req.effectiveFrom().isBlank()
                ? LocalDate.now().toString() : req.effectiveFrom().trim();
        if (!effectiveFrom.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw ApiException.bad("生效日期格式应为 yyyy-MM-dd");
        }
        BigDecimal base = nonNegative(req.baseSalary(), "基本工资");
        BigDecimal post = nonNegative(req.postSalary(), "岗位工资");
        BigDecimal grade = nonNegative(req.gradeSalary(), "薪级工资");
        BigDecimal performance = nonNegative(req.performanceBase(), "绩效基数");
        BigDecimal hourly = nonNegative(req.hourlyRate(), "课时单价");
        BigDecimal title = req.titleCoef() == null ? BigDecimal.ONE : req.titleCoef();
        BigDecimal allowance = nonNegative(req.allowance(), "津贴补贴");
        BigDecimal social = nonNegative(req.socialBase(), "社保基数");
        BigDecimal housing = nonNegative(req.housingBase(), "公积金基数");
        BigDecimal special = nonNegative(req.specialDeduction(), "专项附加扣除");
        if (title.compareTo(BigDecimal.ZERO) < 0 || title.compareTo(new BigDecimal("3")) > 0) {
            throw ApiException.bad("职称系数应在 0—3 之间");
        }
        int gradeLevel = req.gradeLevel() == null ? 1 : req.gradeLevel();
        if (gradeLevel < 1 || gradeLevel > 10) {
            throw ApiException.bad("工资等级应在 1—10 级之间");
        }
        String status = req.status() == null || req.status().isBlank() ? "有效" : req.status().trim();
        String bank = req.bankAccount() == null ? "" : req.bankAccount().trim();

        int updated = jdbc.update("UPDATE salary_standard SET grade_level = ?, base_salary = ?, post_salary = ?, grade_salary = ?, " +
                        "performance_base = ?, hourly_rate = ?, title_coef = ?, allowance = ?, social_base = ?, " +
                        "housing_base = ?, special_deduction = ?, bank_account = ?, status = ? " +
                        "WHERE username = ? AND effective_from = ?",
                gradeLevel, base, post, grade, performance, hourly, title, allowance, social, housing, special, bank, status,
                username, effectiveFrom);
        if (updated == 0) {
            jdbc.update("INSERT INTO salary_standard (username, grade_level, effective_from, base_salary, post_salary, " +
                            "grade_salary, performance_base, hourly_rate, title_coef, allowance, social_base, " +
                            "housing_base, special_deduction, bank_account, status, created_at) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    username, gradeLevel, effectiveFrom, base, post, grade, performance, hourly, title, allowance, social,
                    housing, special, bank, status, now());
        }
        syncPayStandard(username, effectiveFrom, base, hourly, status);
        return standards().stream().filter(s -> s.username().equals(username) && s.effectiveFrom().equals(effectiveFrom))
                .findFirst().orElseGet(() -> standard(username));
    }

    /** 同步到 G05 字典的 fin_pay_standard，供其他系统按统一表读取工资标准摘要。 */
    private void syncPayStandard(String username, String effectiveFrom, BigDecimal base, BigDecimal hourly, String status) {
        List<Map<String, Object>> users = jdbc.queryForList(
                "SELECT user_no, dept FROM sys_user WHERE username = ?", username);
        if (users.isEmpty()) {
            return;
        }
        String empId = String.valueOf(users.get(0).get("user_no"));
        String dept = String.valueOf(users.get(0).get("dept"));
        String stdId = "STD-" + username + "-" + effectiveFrom.replace("-", "");
        String checkStatus = "有效".equals(status) ? "01" : "02";
        LocalDate validFrom = LocalDate.parse(effectiveFrom);
        int updated = jdbc.update("UPDATE fin_pay_standard SET emp_id = ?, attend_month = ?, salary_base = ?, " +
                        "course_unit_price = ?, course_hours = 0.00, attend_days = 21.75, absent_days = 0.00, " +
                        "provider = ?, check_status = ?, valid_from = ? WHERE std_id = ?",
                empId, effectiveFrom.substring(0, 7), base, hourly, dept, checkStatus, validFrom, stdId);
        if (updated == 0) {
            jdbc.update("INSERT INTO fin_pay_standard (std_id, emp_id, attend_month, salary_base, course_unit_price, " +
                            "course_hours, attend_days, absent_days, provider, check_status, valid_from) " +
                            "VALUES (?, ?, ?, ?, ?, 0.00, 21.75, 0.00, ?, ?, ?)",
                    stdId, empId, effectiveFrom.substring(0, 7), base, hourly, dept, checkStatus, validFrom);
        }
    }

    @Transactional
    public Dtos.PayrollRate saveRate(Dtos.PayrollRate req) {
        if (req == null) {
            throw ApiException.bad("费率不能为空");
        }
        BigDecimal pension = ratePart(req.pensionRate(), "养老个人比例");
        BigDecimal medical = ratePart(req.medicalRate(), "医疗个人比例");
        BigDecimal unemployment = ratePart(req.unemploymentRate(), "失业个人比例");
        BigDecimal housing = ratePart(req.housingRate(), "公积金个人比例");
        BigDecimal threshold = nonNegative(req.taxThreshold(), "个税起征点");
        BigDecimal socialMin = nonNegative(req.socialMin(), "社保基数下限");
        BigDecimal socialMax = nonNegative(req.socialMax(), "社保基数上限");
        BigDecimal housingMin = nonNegative(req.housingMin(), "公积金基数下限");
        BigDecimal housingMax = nonNegative(req.housingMax(), "公积金基数上限");
        BigDecimal workDays = req.workDays() == null ? new BigDecimal("21.75") : req.workDays();
        if (workDays.compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.bad("月计薪天数必须大于 0");
        }
        if (socialMax.compareTo(socialMin) < 0 || housingMax.compareTo(housingMin) < 0) {
            throw ApiException.bad("基数上限不能小于下限");
        }
        String effectiveFrom = req.effectiveFrom() == null || req.effectiveFrom().isBlank()
                ? LocalDate.now().toString() : req.effectiveFrom().trim();
        int updated = jdbc.update("UPDATE payroll_rate SET pension_rate = ?, medical_rate = ?, unemployment_rate = ?, " +
                        "housing_rate = ?, tax_threshold = ?, social_min = ?, social_max = ?, housing_min = ?, " +
                        "housing_max = ?, work_days = ?, status = '有效' WHERE effective_from = ?",
                pension, medical, unemployment, housing, threshold, socialMin, socialMax, housingMin, housingMax,
                workDays, effectiveFrom);
        if (updated == 0) {
            jdbc.update("INSERT INTO payroll_rate (effective_from, pension_rate, medical_rate, unemployment_rate, " +
                            "housing_rate, tax_threshold, social_min, social_max, housing_min, housing_max, work_days, status) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '有效')",
                    effectiveFrom, pension, medical, unemployment, housing, threshold, socialMin, socialMax,
                    housingMin, housingMax, workDays);
        }
        return rate();
    }

    // ---------- 批次 ----------

    public List<Dtos.PayrollBatch> batches(String status, CurrentUser user) {
        StringBuilder sql = new StringBuilder(BATCH_SELECT + " WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            sql.append(" AND status = ?");
            args.add(status);
        }
        if (!canReadAll(user)) {
            if (!user.perms().contains("payroll.confirm")) {
                throw ApiException.forbidden("当前身份不能查看工资批次");
            }
            sql.append(" AND (scope = ? OR scope = '全部')");
            args.add(user.dept());
        }
        sql.append(" ORDER BY pay_month DESC, created_at DESC");
        List<BatchRow> rows = jdbc.query(sql.toString(), new DataClassRowMapper<>(BatchRow.class), args.toArray());
        List<Dtos.PayrollBatch> result = new ArrayList<>();
        for (BatchRow row : rows) {
            result.add(toBatch(row));
        }
        return result;
    }

    @Transactional
    public Dtos.PayrollBatch createBatch(Dtos.PayrollBatchReq req, CurrentUser user) {
        if (req == null || req.payMonth() == null || req.payMonth().isBlank()) {
            throw ApiException.bad("核算月份不能为空");
        }
        String month = req.payMonth().trim();
        validateMonth(month);
        String scope = req.scope() == null || req.scope().isBlank() ? "全部" : req.scope().trim();
        Integer dup = jdbc.queryForObject("SELECT COUNT(*) FROM payroll_batch WHERE pay_month = ? AND scope = ? " +
                        "AND status <> '已作废'", Integer.class, month, scope);
        if (dup != null && dup > 0) {
            throw new ApiException(409, "该月份与范围已有工资批次");
        }
        Integer seq = jdbc.queryForObject("SELECT COUNT(*) FROM payroll_batch WHERE batch_no LIKE ?",
                Integer.class, "FF" + month + "%");
        int no = (seq == null ? 0 : seq) + 1;
        String id = "PB" + month + String.format("%02d", no);
        String batchNo = "FF" + month + String.format("%02d", no);
        jdbc.update("INSERT INTO payroll_batch (id, batch_no, pay_month, scope, status, head_count, total_gross, " +
                        "total_social, total_housing, total_tax, total_other, total_net, created_by, created_at, remark) " +
                        "VALUES (?, ?, ?, ?, '草稿', 0, 0, 0, 0, 0, 0, 0, ?, ?, ?)",
                id, batchNo, month, scope, user.name(), now(), req.remark());
        return batch(id);
    }

    public Dtos.PayrollBatch batch(String id) {
        List<BatchRow> rows = jdbc.query(BATCH_SELECT + " WHERE id = ?",
                new DataClassRowMapper<>(BatchRow.class), id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("工资批次不存在");
        }
        return toBatch(rows.get(0));
    }

    @Transactional
    public Dtos.PayrollBatch calculate(String id, CurrentUser user) {
        Dtos.PayrollBatch batch = batch(id);
        if (!"草稿".equals(batch.status())) {
            throw ApiException.bad("只有草稿批次可以试算");
        }
        List<Dtos.SalaryStandard> staff = standardsForScope(batch.payMonth(), batch.scope());
        if (staff.isEmpty()) {
            throw ApiException.bad("当前范围没有有效薪资标准");
        }
        Dtos.PayrollRate rate = rate();
        List<TaxBracket> brackets = loadTaxBrackets();
        Map<String, Dtos.PayrollItem> itemDefs = itemDefs();
        jdbc.update("DELETE FROM payroll_detail_item WHERE detail_id IN " +
                "(SELECT id FROM payroll_detail WHERE batch_id = ?)", id);
        jdbc.update("DELETE FROM payroll_detail WHERE batch_id = ?", id);

        BigDecimal totalGross = ZERO;
        BigDecimal totalSocial = ZERO;
        BigDecimal totalHousing = ZERO;
        BigDecimal totalTax = ZERO;
        BigDecimal totalOther = ZERO;
        BigDecimal totalNet = ZERO;

        for (Dtos.SalaryStandard standard : staff) {
            Dtos.PayrollInputReq input = ensureInput(batch.payMonth(), standard.username());
            AdjustmentSum adjustment = adjustmentSum(batch.payMonth(), standard.username());
            CalcResult result = compute(standard, input, rate, brackets, itemDefs,
                    adjustment.add(), adjustment.deduct());

            jdbc.update("INSERT INTO payroll_detail (batch_id, username, name, user_no, dept, gross, social, housing, " +
                            "tax, other_deduct, net, bank_account, dept_status, calc_time) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '待确认', ?)",
                    id, standard.username(), standard.name(), standard.no(), standard.dept(), result.gross(),
                    result.social(), result.housing(), result.tax(), result.otherDeduct(), result.net(),
                    standard.bankAccount(), now());
            Long detailId = jdbc.queryForObject("SELECT id FROM payroll_detail WHERE batch_id = ? AND username = ? " +
                    "ORDER BY id DESC LIMIT 1", Long.class, id, standard.username());
            if (detailId != null) {
                for (Dtos.PayrollDetailItem item : result.items()) {
                    jdbc.update("INSERT INTO payroll_detail_item (detail_id, code, name, direction, amount, taxable, formula) " +
                                    "VALUES (?, ?, ?, ?, ?, ?, ?)",
                            detailId, item.code(), item.name(), item.direction(), item.amount(), item.taxable(),
                            item.formula());
                }
            }
            totalGross = totalGross.add(result.gross());
            totalSocial = totalSocial.add(result.social());
            totalHousing = totalHousing.add(result.housing());
            totalTax = totalTax.add(result.tax());
            totalOther = totalOther.add(result.otherDeduct());
            totalNet = totalNet.add(result.net());
        }
        jdbc.update("UPDATE payroll_batch SET head_count = ?, total_gross = ?, total_social = ?, total_housing = ?, " +
                        "total_tax = ?, total_other = ?, total_net = ? WHERE id = ?",
                staff.size(), totalGross, totalSocial, totalHousing, totalTax, totalOther, totalNet, id);
        return batch(id);
    }

    public Map<String, Object> batchDetails(String id, CurrentUser user) {
        Dtos.PayrollBatch batch = batch(id);
        boolean readAll = canReadAll(user);
        if (!readAll && !user.perms().contains("payroll.confirm")) {
            throw ApiException.forbidden("当前身份不能查看工资批次");
        }
        if (!readAll && user.dept() != null && !user.dept().equals(batch.scope()) && !"全部".equals(batch.scope())) {
            throw ApiException.forbidden("只能查看本部门工资批次");
        }
        List<Dtos.PayrollDetail> details = details(id, user);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("batch", batch);
        result.put("details", details);
        return result;
    }

    @Transactional
    public Dtos.PayrollBatch submit(String id, CurrentUser user) {
        Dtos.PayrollBatch batch = batch(id);
        if (!"草稿".equals(batch.status())) {
            throw ApiException.bad("只有草稿批次可以提交部门确认");
        }
        if (batch.headCount() == 0) {
            throw ApiException.bad("请先试算，再提交部门确认");
        }
        Integer negative = jdbc.queryForObject("SELECT COUNT(*) FROM payroll_detail WHERE batch_id = ? AND net < 0",
                Integer.class, id);
        if (negative != null && negative > 0) {
            throw ApiException.bad("存在实发为负的明细，请先调整扣款或薪资标准");
        }
        jdbc.update("UPDATE payroll_batch SET status = '待部门确认', submitted_at = ? WHERE id = ?", now(), id);
        addApproval(id, "财务编制", "提交", user.name(), "提交部门确认", null);
        return batch(id);
    }

    @Transactional
    public Dtos.PayrollBatch deptConfirm(String id, String action, String comment, CurrentUser user) {
        Dtos.PayrollBatch batch = batch(id);
        if (!"待部门确认".equals(batch.status())) {
            throw ApiException.bad("当前批次不在待部门确认状态");
        }
        if (!"pass".equals(action) && !"back".equals(action)) {
            throw ApiException.bad("action 只能是 pass 或 back");
        }
        if ("back".equals(action) && (comment == null || comment.isBlank())) {
            throw ApiException.bad("退回时必须填写意见");
        }
        Integer mine = jdbc.queryForObject("SELECT COUNT(*) FROM payroll_detail WHERE batch_id = ? AND dept = ?",
                Integer.class, id, user.dept());
        if (mine == null || mine == 0) {
            throw ApiException.forbidden("只能确认本部门工资明细");
        }
        if ("back".equals(action)) {
            jdbc.update("UPDATE payroll_detail SET dept_status = '待确认', confirmed_by = NULL, confirmed_at = NULL " +
                    "WHERE batch_id = ?", id);
            jdbc.update("UPDATE payroll_batch SET status = '草稿' WHERE id = ?", id);
            addApproval(id, "部门确认", "退回", user.name(), comment, null);
        } else {
            jdbc.update("UPDATE payroll_detail SET dept_status = '已确认', confirmed_by = ?, confirmed_at = ? " +
                    "WHERE batch_id = ? AND dept = ?", user.name(), now(), id, user.dept());
            Integer pending = jdbc.queryForObject("SELECT COUNT(*) FROM payroll_detail WHERE batch_id = ? " +
                    "AND dept_status = '待确认'", Integer.class, id);
            if (pending == null || pending == 0) {
                jdbc.update("UPDATE payroll_batch SET status = '待财务复核' WHERE id = ?", id);
            }
            addApproval(id, "部门确认", "确认", user.name(), comment == null ? "" : comment, null);
        }
        return batch(id);
    }

    @Transactional
    public Dtos.PayrollBatch review(String id, String action, String comment, CurrentUser user) {
        Dtos.PayrollBatch batch = batch(id);
        if (!"待部门确认".equals(batch.status()) && !"待财务复核".equals(batch.status())) {
            throw ApiException.bad("当前批次不在待复核状态");
        }
        if (!"pass".equals(action) && !"back".equals(action)) {
            throw ApiException.bad("action 只能是 pass 或 back");
        }
        if ("back".equals(action) && (comment == null || comment.isBlank())) {
            throw ApiException.bad("退回时必须填写复核意见");
        }
        if ("back".equals(action)) {
            jdbc.update("UPDATE payroll_detail SET dept_status = '待确认', confirmed_by = NULL, confirmed_at = NULL " +
                    "WHERE batch_id = ?", id);
            jdbc.update("UPDATE payroll_batch SET status = '草稿', reviewed_by = NULL, reviewed_at = NULL WHERE id = ?", id);
            addApproval(id, "财务复核", "退回", user.name(), comment, null);
        } else {
            jdbc.update("UPDATE payroll_detail SET dept_status = '财务代确认', confirmed_by = ?, confirmed_at = ? " +
                    "WHERE batch_id = ? AND dept_status = '待确认'", user.name(), now(), id);
            jdbc.update("UPDATE payroll_batch SET status = '已核定', reviewed_by = ?, reviewed_at = ? WHERE id = ?",
                    user.name(), now(), id);
            addApproval(id, "财务复核", "通过", user.name(), comment == null ? "" : comment, null);
        }
        return batch(id);
    }

    @Transactional
    public Dtos.PayrollBatch approveRecord(String id, Dtos.PayrollApproveReq req, CurrentUser user) {
        Dtos.PayrollBatch batch = batch(id);
        if (!"已核定".equals(batch.status())) {
            throw ApiException.bad("只有已核定批次可以登记审批");
        }
        String opinion = req == null || req.opinion() == null || req.opinion().isBlank()
                ? "校领导签批同意" : req.opinion().trim();
        String attachment = req == null ? null : req.attachment();
        jdbc.update("UPDATE payroll_batch SET approved_at = ?, approval_opinion = ?, approval_attachment = ? WHERE id = ?",
                now(), opinion, attachment, id);
        addApproval(id, "校领导审批", "通过", "分管校领导（签批单）", opinion, attachment);
        return batch(id);
    }

    @Transactional
    public Dtos.PayrollBatch pay(String id, CurrentUser user) {
        Dtos.PayrollBatch batch = batch(id);
        if (!"已核定".equals(batch.status())) {
            throw ApiException.bad("只有已核定批次可以发放");
        }
        if (batch.approvedAt() == null || batch.approvedAt().isBlank()) {
            throw ApiException.bad("请先登记校领导审批，再发放");
        }
        List<DetailRow> rows = detailRows(id);
        if (rows.isEmpty()) {
            throw ApiException.bad("批次没有工资明细");
        }
        BigDecimal sum = ZERO;
        for (DetailRow row : rows) {
            sum = sum.add(row.net());
        }
        if (sum.compareTo(batch.totalNet()) != 0) {
            throw ApiException.bad("批次实发合计与明细不一致，禁止发放");
        }
        String paidAt = now();
        for (DetailRow row : rows) {
            List<Dtos.PayrollDetailItem> items = detailItems(row.id());
            BigDecimal basePay = ZERO;
            BigDecimal courseFee = ZERO;
            for (Dtos.PayrollDetailItem item : items) {
                if (List.of("01", "02", "03").contains(item.code())) {
                    basePay = basePay.add(item.amount() == null ? ZERO : item.amount());
                } else if ("05".equals(item.code())) {
                    courseFee = courseFee.add(item.amount() == null ? ZERO : item.amount());
                }
            }
            jdbc.update("DELETE FROM payslip_item WHERE payslip_id IN " +
                    "(SELECT id FROM payslip WHERE username = ? AND pay_month = ?)", row.username(), batch.payMonth());
            jdbc.update("DELETE FROM payslip WHERE username = ? AND pay_month = ?", row.username(), batch.payMonth());
            jdbc.update("INSERT INTO payslip (username, pay_month, batch, gross, social, tax, other, net, paid_at) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    row.username(), batch.payMonth(), batch.batchNo(), row.gross(), row.social().add(row.housing()),
                    row.tax(), row.otherDeduct(), row.net(), paidAt);
            Long payslipId = jdbc.queryForObject("SELECT id FROM payslip WHERE username = ? AND pay_month = ? " +
                    "ORDER BY id DESC LIMIT 1", Long.class, row.username(), batch.payMonth());
            if (payslipId != null) {
                for (Dtos.PayrollDetailItem item : items) {
                    jdbc.update("INSERT INTO payslip_item (payslip_id, code, name, amount) VALUES (?, ?, ?, ?)",
                            payslipId, item.code(), item.name(), item.amount());
                }
            }
            jdbc.update("DELETE FROM fin_payroll WHERE batch_no = ? AND emp_id = ?", batch.batchNo(), row.userNo());
            jdbc.update("INSERT INTO fin_payroll (batch_no, emp_id, base_pay, course_fee, gross_pay, social_insurance, " +
                            "income_tax, other_deduct, net_pay, pay_date, pay_month, pay_status, payslip_status) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '04', '01')",
                    batch.batchNo(), row.userNo(), basePay, courseFee, row.gross(),
                    row.social().add(row.housing()), row.tax(), row.otherDeduct(), row.net(), LocalDate.now(),
                    batch.payMonth());
            jdbc.update("UPDATE payroll_detail SET dept_status = '已发放' WHERE id = ?", row.id());
        }
        jdbc.update("UPDATE payroll_batch SET status = '已发放', paid_at = ? WHERE id = ?", paidAt, id);
        jdbc.update("INSERT INTO payroll_payment (id, batch_id, bank_file, total_count, total_amount, paid_at, receipt_no, status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, '已发放')",
                "PAY" + batch.batchNo(), id, batch.batchNo() + "_bank.csv", rows.size(), batch.totalNet(), paidAt,
                "YH" + batch.payMonth() + String.format("%04d", rows.size()));
        addApproval(id, "发放", "发放", user.name(), "银行代发文件已生成", batch.batchNo() + "_bank.csv");
        return batch(id);
    }

    @Transactional
    public Dtos.PayrollBatch archive(String id, CurrentUser user) {
        Dtos.PayrollBatch batch = batch(id);
        if (!"已发放".equals(batch.status())) {
            throw ApiException.bad("只有已发放批次可以归档");
        }
        jdbc.update("UPDATE payroll_batch SET status = '已归档', archived_at = ? WHERE id = ?", now(), id);
        addApproval(id, "归档", "归档", user.name(), "批次、工资条、银行文件已归档", null);
        return batch(id);
    }

    public Map<String, Object> bankFile(String id) {
        Dtos.PayrollBatch batch = batch(id);
        if (!"已核定".equals(batch.status()) && !"已发放".equals(batch.status()) && !"已归档".equals(batch.status())) {
            throw ApiException.bad("当前批次还不能生成银行代发文件");
        }
        List<DetailRow> rows = detailRows(id);
        StringBuilder csv = new StringBuilder("工号,姓名,银行卡号,实发金额,摘要\r\n");
        for (DetailRow row : rows) {
            csv.append(csv(row.userNo())).append(',').append(csv(row.name())).append(',')
                    .append(csv(row.bankAccount() == null ? "" : row.bankAccount())).append(',')
                    .append(row.net().setScale(2, RoundingMode.HALF_UP).toPlainString()).append(',')
                    .append(csv("工资 " + batch.payMonth())).append("\r\n");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("filename", batch.batchNo() + "_bank.csv");
        result.put("content", csv.toString());
        return result;
    }

    public Map<String, Object> summary(String id) {
        Dtos.PayrollBatch batch = batch(id);
        List<Map<String, Object>> departments = jdbc.query(
                "SELECT dept, COUNT(*) AS headCount, SUM(gross) AS gross, SUM(social) AS social, " +
                        "SUM(housing) AS housing, SUM(tax) AS tax, SUM(other_deduct) AS otherDeduct, SUM(net) AS net " +
                        "FROM payroll_detail WHERE batch_id = ? GROUP BY dept ORDER BY dept",
                (rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("dept", rs.getString("dept"));
                    row.put("headCount", rs.getInt("headCount"));
                    row.put("gross", rs.getBigDecimal("gross"));
                    row.put("social", rs.getBigDecimal("social"));
                    row.put("housing", rs.getBigDecimal("housing"));
                    row.put("tax", rs.getBigDecimal("tax"));
                    row.put("otherDeduct", rs.getBigDecimal("otherDeduct"));
                    row.put("net", rs.getBigDecimal("net"));
                    return row;
                }, id);
        List<Map<String, Object>> items = jdbc.query(
                "SELECT i.code, i.name, i.direction, SUM(i.amount) AS amount FROM payroll_detail_item i " +
                        "JOIN payroll_detail d ON d.id = i.detail_id WHERE d.batch_id = ? " +
                        "GROUP BY i.code, i.name, i.direction ORDER BY i.code",
                (rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("code", rs.getString("code"));
                    row.put("name", rs.getString("name"));
                    row.put("direction", rs.getString("direction"));
                    row.put("amount", rs.getBigDecimal("amount"));
                    return row;
                }, id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("batch", batch);
        result.put("departments", departments);
        result.put("items", items);
        return result;
    }

    public List<Dtos.PayrollDetail> details(String id, CurrentUser user) {
        List<DetailRow> rows = detailRows(id);
        String month = batch(id).payMonth();
        if (!canReadAll(user)) {
            if (user.dept() == null) {
                return List.of();
            }
            rows = rows.stream().filter(r -> user.dept().equals(r.dept())).toList();
        }
        List<Dtos.PayrollDetail> result = new ArrayList<>();
        for (DetailRow row : rows) {
            List<String> warnings = warnings(row, month);
            List<Dtos.PayrollDetailItem> items = detailItems(row.id());
            String bank = canReadAll(user) ? row.bankAccount() : null;
            result.add(new Dtos.PayrollDetail(row.username(), row.name(), row.userNo(), row.dept(), row.gross(),
                    row.social(), row.housing(), row.tax(), row.otherDeduct(), row.net(), row.deptStatus(),
                    row.confirmedBy(), row.confirmedAt(), bank, items, warnings));
        }
        return result;
    }

    // ---------- 调整、异议 ----------

    public List<Dtos.PayrollAdjustment> adjustments() {
        return jdbc.query("SELECT a.id, a.target_month AS targetMonth, a.username, u.name, a.type, a.amount, " +
                        "a.reason, a.status, a.created_by AS createdBy, a.created_at AS createdAt " +
                        "FROM payroll_adjustment a JOIN sys_user u ON u.username = a.username " +
                        "ORDER BY a.created_at DESC",
                new DataClassRowMapper<>(Dtos.PayrollAdjustment.class));
    }

    @Transactional
    public Dtos.PayrollAdjustment createAdjustment(Dtos.PayrollAdjustmentReq req, CurrentUser user) {
        if (req == null || req.username() == null || req.targetMonth() == null) {
            throw ApiException.bad("人员与目标月份不能为空");
        }
        validateMonth(req.targetMonth());
        if (req.amount() == null || req.amount().compareTo(ZERO) <= 0) {
            throw ApiException.bad("调整金额必须大于 0");
        }
        String type = req.type() == null ? "ADD" : req.type().trim().toUpperCase();
        if (!"ADD".equals(type) && !"DEDUCT".equals(type)) {
            throw ApiException.bad("调整类型只能是 ADD 或 DEDUCT");
        }
        String id = "ADJ" + System.currentTimeMillis();
        jdbc.update("INSERT INTO payroll_adjustment (id, target_month, username, type, amount, reason, status, " +
                        "created_by, created_at, approved_by, approved_at) VALUES (?, ?, ?, ?, ?, ?, '已批准', ?, ?, ?, ?)",
                id, req.targetMonth(), req.username(), type, req.amount(), req.reason() == null ? "调整" : req.reason(),
                user.name(), now(), user.name(), now());
        return adjustments().stream().filter(a -> a.id().equals(id)).findFirst()
                .orElseThrow(() -> ApiException.notFound("调整单创建失败"));
    }

    public List<Dtos.PayrollAppeal> appeals(CurrentUser user) {
        String sql = "SELECT a.id, a.username, u.name, a.pay_month AS payMonth, a.reason, a.status, a.reply, " +
                "a.created_at AS createdAt, a.replied_at AS repliedAt FROM payroll_appeal a " +
                "JOIN sys_user u ON u.username = a.username ";
        if (canReadAll(user)) {
            return jdbc.query(sql + "ORDER BY a.created_at DESC", new DataClassRowMapper<>(Dtos.PayrollAppeal.class));
        }
        return jdbc.query(sql + "WHERE a.username = ? ORDER BY a.created_at DESC",
                new DataClassRowMapper<>(Dtos.PayrollAppeal.class), user.userId());
    }

    @Transactional
    public Dtos.PayrollAppeal createAppeal(Dtos.PayrollAppealReq req, CurrentUser user) {
        if (req == null || req.payMonth() == null || req.payMonth().isBlank()) {
            throw ApiException.bad("工资月份不能为空");
        }
        if (req.reason() == null || req.reason().isBlank()) {
            throw ApiException.bad("异议原因不能为空");
        }
        String id = "APL" + System.currentTimeMillis();
        jdbc.update("INSERT INTO payroll_appeal (id, username, pay_month, reason, status, created_at) " +
                "VALUES (?, ?, ?, ?, '待处理', ?)", id, user.userId(), req.payMonth(), req.reason().trim(), now());
        return appeals(user).stream().filter(a -> a.id().equals(id)).findFirst()
                .orElseThrow(() -> ApiException.notFound("异议单创建失败"));
    }

    @Transactional
    public Dtos.PayrollAppeal replyAppeal(String id, String reply, CurrentUser user) {
        if (reply == null || reply.isBlank()) {
            throw ApiException.bad("回复内容不能为空");
        }
        int rows = jdbc.update("UPDATE payroll_appeal SET status = '已回复', reply = ?, replied_at = ? WHERE id = ?",
                reply.trim(), now(), id);
        if (rows == 0) {
            throw ApiException.notFound("异议单不存在");
        }
        return appeals(user).stream().filter(a -> a.id().equals(id)).findFirst()
                .orElseThrow(() -> ApiException.notFound("异议单不存在"));
    }

    // ---------- 计算 ----------

    private List<Dtos.SalaryStandard> standardsForScope(String month, String scope) {
        String monthEnd = YearMonth.parse(month, MONTH_FMT).atEndOfMonth().toString();
        List<Dtos.SalaryStandard> rows = jdbc.query(
                "SELECT s.username, u.name, u.user_no AS no, u.dept, s.grade_level AS gradeLevel, " +
                        "s.base_salary AS baseSalary, " +
                        "s.post_salary AS postSalary, s.grade_salary AS gradeSalary, " +
                        "s.performance_base AS performanceBase, s.hourly_rate AS hourlyRate, s.title_coef AS titleCoef, " +
                        "s.allowance, s.social_base AS socialBase, s.housing_base AS housingBase, " +
                        "s.special_deduction AS specialDeduction, s.bank_account AS bankAccount, " +
                        "s.effective_from AS effectiveFrom, s.status " +
                        "FROM salary_standard s JOIN sys_user u ON u.username = s.username " +
                        "WHERE s.status = '有效' AND s.effective_from <= ? AND (? = '全部' OR u.dept = ?) " +
                        "ORDER BY s.username, s.effective_from DESC",
                new DataClassRowMapper<>(Dtos.SalaryStandard.class), monthEnd, scope, scope);
        Map<String, Dtos.SalaryStandard> latest = new LinkedHashMap<>();
        for (Dtos.SalaryStandard row : rows) {
            latest.putIfAbsent(row.username(), row);
        }
        return new ArrayList<>(latest.values());
    }

    private Dtos.PayrollInputReq ensureInput(String month, String username) {
        List<InputRow> rows = jdbc.query("SELECT attendance_days AS attendanceDays, absence_days AS absenceDays, " +
                        "leave_type AS leaveType, actual_hours AS actualHours, dept_coef AS deptCoef, " +
                        "personal_coef AS personalCoef, other_earn AS otherEarn, other_deduct AS otherDeduct, remark " +
                        "FROM salary_month_input WHERE pay_month = ? AND username = ?",
                new DataClassRowMapper<>(InputRow.class), month, username);
        if (!rows.isEmpty()) {
            InputRow r = rows.get(0);
            return new Dtos.PayrollInputReq(r.attendanceDays(), r.absenceDays(), r.leaveType(), r.actualHours(),
                    r.deptCoef(), r.personalCoef(), r.otherEarn(), r.otherDeduct(), r.remark());
        }
        Dtos.PayrollInputReq defaults = new Dtos.PayrollInputReq(new BigDecimal("21.75"), ZERO, "无", ZERO,
                BigDecimal.ONE, BigDecimal.ONE, ZERO, ZERO, "系统默认");
        jdbc.update("INSERT INTO salary_month_input (pay_month, username, attendance_days, absence_days, leave_type, " +
                        "actual_hours, dept_coef, personal_coef, other_earn, other_deduct, remark) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                month, username, defaults.attendanceDays(), defaults.absenceDays(), defaults.leaveType(),
                defaults.actualHours(), defaults.deptCoef(), defaults.personalCoef(), defaults.otherEarn(),
                defaults.otherDeduct(), defaults.remark());
        return defaults;
    }

    private CalcResult compute(Dtos.SalaryStandard s, Dtos.PayrollInputReq input, Dtos.PayrollRate rate,
                               List<TaxBracket> brackets, Map<String, Dtos.PayrollItem> itemDefs,
                               BigDecimal adjustmentAdd, BigDecimal adjustmentDeduct) {
        BigDecimal base = nz(s.baseSalary());
        BigDecimal post = nz(s.postSalary());
        BigDecimal grade = nz(s.gradeSalary());
        BigDecimal performance = round2(nz(s.performanceBase()).multiply(nz(input.deptCoef()))
                .multiply(nz(input.personalCoef())));
        BigDecimal hourly = round2(nz(input.actualHours()).multiply(nz(s.hourlyRate())).multiply(nz(s.titleCoef())));
        BigDecimal allowance = nz(s.allowance());
        BigDecimal otherEarn = nz(input.otherEarn());
        BigDecimal daily = round2(base.add(post).add(grade).divide(nz(rate.workDays()), 4, RoundingMode.HALF_UP));
        BigDecimal absenceRate = leaveRate(input.leaveType());
        BigDecimal absenceDeduct = round2(daily.multiply(nz(input.absenceDays())).multiply(absenceRate));
        BigDecimal gross = round2(base.add(post).add(grade).add(performance).add(hourly).add(allowance)
                .add(otherEarn).add(nz(adjustmentAdd)).subtract(absenceDeduct));

        BigDecimal rawSocialBase = nz(s.socialBase()).compareTo(ZERO) > 0 ? s.socialBase()
                : base.add(post).add(grade);
        BigDecimal socialBase = clamp(rawSocialBase, rate.socialMin(), rate.socialMax());
        BigDecimal rawHousingBase = nz(s.housingBase()).compareTo(ZERO) > 0 ? s.housingBase()
                : base.add(post).add(grade);
        BigDecimal housingBase = clamp(rawHousingBase, rate.housingMin(), rate.housingMax());
        BigDecimal social = round2(socialBase.multiply(rate.pensionRate().add(rate.medicalRate())
                .add(rate.unemploymentRate())));
        BigDecimal housing = round2(housingBase.multiply(rate.housingRate()));
        BigDecimal taxable = gross.subtract(social).subtract(housing).subtract(nz(rate.taxThreshold()))
                .subtract(nz(s.specialDeduction()));
        if (taxable.compareTo(ZERO) < 0) {
            taxable = ZERO;
        }
        BigDecimal tax = calcTax(taxable, brackets);
        BigDecimal otherDeduct = round2(nz(input.otherDeduct()).add(nz(adjustmentDeduct)));
        BigDecimal net = round2(gross.subtract(social).subtract(housing).subtract(tax).subtract(otherDeduct));

        List<Dtos.PayrollDetailItem> items = new ArrayList<>();
        addItem(items, itemDefs, "01", base, "固定：薪资标准");
        addItem(items, itemDefs, "02", post, "固定：薪资标准");
        addItem(items, itemDefs, "03", grade, "固定：薪资标准");
        addItem(items, itemDefs, "04", performance, "绩效基数×部门系数×个人系数");
        addItem(items, itemDefs, "05", hourly, "实际课时×课时单价×职称系数");
        addItem(items, itemDefs, "06", allowance, "固定：薪资标准");
        addItem(items, itemDefs, "07", otherEarn.add(nz(adjustmentAdd)), "月度入力其他应发 + 补发调整单");
        addItem(items, itemDefs, "08", absenceDeduct.negate(), "日工资×缺勤天数×扣款比例");
        addItem(items, itemDefs, "09", social.negate(), "社保基数×（养老8%+医疗2%+失业0.5%）");
        addItem(items, itemDefs, "10", housing.negate(), "公积金基数×12%");
        addItem(items, itemDefs, "11", tax.negate(), "应纳税所得额×税率-速算扣除数");
        addItem(items, itemDefs, "12", otherDeduct.negate(), "月度入力其他扣款 + 补扣调整单");

        List<String> warnings = new ArrayList<>();
        if (net.compareTo(ZERO) < 0) {
            warnings.add("实发为负，需调整扣款或薪资标准");
        }
        if (row(s.bankAccount()) == null) {
            warnings.add("未维护银行卡号，发放前需补齐");
        }
        if (nz(input.absenceDays()).compareTo(nz(input.attendanceDays())) > 0) {
            warnings.add("缺勤天数大于应出勤天数");
        }
        if (rawSocialBase.compareTo(socialBase) != 0 || rawHousingBase.compareTo(housingBase) != 0) {
            warnings.add("社保/公积金基数已按上下限自动调整");
        }
        return new CalcResult(gross, social, housing, tax, otherDeduct, net, items, warnings);
    }

    private BigDecimal calcTax(BigDecimal taxable, List<TaxBracket> brackets) {
        TaxBracket chosen = brackets.get(brackets.size() - 1);
        for (TaxBracket bracket : brackets) {
            if (taxable.compareTo(bracket.upperLimit()) <= 0) {
                chosen = bracket;
                break;
            }
        }
        BigDecimal tax = taxable.multiply(chosen.rate()).subtract(chosen.quickDeduction());
        if (tax.compareTo(ZERO) < 0) {
            return ZERO;
        }
        return round2(tax);
    }

    private void addItem(List<Dtos.PayrollDetailItem> items, Map<String, Dtos.PayrollItem> defs,
                         String code, BigDecimal amount, String formula) {
        if (amount == null || amount.compareTo(ZERO) == 0) {
            return;
        }
        Dtos.PayrollItem def = defs.get(code);
        String name = def == null ? code : def.name();
        String direction = def == null ? (amount.compareTo(ZERO) > 0 ? "应发" : "代扣") : def.direction();
        boolean taxable = def != null && def.taxable();
        items.add(new Dtos.PayrollDetailItem(code, name, direction, round2(amount), taxable, formula));
    }

    private List<String> warnings(DetailRow row, String month) {
        List<String> warnings = new ArrayList<>();
        if (row.net() != null && row.net().compareTo(ZERO) < 0) {
            warnings.add("实发为负，需调整扣款或薪资标准");
        }
        if (row.bankAccount() == null || row.bankAccount().isBlank()) {
            warnings.add("未维护银行卡号，发放前需补齐");
        }
        List<BigDecimal[]> inputs = jdbc.query("SELECT attendance_days, absence_days FROM salary_month_input " +
                        "WHERE pay_month = ? AND username = ?",
                (rs, i) -> new BigDecimal[]{rs.getBigDecimal("attendance_days"), rs.getBigDecimal("absence_days")},
                month, row.username());
        if (!inputs.isEmpty() && nz(inputs.get(0)[1]).compareTo(nz(inputs.get(0)[0])) > 0) {
            warnings.add("缺勤天数大于应出勤天数");
        }
        return warnings;
    }

    private List<DetailRow> detailRows(String batchId) {
        return jdbc.query("SELECT id, batch_id AS batchId, username, name, user_no AS userNo, dept, gross, social, " +
                        "housing, tax, other_deduct AS otherDeduct, net, bank_account AS bankAccount, " +
                        "dept_status AS deptStatus, confirmed_by AS confirmedBy, confirmed_at AS confirmedAt " +
                        "FROM payroll_detail WHERE batch_id = ? ORDER BY dept, user_no",
                new DataClassRowMapper<>(DetailRow.class), batchId);
    }

    private List<Dtos.PayrollDetailItem> detailItems(Long detailId) {
        return jdbc.query("SELECT code, name, direction, amount, taxable, formula FROM payroll_detail_item " +
                "WHERE detail_id = ? ORDER BY code", new DataClassRowMapper<>(Dtos.PayrollDetailItem.class), detailId);
    }

    private List<TaxBracket> loadTaxBrackets() {
        List<TaxBracket> rows = jdbc.query("SELECT upper_limit AS upperLimit, rate, quick_deduction AS quickDeduction " +
                        "FROM payroll_tax_bracket ORDER BY sort_no",
                new DataClassRowMapper<>(TaxBracket.class));
        if (rows.isEmpty()) {
            throw ApiException.bad("未配置个税级距");
        }
        return rows;
    }

    private Map<String, Dtos.PayrollItem> itemDefs() {
        Map<String, Dtos.PayrollItem> map = new LinkedHashMap<>();
        for (Dtos.PayrollItem item : items()) {
            map.put(item.code(), item);
        }
        return map;
    }

    private AdjustmentSum adjustmentSum(String month, String username) {
        BigDecimal add = ZERO;
        BigDecimal deduct = ZERO;
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT type, SUM(amount) AS amount FROM payroll_adjustment WHERE target_month = ? " +
                        "AND username = ? AND status = '已批准' GROUP BY type",
                (rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("type", rs.getString("type"));
                    row.put("amount", rs.getBigDecimal("amount"));
                    return row;
                }, month, username);
        for (Map<String, Object> row : rows) {
            BigDecimal amount = row.get("amount") == null ? ZERO : (BigDecimal) row.get("amount");
            if ("ADD".equals(row.get("type"))) {
                add = add.add(amount);
            } else if ("DEDUCT".equals(row.get("type"))) {
                deduct = deduct.add(amount);
            }
        }
        return new AdjustmentSum(add, deduct);
    }

    private boolean canReadAll(CurrentUser user) {
        return user.perms().contains("payroll.read.all");
    }

    private BigDecimal leaveRate(String leaveType) {
        if (leaveType == null || leaveType.isBlank() || "无".equals(leaveType)) {
            return BigDecimal.ONE;
        }
        if ("病假".equals(leaveType)) {
            return new BigDecimal("0.5");
        }
        if ("旷工".equals(leaveType)) {
            return new BigDecimal("2");
        }
        return BigDecimal.ONE;
    }

    private BigDecimal clamp(BigDecimal value, BigDecimal min, BigDecimal max) {
        BigDecimal v = nz(value);
        if (min != null && v.compareTo(min) < 0) {
            v = min;
        }
        if (max != null && v.compareTo(max) > 0) {
            v = max;
        }
        return round2(v);
    }

    private BigDecimal nonNegative(BigDecimal value, String label) {
        if (value == null) {
            return ZERO;
        }
        if (value.compareTo(ZERO) < 0) {
            throw ApiException.bad(label + "不能为负数");
        }
        return round2(value);
    }

    private BigDecimal ratePart(BigDecimal value, String label) {
        if (value == null) {
            throw ApiException.bad(label + "不能为空");
        }
        if (value.compareTo(ZERO) < 0 || value.compareTo(BigDecimal.ONE) > 0) {
            throw ApiException.bad(label + "应在 0—1 之间");
        }
        return value;
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    private BigDecimal round2(BigDecimal value) {
        return nz(value).setScale(2, RoundingMode.HALF_UP);
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private void validateMonth(String month) {
        try {
            YearMonth.parse(month, MONTH_FMT);
        } catch (Exception e) {
            throw ApiException.bad("核算月份格式应为 yyyyMM");
        }
    }

    private String now() {
        return LocalDateTime.now().format(MINUTE);
    }

    private void addApproval(String batchId, String node, String action, String operator, String opinion,
                             String attachment) {
        jdbc.update("INSERT INTO payroll_approval (batch_id, node, action, operator, opinion, attachment, acted_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?)",
                batchId, node, action, operator, opinion == null ? "" : opinion, attachment, now());
    }

    private Dtos.PayrollBatch toBatch(BatchRow r) {
        return new Dtos.PayrollBatch(r.id(), r.batchNo(), r.payMonth(), r.scope(), r.status(),
                r.headCount() == null ? 0 : r.headCount(), r.totalGross(), r.totalSocial(), r.totalHousing(),
                r.totalTax(), r.totalOther(), r.totalNet(), r.createdBy(), r.createdAt(), r.submittedAt(),
                r.reviewedBy(), r.reviewedAt(), r.approvedAt(), r.approvalOpinion(), r.approvalAttachment(),
                r.paidAt(), r.archivedAt(), r.remark());
    }

    private String row(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static final String BATCH_SELECT = "SELECT id, batch_no AS batchNo, pay_month AS payMonth, scope, " +
            "status, head_count AS headCount, total_gross AS totalGross, total_social AS totalSocial, " +
            "total_housing AS totalHousing, total_tax AS totalTax, total_other AS totalOther, total_net AS totalNet, " +
            "created_by AS createdBy, created_at AS createdAt, submitted_at AS submittedAt, reviewed_by AS reviewedBy, " +
            "reviewed_at AS reviewedAt, approved_at AS approvedAt, approval_opinion AS approvalOpinion, " +
            "approval_attachment AS approvalAttachment, paid_at AS paidAt, archived_at AS archivedAt, remark " +
            "FROM payroll_batch";

    public record BatchRow(String id, String batchNo, String payMonth, String scope, String status, Integer headCount,
                           BigDecimal totalGross, BigDecimal totalSocial, BigDecimal totalHousing, BigDecimal totalTax,
                           BigDecimal totalOther, BigDecimal totalNet, String createdBy, String createdAt,
                           String submittedAt, String reviewedBy, String reviewedAt, String approvedAt,
                           String approvalOpinion, String approvalAttachment, String paidAt, String archivedAt,
                           String remark) {
    }

    public record DetailRow(Long id, String batchId, String username, String name, String userNo, String dept,
                            BigDecimal gross, BigDecimal social, BigDecimal housing, BigDecimal tax,
                            BigDecimal otherDeduct, BigDecimal net, String bankAccount, String deptStatus,
                            String confirmedBy, String confirmedAt) {
    }

    public record InputRow(BigDecimal attendanceDays, BigDecimal absenceDays, String leaveType,
                           BigDecimal actualHours, BigDecimal deptCoef, BigDecimal personalCoef,
                           BigDecimal otherEarn, BigDecimal otherDeduct, String remark) {
    }

    public record TaxBracket(BigDecimal upperLimit, BigDecimal rate, BigDecimal quickDeduction) {
    }

    private record CalcResult(BigDecimal gross, BigDecimal social, BigDecimal housing, BigDecimal tax,
                              BigDecimal otherDeduct, BigDecimal net,
                              List<Dtos.PayrollDetailItem> items, List<String> warnings) {
    }

    private record AdjustmentSum(BigDecimal add, BigDecimal deduct) {
    }
}
