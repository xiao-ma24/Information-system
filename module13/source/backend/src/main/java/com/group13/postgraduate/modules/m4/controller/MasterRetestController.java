package com.group13.postgraduate.modules.m4.controller;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m4.model.dto.MasterRetestDetails;
import com.group13.postgraduate.modules.m4.model.dto.MasterRetestRequests;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestApplication;
import com.group13.postgraduate.modules.m4.service.MasterRetestService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m4/master/applications")
public class MasterRetestController {
    private final MasterRetestService service;

    public MasterRetestController(MasterRetestService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<MasterRetestApplication>> list(@RequestParam String unitId, @RequestParam String batchId) {
        return ApiResponse.ok(service.list(unitId, batchId));
    }

    @GetMapping("/{id}")
    public ApiResponse<MasterRetestDetails> detail(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id) {
        return ApiResponse.ok(service.detail(unitId, batchId, id));
    }

    @PostMapping("/{id}/eligibility")
    public ApiResponse<MasterRetestDetails> review(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @Valid @RequestBody MasterRetestRequests.Review input) {
        return ApiResponse.ok(service.review(unitId, batchId, id, input));
    }

    @PostMapping("/{id}/scores")
    public ApiResponse<MasterRetestDetails> recordScore(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @Valid @RequestBody MasterRetestRequests.Score input) {
        return ApiResponse.ok(service.recordScore(unitId, batchId, id, input));
    }
}
