package com.ustb.asset.module3_lease.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module3_lease.dto.BillGenerateRequest;
import com.ustb.asset.module3_lease.service.BillService;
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
@RequestMapping("/api/bills")
public class BillController {

    private final BillService billService;

    public BillController(BillService billService) {
        this.billService = billService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) Integer year,
                                                       @RequestParam(required = false) Integer payStatus,
                                                       @RequestParam(required = false) String keyword) {
        return Result.success(billService.list(year, payStatus, keyword));
    }

    @GetMapping("/summary")
    public Result<Map<String, Object>> summary(@RequestParam(required = false) Integer year) {
        return Result.success(billService.summary(year));
    }

    @PostMapping("/generate")
    public Result<Map<String, Object>> generate(@RequestBody BillGenerateRequest request) {
        Integer year = request == null ? null : request.year();
        return Result.success(billService.generate(year));
    }

    @PostMapping("/{billId}/pay")
    public Result<Void> pay(@PathVariable Long billId) {
        billService.pay(billId);
        return Result.success();
    }
}
