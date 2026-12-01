package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.auth.CurrentUser;
import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import com.m05.finance.service.AnalyticsService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final AuthSupport auth;
    private final FinanceRepository repository;
    private final AnalyticsService analytics;

    public ReviewController(AuthSupport auth, FinanceRepository repository, AnalyticsService analytics) {
        this.auth = auth;
        this.repository = repository;
        this.analytics = analytics;
    }

    @GetMapping
    public List<Dtos.Doc> pending() {
        auth.require("review.finance");
        return repository.documentsByStatus("待审核");
    }

    @GetMapping("/{id}/budget-check")
    public Dtos.BudgetCheck budgetCheck(@PathVariable String id) {
        auth.require("review.finance");
        return repository.budgetCheck(id);
    }

    @PostMapping("/{id}/decision")
    public Dtos.Doc decide(@PathVariable String id, @RequestBody Dtos.DecisionReq req) {
        CurrentUser me = auth.require("review.finance");
        if (req == null || !"pass".equals(req.action()) && !"back".equals(req.action())) {
            throw ApiException.bad("action 只能是 pass 或 back");
        }
        if ("back".equals(req.action()) && (req.comment() == null || req.comment().isBlank())) {
            throw ApiException.bad("退回时必须填写审核意见");
        }
        Dtos.Doc doc = repository.document(id);
        String to = "pass".equals(req.action()) ? "待制单" : "已退回";
        Dtos.Doc result = repository.decide(id, "待审核", to, "财务审核", me.name(), req.comment());
        if ("pass".equals(req.action())) {
            analytics.recordUsage(doc.account(), doc.amount());
        }
        return result;
    }
}
