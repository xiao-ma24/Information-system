package com.group13.postgraduate.modules.m1.controller;

import com.group13.postgraduate.modules.m1.service.TrainingPlanService;
import com.group13.postgraduate.modules.m1.model.dto.PlanPreviewRequest;
import com.group13.postgraduate.modules.m1.model.dto.TrainingPlanResponse;

import com.group13.postgraduate.common.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("in-memory")
@RequestMapping("/api/scaffold/m1/plans")
public class TrainingPlanController {
    private final TrainingPlanService plans;

    public TrainingPlanController(TrainingPlanService plans) {
        this.plans = plans;
    }

    @GetMapping("/{id}")
    public ApiResponse<TrainingPlanResponse> find(@PathVariable String id) {
        return ApiResponse.ok(TrainingPlanResponse.fromInMemory(plans.find(id)));
    }

    @PostMapping("/preview")
    public ApiResponse<TrainingPlanResponse> preview(@Valid @RequestBody PlanPreviewRequest input) {
        return ApiResponse.ok(TrainingPlanResponse.fromInMemory(plans.preview(input)));
    }
}
