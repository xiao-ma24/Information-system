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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final AuthSupport auth;
    private final FinanceRepository repository;

    public DocumentController(AuthSupport auth, FinanceRepository repository) {
        this.auth = auth;
        this.repository = repository;
    }

    @GetMapping
    public List<Dtos.Doc> list(@RequestParam(required = false) String type,
                               @RequestParam(required = false) String status) {
        CurrentUser me = auth.require("doc.read");
        boolean all = "finance".equals(me.role()) || "admin".equals(me.role());
        return repository.documents(me.userId(), all, type, status);
    }

    @GetMapping("/{id}")
    public Dtos.Doc detail(@PathVariable String id) {
        CurrentUser me = auth.require("doc.read");
        Dtos.Doc doc = repository.document(id);
        boolean all = "finance".equals(me.role()) || "admin".equals(me.role());
        if (!all && !doc.username().equals(me.userId())) {
            throw ApiException.forbidden("不能查看他人的单据");
        }
        return doc;
    }

    @PostMapping
    public Dtos.Doc create(@RequestBody Dtos.CreateDocReq req) {
        CurrentUser me = auth.require("doc.create");
        return repository.createDocument(me, req);
    }

    @PostMapping("/{id}/submit")
    public Dtos.Doc submit(@PathVariable String id) {
        CurrentUser me = auth.require("doc.create");
        return repository.submitDocument(id, me.userId());
    }

    @PostMapping("/{id}/withdraw")
    public Dtos.Doc withdraw(@PathVariable String id) {
        CurrentUser me = auth.require("doc.create");
        return repository.withdrawDocument(id, me.userId());
    }
}
