package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.auth.CurrentUser;
import com.m05.finance.common.ApiException;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/approvals")
public class ApprovalController {

    private final AuthSupport auth;
    private final FinanceRepository repository;

    public ApprovalController(AuthSupport auth, FinanceRepository repository) {
        this.auth = auth;
        this.repository = repository;
    }

    @GetMapping
    public List<Dtos.Doc> pending() {
        CurrentUser me = auth.require("approve.dept");
        return repository.documentsByDeptAndStatus(me.dept(), "待审核");
    }

    @PostMapping("/{id}/decision")
    public Dtos.Doc decide(@PathVariable String id, @RequestBody Dtos.DecisionReq req) {
        CurrentUser me = auth.require("approve.dept");
        if (req == null || !"pass".equals(req.action()) && !"back".equals(req.action())) {
            throw ApiException.bad("action 只能是 pass 或 back");
        }
        if ("back".equals(req.action()) && (req.comment() == null || req.comment().isBlank())) {
            throw ApiException.bad("退回时必须填写签批意见");
        }
        Dtos.Doc doc = repository.document(id);
        if (me.dept() == null || !me.dept().equals(doc.dept())) {
            throw ApiException.forbidden("只能签批本部门单据");
        }
        String to = "pass".equals(req.action()) ? "已付款" : "已退回";
        return repository.decide(id, "待审核", to, "部门签批", me.name(), req.comment());
    }
}
