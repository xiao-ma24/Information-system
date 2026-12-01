package com.m05.finance.service;

import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 预算月度执行分析：以 budget_monthly_usage 为事实表，按账号、月份汇总。
 * 审核通过时调用 recordUsage 写入当月，因此前端轮询可以看到曲线实时变化。
 */
@Service
public class AnalyticsService {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final JdbcTemplate jdbc;
    private final FinanceRepository accounts;

    public AnalyticsService(JdbcTemplate jdbc, FinanceRepository accounts) {
        this.jdbc = jdbc;
        this.accounts = accounts;
    }

    public Map<String, Object> budget(int requestedYear) {
        int year = requestedYear > 0 ? requestedYear : LocalDate.now().getYear();
        List<Dtos.Account> accountList = accounts.accounts();
        BigDecimal totalQuota = accountList.stream()
                .map(a -> nz(a.quota())).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<UsageRow> usageRows = jdbc.query(
                "SELECT account_code AS accountCode, usage_month AS usageMonth, used_amount AS usedAmount, " +
                        "doc_count AS docCount FROM budget_monthly_usage WHERE usage_month LIKE ?",
                (rs, i) -> new UsageRow(rs.getString("accountCode"), rs.getString("usageMonth"),
                        rs.getBigDecimal("usedAmount"), rs.getInt("docCount")),
                String.valueOf(year) + "-%");

        List<Map<String, Object>> months = new ArrayList<>();
        BigDecimal yearUsed = BigDecimal.ZERO;
        int currentMonthUsedCount = 0;
        BigDecimal currentMonthUsed = BigDecimal.ZERO;
        BigDecimal lastMonthUsed = BigDecimal.ZERO;
        int currentMonth = year == LocalDate.now().getYear() ? LocalDate.now().getMonthValue() : 12;
        for (int month = 1; month <= 12; month++) {
            String key = year + "-" + String.format("%02d", month);
            BigDecimal used = BigDecimal.ZERO;
            int docCount = 0;
            for (UsageRow row : usageRows) {
                if (key.equals(row.usageMonth())) {
                    used = used.add(nz(row.usedAmount()));
                    docCount += row.docCount();
                }
            }
            yearUsed = yearUsed.add(used);
            if (month == currentMonth) {
                currentMonthUsed = used;
                currentMonthUsedCount = docCount;
            }
            if (month == currentMonth - 1) {
                lastMonthUsed = used;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("month", month);
            item.put("label", month + "月");
            item.put("used", used);
            item.put("docCount", docCount);
            item.put("isCurrent", month == currentMonth);
            item.put("isFuture", year == LocalDate.now().getYear() && month > currentMonth);
            months.add(item);
        }

        // 账号维度月度序列，用于前端按账号切换和小型趋势条
        List<Map<String, Object>> accountSeries = new ArrayList<>();
        for (Dtos.Account account : accountList) {
            List<Map<String, Object>> series = new ArrayList<>();
            BigDecimal accountYearUsed = BigDecimal.ZERO;
            for (int month = 1; month <= 12; month++) {
                String key = year + "-" + String.format("%02d", month);
                BigDecimal used = usageRows.stream()
                        .filter(r -> account.code().equals(r.accountCode()) && key.equals(r.usageMonth()))
                        .map(r -> nz(r.usedAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
                accountYearUsed = accountYearUsed.add(used);
                Map<String, Object> point = new LinkedHashMap<>();
                point.put("month", month);
                point.put("used", used);
                series.add(point);
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("code", account.code());
            row.put("unit", account.unit());
            row.put("project", account.project());
            row.put("quota", nz(account.quota()));
            row.put("used", nz(account.used()));
            row.put("balance", nz(account.balance()));
            row.put("status", account.status());
            row.put("yearUsed", accountYearUsed);
            row.put("rate", rate(nz(account.used()), nz(account.quota())));
            row.put("months", series);
            accountSeries.add(row);
        }

        BigDecimal momRate = lastMonthUsed.signum() == 0 ? BigDecimal.ZERO
                : currentMonthUsed.subtract(lastMonthUsed)
                        .multiply(new BigDecimal("100"))
                        .divide(lastMonthUsed, 1, RoundingMode.HALF_UP);
        List<String> stamps = jdbc.queryForList(
                "SELECT updated_at FROM budget_monthly_usage WHERE usage_month LIKE ? ORDER BY updated_at DESC",
                String.class, String.valueOf(year) + "-%");
        String latest = stamps.isEmpty() ? now() : stamps.get(0);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("year", year);
        result.put("years", years());
        result.put("isCurrentYear", year == LocalDate.now().getYear());
        result.put("totalQuota", totalQuota);
        result.put("yearUsed", yearUsed);
        result.put("executionRate", rate(yearUsed, totalQuota));
        result.put("currentMonth", currentMonth);
        result.put("currentMonthUsed", currentMonthUsed);
        result.put("currentMonthDocCount", currentMonthUsedCount);
        result.put("lastMonthUsed", lastMonthUsed);
        result.put("momRate", momRate);
        result.put("updatedAt", latest);
        result.put("months", months);
        result.put("accounts", accountSeries);
        return result;
    }

    public List<Integer> years() {
        List<Integer> years = jdbc.query(
                "SELECT DISTINCT SUBSTRING(usage_month, 1, 4) AS y FROM budget_monthly_usage ORDER BY y",
                (rs, i) -> rs.getInt("y"));
        if (years.isEmpty()) {
            years = new ArrayList<>(List.of(LocalDate.now().getYear()));
        }
        int current = LocalDate.now().getYear();
        if (!years.contains(current)) {
            years.add(current);
        }
        years.sort(Integer::compareTo);
        return years;
    }

    /** 审核通过后把本次金额计入当月；同时更新预算账号已用与结存。 */
    @Transactional
    public void recordUsage(String accountCode, BigDecimal amount) {
        if (accountCode == null || accountCode.isBlank() || amount == null || amount.signum() <= 0) {
            return;
        }
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String stamp = now();
        int updated = jdbc.update(
                "UPDATE budget_monthly_usage SET used_amount = used_amount + ?, doc_count = doc_count + 1, " +
                        "updated_at = ? WHERE account_code = ? AND usage_month = ?",
                amount, stamp, accountCode, month);
        if (updated == 0) {
            jdbc.update("INSERT INTO budget_monthly_usage (account_code, usage_month, used_amount, doc_count, updated_at) " +
                            "VALUES (?, ?, ?, 1, ?)", accountCode, month, amount, stamp);
        }
        jdbc.update("UPDATE fin_quota SET occupied_amount = occupied_amount + ?, " +
                        "available_amount = available_amount - ? WHERE account_no = ?",
                amount, amount, accountCode);
    }

    public String now() {
        return LocalDateTime.now().format(MINUTE);
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal rate(BigDecimal used, BigDecimal quota) {
        if (quota == null || quota.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return used.multiply(new BigDecimal("100")).divide(quota, 1, RoundingMode.HALF_UP);
    }

    private record UsageRow(String accountCode, String usageMonth, BigDecimal usedAmount, int docCount) {
    }
}
