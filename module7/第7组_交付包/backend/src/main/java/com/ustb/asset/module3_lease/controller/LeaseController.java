package com.ustb.asset.module3_lease.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module3_lease.dto.AllocateRequest;
import com.ustb.asset.module3_lease.dto.CheckoutRequest;
import com.ustb.asset.module3_lease.service.LeaseService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/leases")
public class LeaseController {

    private final LeaseService leaseService;

    public LeaseController(LeaseService leaseService) {
        this.leaseService = leaseService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) Integer status,
                                                       @RequestParam(required = false) String keyword) {
        return Result.success(leaseService.list(status, keyword));
    }

    @GetMapping("/{leaseId}")
    public Result<Map<String, Object>> detail(@PathVariable Long leaseId) {
        return Result.success(leaseService.detail(leaseId));
    }

    @PostMapping("/allocate")
    public Result<Map<String, Object>> allocate(@RequestBody AllocateRequest request) {
        return Result.success(leaseService.allocate(request));
    }

    @PostMapping("/{leaseId}/checkout")
    public Result<Map<String, Object>> checkout(@PathVariable Long leaseId,
                                                     @RequestBody CheckoutRequest request) {
        return Result.success(leaseService.checkout(leaseId, request));
    }
}
