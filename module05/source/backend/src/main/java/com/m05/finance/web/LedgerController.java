package com.m05.finance.web;

import com.m05.finance.auth.AuthSupport;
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
@RequestMapping("/api")
public class LedgerController {

    private final AuthSupport auth;
    private final FinanceRepository repository;

    public LedgerController(AuthSupport auth, FinanceRepository repository) {
        this.auth = auth;
        this.repository = repository;
    }

    @GetMapping("/ledger/accounts")
    public List<Dtos.Account> accounts() {
        auth.require("ledger.read");
        return repository.accounts();
    }

    @GetMapping("/ledger/recon")
    public List<Dtos.Recon> recon() {
        auth.require("recon.write");
        return repository.recons();
    }

    @PostMapping("/ledger/recon/{id}/settle")
    public Dtos.Recon settle(@PathVariable String id, @RequestBody Dtos.SettleReq req) {
        auth.require("recon.write");
        if (req == null || req.recordNo() == null || req.recordNo().isBlank()) {
            throw com.m05.finance.common.ApiException.bad("请填写关联缴费单号");
        }
        return repository.settle(id, req.recordNo().trim());
    }
}
