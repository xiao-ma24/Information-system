package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.auth.CurrentUser;
import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import com.m05.finance.service.PayrollService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payroll")
public class PayrollController {

    private final AuthSupport auth;
    private final PayrollService payroll;

    public PayrollController(AuthSupport auth, PayrollService payroll) {
        this.auth = auth;
        this.payroll = payroll;
    }

    @GetMapping("/items")
    public List<Dtos.PayrollItem> items() {
        auth.require("payroll.read.all");
        return payroll.items();
    }

    @GetMapping("/rate")
    public Map<String, Object> rate() {
        auth.require("payroll.read.all");
        return Map.of("rate", payroll.rate(), "brackets", payroll.taxBrackets());
    }

    @PutMapping("/rate")
    public Dtos.PayrollRate saveRate(@RequestBody Dtos.PayrollRate req) {
        auth.require("payroll.rule");
        return payroll.saveRate(req);
    }

    @GetMapping("/standards")
    public List<Dtos.SalaryStandard> standards() {
        auth.require("payroll.read.all");
        return payroll.standards();
    }

    @GetMapping("/grades")
    public List<Dtos.SalaryGrade> grades() {
        auth.require("payroll.read.all");
        return payroll.grades();
    }

    @PutMapping("/grades/{level}")
    public Dtos.SalaryGrade saveGrade(@PathVariable int level, @RequestBody Dtos.SalaryGrade req) {
        auth.require("payroll.rule");
        return payroll.saveGrade(level, req);
    }

    @PostMapping("/standards")
    public Dtos.SalaryStandard saveStandard(@RequestBody Dtos.SalaryStandardReq req) {
        auth.require("payroll.standard");
        return payroll.saveStandard(req);
    }

    @GetMapping("/batches")
    public List<Dtos.PayrollBatch> batches(@RequestParam(required = false) String status) {
        CurrentUser me = requireAny("payroll.read.all", "payroll.confirm");
        return payroll.batches(status, me);
    }

    @PostMapping("/batches")
    public Dtos.PayrollBatch create(@RequestBody Dtos.PayrollBatchReq req) {
        CurrentUser me = auth.require("payroll.prepare");
        return payroll.createBatch(req, me);
    }

    @GetMapping("/batches/{id}")
    public Map<String, Object> batch(@PathVariable String id) {
        CurrentUser me = requireAny("payroll.read.all", "payroll.confirm");
        return payroll.batchDetails(id, me);
    }

    @PostMapping("/batches/{id}/calculate")
    public Dtos.PayrollBatch calculate(@PathVariable String id) {
        CurrentUser me = auth.require("payroll.prepare");
        return payroll.calculate(id, me);
    }

    @PostMapping("/batches/{id}/submit")
    public Dtos.PayrollBatch submit(@PathVariable String id) {
        CurrentUser me = auth.require("payroll.prepare");
        return payroll.submit(id, me);
    }

    @PostMapping("/batches/{id}/dept-confirm")
    public Dtos.PayrollBatch deptConfirm(@PathVariable String id, @RequestBody Dtos.DecisionReq req) {
        CurrentUser me = auth.require("payroll.confirm");
        if (req == null) {
            throw ApiException.bad("请选择确认或退回");
        }
        return payroll.deptConfirm(id, req.action(), req.comment(), me);
    }

    @PostMapping("/batches/{id}/review")
    public Dtos.PayrollBatch review(@PathVariable String id, @RequestBody Dtos.DecisionReq req) {
        CurrentUser me = auth.require("payroll.review");
        if (req == null) {
            throw ApiException.bad("请选择复核结论");
        }
        return payroll.review(id, req.action(), req.comment(), me);
    }

    @PostMapping("/batches/{id}/approve-record")
    public Dtos.PayrollBatch approveRecord(@PathVariable String id, @RequestBody Dtos.PayrollApproveReq req) {
        CurrentUser me = auth.require("payroll.review");
        return payroll.approveRecord(id, req, me);
    }

    @PostMapping("/batches/{id}/pay")
    public Dtos.PayrollBatch pay(@PathVariable String id) {
        CurrentUser me = auth.require("payroll.pay");
        return payroll.pay(id, me);
    }

    @GetMapping("/batches/{id}/bank-file")
    public Map<String, Object> bankFile(@PathVariable String id) {
        auth.require("payroll.pay");
        return payroll.bankFile(id);
    }

    @PostMapping("/batches/{id}/archive")
    public Dtos.PayrollBatch archive(@PathVariable String id) {
        CurrentUser me = auth.require("payroll.archive");
        return payroll.archive(id, me);
    }

    @GetMapping("/batches/{id}/summary")
    public Map<String, Object> summary(@PathVariable String id) {
        auth.require("payroll.read.all");
        return payroll.summary(id);
    }

    @GetMapping("/adjustments")
    public List<Dtos.PayrollAdjustment> adjustments() {
        auth.require("payroll.read.all");
        return payroll.adjustments();
    }

    @PostMapping("/adjustments")
    public Dtos.PayrollAdjustment createAdjustment(@RequestBody Dtos.PayrollAdjustmentReq req) {
        CurrentUser me = auth.require("payroll.prepare");
        return payroll.createAdjustment(req, me);
    }

    @GetMapping("/appeals")
    public List<Dtos.PayrollAppeal> appeals() {
        CurrentUser me = requireAny("payroll.read.all", "payroll.appeal");
        return payroll.appeals(me);
    }

    @PostMapping("/appeals")
    public Dtos.PayrollAppeal createAppeal(@RequestBody Dtos.PayrollAppealReq req) {
        CurrentUser me = auth.require("payroll.appeal");
        return payroll.createAppeal(req, me);
    }

    @PostMapping("/appeals/{id}/reply")
    public Dtos.PayrollAppeal replyAppeal(@PathVariable String id, @RequestBody Map<String, String> req) {
        CurrentUser me = auth.require("payroll.read.all");
        String reply = req == null ? null : req.get("reply");
        return payroll.replyAppeal(id, reply, me);
    }

    private CurrentUser requireAny(String... perms) {
        CurrentUser me = auth.require();
        for (String perm : perms) {
            if (me.perms().contains(perm)) {
                return me;
            }
        }
        throw ApiException.forbidden("当前身份没有工资核算权限");
    }
}
