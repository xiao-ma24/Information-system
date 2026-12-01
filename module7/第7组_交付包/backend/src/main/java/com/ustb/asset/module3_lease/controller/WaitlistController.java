package com.ustb.asset.module3_lease.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module3_lease.entity.Waitlist;
import com.ustb.asset.module3_lease.service.WaitlistService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/waitlist")
public class WaitlistController {

    private final WaitlistService waitlistService;

    public WaitlistController(WaitlistService waitlistService) {
        this.waitlistService = waitlistService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        return Result.success(waitlistService.list());
    }

    @PostMapping
    public Result<Waitlist> add(@RequestBody Map<String, String> body) {
        return Result.success(waitlistService.add(body.get("empId"), body.get("remark")));
    }
}
