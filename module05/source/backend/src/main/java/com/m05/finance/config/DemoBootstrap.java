package com.m05.finance.config;

import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 首次启动时为预算账号补齐 2025/2026 月度执行数据，保证动态图有历史月份可看。
 * 2026 年按账号当前已用金额拆分到 1—11 月，总额与台账 used 保持一致；
 * 2025 年按同样结构生成历史对比数据，仅用于演示。
 */
@Component
@Profile("!campus")
public class DemoBootstrap implements ApplicationRunner {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final BigDecimal[] WEIGHTS_2026 = new BigDecimal[]{
            new BigDecimal("6"), new BigDecimal("7"), new BigDecimal("8"), new BigDecimal("7"),
            new BigDecimal("8"), new BigDecimal("9"), new BigDecimal("6"), new BigDecimal("7"),
            new BigDecimal("8"), new BigDecimal("9"), new BigDecimal("25")
    };
    private static final BigDecimal[] WEIGHTS_2025 = new BigDecimal[]{
            new BigDecimal("7"), new BigDecimal("7"), new BigDecimal("8"), new BigDecimal("8"),
            new BigDecimal("9"), new BigDecimal("9"), new BigDecimal("7"), new BigDecimal("8"),
            new BigDecimal("8"), new BigDecimal("9"), new BigDecimal("10"), new BigDecimal("10")
    };

    private final JdbcTemplate jdbc;
    private final FinanceRepository repository;

    public DemoBootstrap(JdbcTemplate jdbc, FinanceRepository repository) {
        this.jdbc = jdbc;
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM budget_monthly_usage", Integer.class);
        if (count != null && count > 0) {
            return;
        }
        List<Dtos.Account> accounts = repository.accounts();
        int year = LocalDate.now().getYear();
        for (int index = 0; index < accounts.size(); index++) {
            Dtos.Account account = accounts.get(index);
            BigDecimal used = account.used() == null ? BigDecimal.ZERO : account.used();
            if (used.signum() <= 0) {
                used = (account.quota() == null ? BigDecimal.ZERO : account.quota())
                        .multiply(new BigDecimal("0.18"));
            }
            insertYear(account.code(), year, used, Math.min(LocalDate.now().getMonthValue(), 12),
                    WEIGHTS_2026, index);
            insertYear(account.code(), year - 1, used.multiply(new BigDecimal("0.62")), 12,
                    WEIGHTS_2025, index);
        }
    }

    private void insertYear(String code, int year, BigDecimal total, int months, BigDecimal[] weights, int index) {
        BigDecimal allocated = BigDecimal.ZERO;
        for (int month = 1; month <= months; month++) {
            BigDecimal amount;
            if (month == months) {
                amount = total.subtract(allocated).setScale(2, RoundingMode.HALF_UP);
            } else {
                amount = total.multiply(weights[month - 1]).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
                allocated = allocated.add(amount);
            }
            int docCount = 1 + ((index + month) % 4);
            jdbc.update("INSERT INTO budget_monthly_usage (account_code, usage_month, used_amount, doc_count, updated_at) " +
                            "VALUES (?, ?, ?, ?, ?)",
                    code, year + "-" + String.format("%02d", month), amount, docCount,
                    LocalDateTime.now().format(STAMP));
        }
    }
}
