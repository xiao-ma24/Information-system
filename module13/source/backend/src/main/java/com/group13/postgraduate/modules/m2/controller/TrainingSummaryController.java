package com.group13.postgraduate.modules.m2.controller;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m1.service.TrainingProgressService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

/** 培养摘要收件入口，独立于M2已有的论文评阅及资格审核结论。 */
@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m2/training-summaries")
public class TrainingSummaryController {
    private final TrainingProgressService progress;
    public TrainingSummaryController(TrainingProgressService progress) {this.progress=progress;}
    @GetMapping public ApiResponse<?> list() {return ApiResponse.ok(progress.degreeInbox());}
}
