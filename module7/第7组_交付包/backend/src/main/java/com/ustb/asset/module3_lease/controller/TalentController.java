package com.ustb.asset.module3_lease.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module3_lease.dto.VerifyRequest;
import com.ustb.asset.module3_lease.entity.TalentPolicy;
import com.ustb.asset.module3_lease.service.TalentService;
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
@RequestMapping("/api/talent")
public class TalentController {

    private final TalentService talentService;

    public TalentController(TalentService talentService) {
        this.talentService = talentService;
    }

    @GetMapping("/applications")
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) Integer status,
                                                       @RequestParam(required = false) String keyword) {
        return Result.success(talentService.list(status, keyword));
    }

    @GetMapping("/{empId}")
    public Result<Map<String, Object>> detail(@PathVariable String empId) {
        return Result.success(talentService.detail(empId));
    }

    @PostMapping("/{empId}/verify")
    public Result<Map<String, Object>> verify(@PathVariable String empId,
                                                   @RequestBody VerifyRequest request) {
        return Result.success(talentService.verify(empId, request));
    }

    @GetMapping("/policies")
    public Result<List<TalentPolicy>> policies() {
        return Result.success(talentService.policies());
    }
}
