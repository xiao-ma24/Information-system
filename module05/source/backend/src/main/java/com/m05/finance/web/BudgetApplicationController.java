package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.auth.CurrentUser;
import com.m05.finance.dto.Dtos;
import com.m05.finance.service.BudgetService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 预算账号建账申请与财务审核。 */
@RestController
@RequestMapping("/api/ledger")
public class BudgetApplicationController {

    private final AuthSupport auth;
    private final BudgetService budgetService;

    public BudgetApplicationController(AuthSupport auth, BudgetService budgetService) {
        this.auth = auth;
        this.budgetService = budgetService;
    }

    @GetMapping("/applications")
    public List<Dtos.BudgetApplication> applications(@RequestParam(required = false) String status) {
        CurrentUser me = auth.requireAny("ledger.apply", "ledger.review", "ledger.read");
        return budgetService.applications(me, status);
    }

    @PostMapping("/applications")
    public Dtos.BudgetApplication create(@RequestBody Dtos.BudgetApplicationReq req) {
        CurrentUser me = auth.require("ledger.apply");
        return budgetService.create(me, req);
    }

    /** 部门申报页读取本单位的财务预额度；未设置时返回 null。 */
    @GetMapping("/prequota")
    public Dtos.BudgetPrequota prequota(@RequestParam int year, @RequestParam String project) {
        CurrentUser me = auth.requireAny("ledger.apply", "ledger.review", "ledger.read");
        return budgetService.prequota(me, year, project);
    }

    /** 财务端查看已设置的部门预额度。 */
    @GetMapping("/prequotas")
    public List<Dtos.BudgetPrequota> prequotas(@RequestParam(required = false) Integer year) {
        CurrentUser me = auth.require("ledger.review");
        return budgetService.prequotas(me, year);
    }

    /** 财务人员新增或修改预额度。 */
    @PostMapping("/prequotas")
    public Dtos.BudgetPrequota savePrequota(@RequestBody Dtos.BudgetPrequotaReq req) {
        CurrentUser me = auth.require("ledger.review");
        return budgetService.savePrequota(me, req);
    }

    @PostMapping("/applications/{id}/review")
    public Dtos.BudgetApplication review(@PathVariable String id, @RequestBody Dtos.BudgetReviewReq req) {
        CurrentUser me = auth.require("ledger.review");
        return budgetService.review(me, id, req);
    }
}
