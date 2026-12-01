package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
import com.m05.finance.auth.CurrentUser;
import com.m05.finance.dto.Dtos;
import com.m05.finance.repo.FinanceRepository;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class BillController {

    private final AuthSupport auth;
    private final FinanceRepository repository;

    public BillController(AuthSupport auth, FinanceRepository repository) {
        this.auth = auth;
        this.repository = repository;
    }

    @GetMapping("/bills")
    public List<Dtos.Bill> bills(@RequestParam(required = false) String status) {
        CurrentUser me = auth.require("bill.pay");
        return repository.bills(me.userId(), status);
    }

    @PostMapping("/bills/{id}/pay")
    public Map<String, Object> pay(@PathVariable String id, @RequestBody(required = false) Dtos.PayReq req) {
        CurrentUser me = auth.require("bill.pay");
        String channel = req == null || req.channel() == null ? "线上支付" : req.channel();
        String payNo = repository.payBill(id, me.userId(), channel);
        return Map.of("payNo", payNo);
    }

    @GetMapping("/payments")
    public List<Dtos.Payment> payments() {
        CurrentUser me = auth.require();
        boolean all = "finance".equals(me.role()) || "admin".equals(me.role());
        return repository.payments(me.userId(), all);
    }

    @GetMapping("/payslips")
    public List<Dtos.Payslip> payslips(@RequestParam(required = false) String month) {
        CurrentUser me = auth.require("payslip.read");
        return repository.payslips(me.businessId(), month);
    }
}
