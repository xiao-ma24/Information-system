package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.auth.CurrentUser;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import com.m05.finance.service.AnalyticsService;
import com.m05.finance.service.BudgetService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final AuthSupport auth;
    private final FinanceRepository repository;
    private final BudgetService budgetService;
    private final AnalyticsService analytics;

    public DashboardController(AuthSupport auth, FinanceRepository repository, BudgetService budgetService,
                               AnalyticsService analytics) {
        this.auth = auth;
        this.repository = repository;
        this.budgetService = budgetService;
        this.analytics = analytics;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        CurrentUser me = auth.require();
        List<Map<String, Object>> cards = new ArrayList<>();
        List<Map<String, Object>> todos = new ArrayList<>();

        switch (me.role()) {
            case "student" -> {
                List<Dtos.Bill> bills = repository.bills(me.userId(), null);
                List<Dtos.Bill> unpaid = bills.stream().filter(b -> "待缴".equals(b.status())).toList();
                BigDecimal unpaidSum = unpaid.stream().map(Dtos.Bill::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal paidSum = bills.stream().filter(b -> "已缴".equals(b.status()))
                        .map(Dtos.Bill::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
                List<Dtos.Doc> docs = repository.documents(me.userId(), false, null, null);
                cards.add(card("待缴账单", unpaid.size() + " 笔", "合计 " + unpaidSum.toPlainString() + " 元"));
                cards.add(card("我的申请", docs.size() + " 笔", "含奖助与退费"));
                cards.add(card("本学期已缴", paidSum.toPlainString() + " 元", "教材代收费"));
                for (Dtos.Bill bill : unpaid) {
                    Map<String, Object> todo = new LinkedHashMap<>();
                    todo.put("id", bill.id());
                    todo.put("title", bill.item());
                    todo.put("amount", bill.amount());
                    todo.put("due", bill.due());
                    todo.put("kind", "缴费");
                    todos.add(todo);
                }
            }
            case "teacher" -> {
                List<Dtos.Doc> docs = repository.documents(me.userId(), false, "01", null);
                List<Dtos.Payslip> slips = repository.payslips(me.businessId(), null);
                BigDecimal net = slips.isEmpty() ? BigDecimal.ZERO : slips.get(0).net();
                cards.add(card("我的报销单", docs.size() + " 笔", "含在途与已退回"));
                cards.add(card("本月实发", net.toPlainString() + " 元", slips.isEmpty() ? "暂无工资条" : "批次 " + slips.get(0).batch()));
                cards.add(card("待缴账单", "0 笔", "教职工无学生账单"));
                docs.stream().filter(d -> "已退回".equals(d.status())).forEach(d -> {
                    Map<String, Object> todo = new LinkedHashMap<>();
                    todo.put("id", d.id());
                    todo.put("title", "报销单已退回：" + d.summary());
                    todo.put("amount", d.amount());
                    todo.put("due", d.createdAt());
                    todo.put("kind", "退回");
                    todos.add(todo);
                });
            }
            case "dept" -> {
                List<Dtos.Doc> pending = repository.documentsByDeptAndStatus(me.dept(), "待审核");
                List<Dtos.BudgetApplication> budgetPending = budgetService.applications(me, "待审核");
                List<Dtos.Payslip> slips = repository.payslips(me.businessId(), null);
                BigDecimal net = slips.isEmpty() ? BigDecimal.ZERO : slips.get(0).net();
                cards.add(card("待我签批", pending.size() + " 笔", "按金额判断级别"));
                cards.add(card("本月实发", net.toPlainString() + " 元", slips.isEmpty() ? "暂无工资条" : "批次 " + slips.get(0).batch()));
                cards.add(card("部门在途", repository.documentsByDept(me.dept()).size() + " 笔", "报销与奖助"));
                cards.add(card("预算待审", budgetPending.size() + " 笔", "预算账号申请"));
                for (Dtos.Doc doc : pending) {
                    Map<String, Object> todo = new LinkedHashMap<>();
                    todo.put("id", doc.id());
                    todo.put("title", doc.summary());
                    todo.put("amount", doc.amount());
                    todo.put("due", doc.createdAt());
                    todo.put("kind", "签批");
                    todos.add(todo);
                }
                for (Dtos.BudgetApplication app : budgetPending) {
                    Map<String, Object> todo = new LinkedHashMap<>();
                    todo.put("id", app.id());
                    todo.put("title", "预算账号申请：" + app.projectName());
                    todo.put("amount", app.quota());
                    todo.put("due", app.createdAt());
                    todo.put("kind", "预算申请");
                    todos.add(todo);
                }
            }
            default -> {
                List<Dtos.Doc> pending = repository.documentsByStatus("待审核");
                List<Dtos.Recon> recons = repository.recons();
                List<Dtos.Account> accounts = repository.accounts();
                List<Dtos.BudgetApplication> budgetPending = "finance".equals(me.role())
                        ? budgetService.applications(me, "待审核") : List.of();
                long unmatched = recons.stream().filter(r -> !"已匹配".equals(r.result())).count();
                long frozen = accounts.stream().filter(a -> "冻结".equals(a.status())).count();
                Map<String, Object> budgetMap = analytics.budget(0);
                BigDecimal monthUsed = budgetMap.get("currentMonthUsed") instanceof BigDecimal value
                        ? value : BigDecimal.ZERO;
                cards.add(card("待审核", pending.size() + " 笔", "报销与奖助"));
                cards.add(card("待核销到账", unmatched + " 笔", "差异需处理"));
                cards.add(card("预算账号", accounts.size() + " 个",
                        "冻结 " + frozen + " 个" + (budgetPending.isEmpty() ? "" : " · 待审 " + budgetPending.size() + " 笔")));
                cards.add(card("本月预算支出", monthUsed.toPlainString() + " 元",
                        "年度执行率 " + budgetMap.get("executionRate") + "%"));
                cards.add(card("未缴学生", repository.unpaidStudentCount() + " 人", "含学费、住宿费等待缴账单"));
                for (Dtos.Doc doc : pending) {
                    Map<String, Object> todo = new LinkedHashMap<>();
                    todo.put("id", doc.id());
                    todo.put("title", doc.summary());
                    todo.put("amount", doc.amount());
                    todo.put("due", doc.createdAt());
                    todo.put("kind", "审核");
                    todos.add(todo);
                }
                for (Dtos.BudgetApplication app : budgetPending) {
                    Map<String, Object> todo = new LinkedHashMap<>();
                    todo.put("id", app.id());
                    todo.put("title", "预算账号申请：" + app.projectName());
                    todo.put("amount", app.quota());
                    todo.put("due", app.createdAt());
                    todo.put("kind", "预算审核");
                    todos.add(todo);
                }
            }
        }
        return Map.of("cards", cards, "todos", todos);
    }

    private Map<String, Object> card(String label, String value, String hint) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("label", label);
        card.put("value", value);
        card.put("hint", hint);
        return card;
    }
}
