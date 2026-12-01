package com.m05.finance.service;

import com.m05.finance.auth.CurrentUser;
import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 预算账号建账申请：部门提交、财务审核、审核通过后生成账号并下达额度。 */
@Service
public class BudgetService {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final JdbcTemplate jdbc;

    public BudgetService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Dtos.BudgetApplication> applications(CurrentUser me, String status) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, applicant, applicant_no AS applicantNo, dept, unit, fiscal_year AS fiscalYear, " +
                        "project, project_name AS projectName, quota, approved_quota AS approvedQuota, " +
                        "pre_quota AS preQuota, reason, status, " +
                        "account_code AS accountCode, created_at AS createdAt, reviewed_by AS reviewedBy, " +
                        "reviewed_at AS reviewedAt, review_opinion AS reviewOpinion FROM budget_application ");
        boolean hasWhere = false;
        if ("dept".equals(me.role())) {
            sql.append("WHERE dept = ? ");
            hasWhere = true;
        }
        if (status != null && !status.isBlank()) {
            sql.append(hasWhere ? "AND " : "WHERE ").append("status = ? ");
            hasWhere = true;
        }
        sql.append("ORDER BY created_at DESC, id DESC");

        List<ApplicationRow> rows;
        if (hasWhere && "dept".equals(me.role()) && status != null && !status.isBlank()) {
            rows = jdbc.query(sql.toString(), new DataClassRowMapper<>(ApplicationRow.class), me.dept(), status);
        } else if (hasWhere && "dept".equals(me.role())) {
            rows = jdbc.query(sql.toString(), new DataClassRowMapper<>(ApplicationRow.class), me.dept());
        } else if (hasWhere) {
            rows = jdbc.query(sql.toString(), new DataClassRowMapper<>(ApplicationRow.class), status);
        } else {
            rows = jdbc.query(sql.toString(), new DataClassRowMapper<>(ApplicationRow.class));
        }
        List<Dtos.BudgetApplication> result = new ArrayList<>();
        for (ApplicationRow row : rows) {
            result.add(toApplication(row));
        }
        return result;
    }

    public int pendingCount(CurrentUser me) {
        if ("dept".equals(me.role())) {
            Integer count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM budget_application WHERE dept = ? AND status = '待审核'",
                    Integer.class, me.dept());
            return count == null ? 0 : count;
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM budget_application WHERE status = '待审核'", Integer.class);
        return count == null ? 0 : count;
    }

    /** 部门申报页读取本单位的财务预额度；未设置时返回 null。 */
    public Dtos.BudgetPrequota prequota(CurrentUser me, int year, String project) {
        if (me.dept() == null || me.dept().isBlank()) {
            throw ApiException.bad("当前账号未配置部门，不能读取预额度");
        }
        String normalized = normalizeProject(project);
        PrequotaRow row = findPrequotaRow(me.dept().trim(), year, normalized);
        return row == null ? null : toPrequota(row);
    }

    /** 财务端查看已设置的部门预额度。 */
    public List<Dtos.BudgetPrequota> prequotas(CurrentUser me, Integer year) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, unit, fiscal_year AS fiscalYear, project, project_name AS projectName, " +
                        "pre_quota AS preQuota, remark, set_by AS setBy, set_at AS setAt " +
                        "FROM m05_budget_prequota ");
        List<Object> args = new ArrayList<>();
        if (year != null) {
            sql.append("WHERE fiscal_year = ? ");
            args.add(year);
        }
        sql.append("ORDER BY fiscal_year DESC, unit, project");
        List<PrequotaRow> rows = jdbc.query(sql.toString(), new DataClassRowMapper<>(PrequotaRow.class),
                args.toArray());
        List<Dtos.BudgetPrequota> result = new ArrayList<>();
        for (PrequotaRow row : rows) {
            result.add(toPrequota(row));
        }
        return result;
    }

    /** 财务人员新增或修改某单位某年度某项目的预额度。 */
    @Transactional
    public Dtos.BudgetPrequota savePrequota(CurrentUser me, Dtos.BudgetPrequotaReq req) {
        if (req == null) {
            throw ApiException.bad("请填写预额度");
        }
        String unit = req.unit() == null ? "" : req.unit().trim();
        if (unit.isBlank()) {
            throw ApiException.bad("请填写使用单位");
        }
        if (unit.length() > 64) {
            throw ApiException.bad("使用单位不能超过 64 个字符");
        }
        int year = req.year() == null ? Year.now().getValue() + 1 : req.year();
        if (year < Year.now().getValue()) {
            throw ApiException.bad("预算年度不能早于当前年度");
        }
        String project = normalizeProject(req.project());
        String projectName = req.projectName() == null ? "" : req.projectName().trim();
        if (projectName.isBlank()) {
            throw ApiException.bad("请填写项目名称");
        }
        if (projectName.length() > 80) {
            throw ApiException.bad("项目名称不能超过 80 个字符");
        }
        BigDecimal preQuota = req.preQuota() == null ? BigDecimal.ZERO : req.preQuota();
        if (preQuota.signum() < 0) {
            throw ApiException.bad("预额度不得为负数");
        }
        preQuota = preQuota.setScale(2, RoundingMode.HALF_UP);
        String remark = req.remark() == null ? "" : req.remark().trim();
        if (remark.length() > 200) {
            throw ApiException.bad("备注不能超过 200 个字符");
        }

        Integer overPending = jdbc.queryForObject(
                "SELECT COUNT(*) FROM budget_application WHERE unit = ? AND fiscal_year = ? AND project = ? " +
                        "AND status = '待审核' AND quota > ?",
                Integer.class, unit, year, project, preQuota);
        if (overPending != null && overPending > 0) {
            throw ApiException.bad("该单位该年度该项目已有申请额度高于新预额度，请先退回或调整后再改");
        }

        PrequotaRow existing = findPrequotaRow(unit, year, project);
        if (existing == null) {
            jdbc.update("INSERT INTO m05_budget_prequota (unit, fiscal_year, project, project_name, pre_quota, " +
                            "remark, set_by, set_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    unit, year, project, projectName, preQuota, remark, me.name(), now());
        } else {
            jdbc.update("UPDATE m05_budget_prequota SET project_name = ?, pre_quota = ?, remark = ?, " +
                            "set_by = ?, set_at = ? WHERE id = ?",
                    projectName, preQuota, remark, me.name(), now(), existing.id());
        }
        // 已提交申请保留的是提交时的快照；预额度调整后同步刷新，保证财务审核看到的限额一致。
        jdbc.update("UPDATE m05_budget_apply_ext SET pre_quota = ? WHERE unit = ? AND fiscal_year = ? AND project = ?",
                preQuota, unit, year, project);
        PrequotaRow saved = findPrequotaRow(unit, year, project);
        return toPrequota(saved);
    }

    @Transactional
    public Dtos.BudgetApplication create(CurrentUser me, Dtos.BudgetApplicationReq req) {
        if (req == null) {
            throw ApiException.bad("请填写建账申请");
        }
        if (me.dept() == null || me.dept().isBlank()) {
            throw ApiException.bad("当前账号未配置部门，不能申请预算账号");
        }
        String project = req.project() == null ? "" : req.project().trim();
        if (!project.matches("\\d{1,4}")) {
            throw ApiException.bad("项目码应为 1—4 位数字");
        }
        if (project.length() == 1) {
            project = "0" + project;
        }
        String projectName = req.projectName() == null ? "" : req.projectName().trim();
        if (projectName.isBlank()) {
            throw ApiException.bad("请填写项目名称");
        }
        if (projectName.length() > 80) {
            throw ApiException.bad("项目名称不能超过 80 个字符");
        }
        String reason = req.reason() == null ? "" : req.reason().trim();
        if (reason.isBlank()) {
            throw ApiException.bad("请填写申请理由");
        }
        if (reason.length() > 200) {
            throw ApiException.bad("申请理由不能超过 200 个字符");
        }
        int year = req.year() == null ? Year.now().getValue() + 1 : req.year();
        if (year < Year.now().getValue()) {
            throw ApiException.bad("预算年度不能早于当前年度");
        }
        BigDecimal quota = req.quota() == null ? BigDecimal.ZERO : req.quota();
        if (quota.signum() < 0) {
            throw ApiException.bad("申请额度不得为负数");
        }
        quota = quota.setScale(2, RoundingMode.HALF_UP);

        String unit = me.dept().trim();
        PrequotaRow prequota = findPrequotaRow(unit, year, project);
        if (prequota == null) {
            throw ApiException.bad("该单位该年度该项目尚未设置财务预额度，请联系财务人员设置后再申报");
        }
        BigDecimal preQuota = prequota.preQuota();
        if (quota.compareTo(preQuota) > 0) {
            throw ApiException.bad("申请额度不能超过财务预额度 " + preQuota.toPlainString() + " 元");
        }
        if (pendingExists(unit, year, project)) {
            throw ApiException.bad("该单位该年度该项目已有待审核申请");
        }
        if (accountExists(unit, year, project)) {
            throw ApiException.bad("该单位该年度该项目已建账");
        }

        String id = nextApplicationId();
        jdbc.update("INSERT INTO fin_budget_apply (apply_no, apply_amount, approved_amount, apply_date, approve_status, " +
                        "auditor, dept_code) VALUES (?, ?, NULL, ?, '01', NULL, ?)",
                id, quota, LocalDate.now(), me.dept());
        jdbc.update("INSERT INTO m05_budget_apply_ext (apply_no, applicant_user, applicant, applicant_no, unit, " +
                        "fiscal_year, project, project_name, pre_quota, reason, account_code, created_at, reviewed_at, " +
                        "review_opinion) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, NULL, NULL)",
                id, me.userId(), me.name(), me.businessId(), unit, year, project, projectName, preQuota, reason, now());
        addHistory(id, "提交申请", me.name(), "");
        return find(id);
    }

    @Transactional
    public Dtos.BudgetApplication review(CurrentUser me, String id, Dtos.BudgetReviewReq req) {
        if (req == null || req.action() == null || req.action().isBlank()) {
            throw ApiException.bad("请选择审核结论");
        }
        ApplicationRow app = findRow(id);
        if (!"待审核".equals(app.status())) {
            throw ApiException.bad("该申请已审核，不能重复处理");
        }
        String opinion = req.opinion() == null ? "" : req.opinion().trim();
        if (opinion.length() > 200) {
            throw ApiException.bad("审核意见不能超过 200 个字符");
        }
        BigDecimal approvedQuota = req.approvedQuota() == null ? app.quota() : req.approvedQuota();
        if (approvedQuota.signum() < 0) {
            throw ApiException.bad("核定额度不得为负数");
        }
        approvedQuota = approvedQuota.setScale(2, RoundingMode.HALF_UP);

        if ("back".equals(req.action())) {
            if (opinion.isBlank()) {
                throw ApiException.bad("退回时必须填写审核意见");
            }
            jdbc.update("UPDATE fin_budget_apply SET approve_status = '03', auditor = ? WHERE apply_no = ?",
                    me.userId(), id);
            jdbc.update("UPDATE m05_budget_apply_ext SET reviewed_at = ?, review_opinion = ? WHERE apply_no = ?",
                    now(), opinion, id);
            addHistory(id, "财务审核", me.name(), opinion);
            return find(id);
        }
        if (!"pass".equals(req.action())) {
            throw ApiException.bad("审核结论只能是 pass 或 back");
        }
        if (app.fiscalYear() < Year.now().getValue()) {
            throw ApiException.bad("预算年度不能早于当前年度");
        }
        if (app.preQuota() != null && approvedQuota.compareTo(app.preQuota()) > 0) {
            throw ApiException.bad("核定额度不能超过财务预额度 " + app.preQuota().toPlainString() + " 元");
        }
        if (accountExists(app.unit(), app.fiscalYear(), app.project())) {
            throw ApiException.bad("该单位该年度该项目已建账，不能重复生成账号");
        }

        String accountCode = createAccount(app, approvedQuota);
        String finalOpinion = opinion.isBlank() ? "同意建账" : opinion;
        if (approvedQuota.compareTo(app.quota()) != 0) {
            finalOpinion = finalOpinion + "；核定额度由 " + app.quota().toPlainString() + " 元调整为 "
                    + approvedQuota.toPlainString() + " 元";
        }
        jdbc.update("UPDATE fin_budget_apply SET approve_status = '02', approved_amount = ?, auditor = ? " +
                        "WHERE apply_no = ?", approvedQuota, me.userId(), id);
        jdbc.update("UPDATE m05_budget_apply_ext SET account_code = ?, reviewed_at = ?, review_opinion = ? " +
                        "WHERE apply_no = ?", accountCode, now(), finalOpinion, id);
        addHistory(id, "财务审核", me.name(), finalOpinion);
        addHistory(id, "建账完成", me.name(), "生成预算账号 " + accountCode);
        return find(id);
    }

    private String createAccount(ApplicationRow app, BigDecimal approvedQuota) {
        String unitCode = unitCode(app.unit());
        String prefix = "YS" + app.fiscalYear() + unitCode;
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM budget_account WHERE code LIKE ?",
                Integer.class, prefix + "%");
        int seq = (count == null ? 0 : count) + 1;
        String code = prefix + String.format("%04d", seq);
        while (existsCode(code)) {
            seq++;
            code = prefix + String.format("%04d", seq);
        }
        if (code.length() != 16) {
            throw ApiException.bad("预算账号编码生成失败，请检查单位编码段配置");
        }
        ensureProject(app.project(), app.projectName(), app.unit());
        String accountStatus = approvedQuota.signum() == 0 ? "02" : "01";
        jdbc.update("INSERT INTO fin_budget_account (account_no, fiscal_year, project_id, unit_code, account_status, " +
                        "open_date, operator, permission_level) VALUES (?, ?, ?, ?, ?, ?, '系统', '部门')",
                code, app.fiscalYear(), app.project(), app.unit(), accountStatus, LocalDate.now());
        jdbc.update("INSERT INTO fin_quota (quota_id, account_no, total_amount, occupied_amount, frozen_amount, " +
                        "available_amount) VALUES (?, ?, ?, 0.00, 0.00, ?)",
                "Q" + code, code, approvedQuota, approvedQuota);
        return code;
    }

    /** 新项目首次建账时补建项目主数据；DMS 已有 rsr_project/项目主数据时不会重复插入。 */
    private void ensureProject(String project, String projectName, String unit) {
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM fin_fund_project WHERE project_id = ?", Integer.class, project);
        if (exists != null && exists > 0) {
            return;
        }
        Integer ext = jdbc.queryForObject(
                "SELECT COUNT(*) FROM rsr_project WHERE project_id = ?", Integer.class, project);
        if (ext == null || ext == 0) {
            jdbc.update("INSERT INTO rsr_project (project_id) VALUES (?)", project);
        }
        jdbc.update("INSERT INTO fin_fund_project (project_id, project_name, dept_code, control_mode, " +
                        "project_status, begin_date, end_date) VALUES (?, ?, ?, '02', '00', ?, NULL)",
                project, projectName, unit, LocalDate.now());
    }

    private String unitCode(String unit) {
        List<String> codes = jdbc.queryForList(
                "SELECT code FROM budget_account WHERE unit = ? AND LENGTH(code) = 16 ORDER BY code",
                String.class, unit);
        if (codes.isEmpty()) {
            throw ApiException.bad("该单位尚未配置预算账号编码段，无法生成账号");
        }
        return codes.get(0).substring(6, 12);
    }

    private boolean existsCode(String code) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM budget_account WHERE code = ?",
                Integer.class, code);
        return count != null && count > 0;
    }

    private boolean accountExists(String unit, int fiscalYear, String project) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM budget_account WHERE unit = ? AND project = ? AND code LIKE ?",
                Integer.class, unit, project, "YS" + fiscalYear + "%");
        return count != null && count > 0;
    }

    private boolean pendingExists(String unit, int fiscalYear, String project) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM budget_application WHERE unit = ? AND fiscal_year = ? AND project = ? " +
                        "AND status = '待审核'",
                Integer.class, unit, fiscalYear, project);
        return count != null && count > 0;
    }

    private PrequotaRow findPrequotaRow(String unit, int fiscalYear, String project) {
        List<PrequotaRow> rows = jdbc.query(
                "SELECT id, unit, fiscal_year AS fiscalYear, project, project_name AS projectName, " +
                        "pre_quota AS preQuota, remark, set_by AS setBy, set_at AS setAt " +
                        "FROM m05_budget_prequota WHERE unit = ? AND fiscal_year = ? AND project = ?",
                new DataClassRowMapper<>(PrequotaRow.class), unit, fiscalYear, project);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Dtos.BudgetPrequota toPrequota(PrequotaRow row) {
        if (row == null) {
            return null;
        }
        return new Dtos.BudgetPrequota(row.id(), row.unit(), row.fiscalYear(), row.project(), row.projectName(),
                row.preQuota(), row.remark(), row.setBy(), row.setAt());
    }

    private String normalizeProject(String project) {
        String value = project == null ? "" : project.trim();
        if (!value.matches("\\d{1,4}")) {
            throw ApiException.bad("项目码应为 1—4 位数字");
        }
        return value.length() == 1 ? "0" + value : value;
    }

    private String nextApplicationId() {
        String year = String.valueOf(Year.now().getValue());
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM budget_application WHERE id LIKE ?", Integer.class, "BA" + year + "%");
        int seq = (count == null ? 0 : count) + 1;
        return "BA" + year + String.format("%08d", seq);
    }

    private Dtos.BudgetApplication find(String id) {
        return toApplication(findRow(id));
    }

    private ApplicationRow findRow(String id) {
        List<ApplicationRow> rows = jdbc.query(
                "SELECT id, applicant, applicant_no AS applicantNo, dept, unit, fiscal_year AS fiscalYear, " +
                        "project, project_name AS projectName, quota, approved_quota AS approvedQuota, " +
                        "pre_quota AS preQuota, reason, status, " +
                        "account_code AS accountCode, created_at AS createdAt, reviewed_by AS reviewedBy, " +
                        "reviewed_at AS reviewedAt, review_opinion AS reviewOpinion FROM budget_application WHERE id = ?",
                new DataClassRowMapper<>(ApplicationRow.class), id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("预算账号申请不存在");
        }
        return rows.get(0);
    }

    private Dtos.BudgetApplication toApplication(ApplicationRow row) {
        List<Dtos.BudgetApplicationEvent> history = jdbc.query(
                "SELECT node, `operator` AS `by`, happened_at AS `time`, opinion FROM budget_application_history " +
                        "WHERE application_id = ? ORDER BY happened_at",
                new DataClassRowMapper<>(Dtos.BudgetApplicationEvent.class), row.id());
        return new Dtos.BudgetApplication(row.id(), row.applicant(), row.applicantNo(), row.dept(), row.unit(),
                row.fiscalYear(), row.project(), row.projectName(), row.quota(), row.approvedQuota(), row.preQuota(),
                row.reason(), row.status(), row.accountCode(), row.createdAt(), row.reviewedBy(), row.reviewedAt(),
                row.reviewOpinion(), history);
    }

    private void addHistory(String applicationId, String node, String operator, String opinion) {
        String statusId = "BS" + UUID.randomUUID().toString().replace("-", "").substring(0, 32);
        jdbc.update("INSERT INTO fin_biz_status (status_id, biz_no, biz_type, node_name, handler, handle_time, " +
                        "opinion, status_flag, writeback_flag) VALUES (?, ?, 'budget_apply', ?, ?, ?, ?, 1, 0)",
                statusId, applicationId, node, operator, LocalDateTime.now(), opinion == null ? "" : opinion);
    }

    private String now() {
        return LocalDateTime.now().format(MINUTE);
    }

    public record ApplicationRow(String id, String applicant, String applicantNo, String dept, String unit,
                                 int fiscalYear, String project, String projectName, BigDecimal quota,
                                 BigDecimal approvedQuota, BigDecimal preQuota, String reason,
                                 String status, String accountCode, String createdAt, String reviewedBy,
                                 String reviewedAt, String reviewOpinion) {
    }

    public record PrequotaRow(Long id, String unit, int fiscalYear, String project, String projectName,
                              BigDecimal preQuota, String remark, String setBy, String setAt) {
    }
}
