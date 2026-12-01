package com.group13.postgraduate.modules.m4.controller;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("auth-mysql & cloud-mysql")
public class M4ScopeController {
    private final M4WorkflowStore db;

    public M4ScopeController(M4WorkflowStore db) {
        this.db = db;
    }

    @GetMapping("/api/m4/operation-grants")
    public ApiResponse<List<String>> grants(@RequestParam String unitId, @RequestParam String batchId) {
        return ApiResponse.ok(db.operations(db.scope(unitId, batchId)));
    }
}
