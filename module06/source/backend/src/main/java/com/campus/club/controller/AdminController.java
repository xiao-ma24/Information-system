package com.campus.club.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campus.club.common.ApiResponse;
import com.campus.club.service.AssessmentService;
import com.campus.club.service.AuditService;

@RestController
@RequestMapping("/api")
public class AdminController {

    private final AuditService auditService;
    private final AssessmentService assessmentService;

    public AdminController(AuditService auditService, AssessmentService assessmentService) {
        this.auditService = auditService;
        this.assessmentService = assessmentService;
    }

    @GetMapping("/audits")
    public ApiResponse<List<Map<String, Object>>> audits(
            @RequestParam(name = "biz_types", required = false) String bizTypes,
            @RequestParam(name = "audit_result", required = false) Integer auditResult) {
        return ApiResponse.ok(auditService.list(bizTypes, auditResult));
    }

    @PostMapping("/audits/{auditId}/review")
    public ApiResponse<Map<String, Object>> reviewAudit(
            @PathVariable long auditId,
            @RequestBody Map<String, Object> body) {
        int result = Integer.parseInt(String.valueOf(body.getOrDefault("audit_result", 1)));
        String opinion = String.valueOf(body.getOrDefault("audit_opinion", ""));
        return ApiResponse.ok(auditService.review(auditId, result, opinion));
    }

    @GetMapping("/assessments")
    public ApiResponse<List<Map<String, Object>>> assessments() {
        return ApiResponse.ok(assessmentService.list());
    }

    @PutMapping("/assessments/{assessId}/review")
    public ApiResponse<Map<String, Object>> reviewAssessment(
            @PathVariable long assessId,
            @RequestBody Map<String, Object> body) {
        double adminScore = Double.parseDouble(
                String.valueOf(body.getOrDefault("admin_score", 0)));
        String opinion = String.valueOf(body.getOrDefault("audit_opinion", ""));
        return ApiResponse.ok(
                assessmentService.review(assessId, adminScore, opinion));
    }
}
