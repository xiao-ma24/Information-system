package com.group13.postgraduate.modules.m1.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.*;
import com.group13.postgraduate.modules.m1.service.AssessmentSubmissionService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m1/assessments/{stage}")
public class AssessmentSubmissionController {
    private final AssessmentSubmissionService service;
    public AssessmentSubmissionController(AssessmentSubmissionService service) { this.service=service; }
    @GetMapping("/review-criteria") public ApiResponse<List<AssessmentReviewCriterion>> criteria(@PathVariable String stage) { return ApiResponse.ok(service.criteria(AssessmentStage.fromPath(stage))); }
    @GetMapping("/students") public ApiResponse<List<StudentReference>> students(@PathVariable String stage) { AssessmentStage.fromPath(stage); return ApiResponse.ok(service.students()); }
    @GetMapping public ApiResponse<List<AssessmentSubmissionResponse>> list(@PathVariable String stage,@RequestParam(required=false) String studentId) { return ApiResponse.ok(service.list(AssessmentStage.fromPath(stage),studentId)); }
    @GetMapping("/{id}") public ApiResponse<AssessmentSubmissionResponse> find(@PathVariable String stage,@PathVariable String id) { return ApiResponse.ok(service.find(AssessmentStage.fromPath(stage),id)); }
    @PostMapping public ApiResponse<AssessmentSubmissionResponse> create(@PathVariable String stage,@Valid @RequestBody AssessmentSubmissionRequest input) { return ApiResponse.ok(service.create(AssessmentStage.fromPath(stage),input)); }
    @PutMapping("/{id}") public ApiResponse<AssessmentSubmissionResponse> update(@PathVariable String stage,@PathVariable String id,@Valid @RequestBody AssessmentSubmissionRequest input) { return ApiResponse.ok(service.update(AssessmentStage.fromPath(stage),id,input)); }
    @DeleteMapping("/{id}") public ApiResponse<Void> delete(@PathVariable String stage,@PathVariable String id) { service.delete(AssessmentStage.fromPath(stage),id); return ApiResponse.ok(null); }
    @PostMapping("/{id}/submit") public ApiResponse<AssessmentSubmissionResponse> submit(@PathVariable String stage,@PathVariable String id) { return ApiResponse.ok(service.submit(AssessmentStage.fromPath(stage),id)); }
    @PostMapping("/{id}/review") public ApiResponse<AssessmentSubmissionResponse> review(@PathVariable String stage,@PathVariable String id,@Valid @RequestBody AssessmentDecisionRequest input) { return ApiResponse.ok(service.review(AssessmentStage.fromPath(stage),id,input,false)); }
    @PostMapping("/{id}/confirm") public ApiResponse<AssessmentSubmissionResponse> confirm(@PathVariable String stage,@PathVariable String id,@Valid @RequestBody AssessmentDecisionRequest input) { return ApiResponse.ok(service.review(AssessmentStage.fromPath(stage),id,input,true)); }
    @PostMapping(value="/{id}/materials",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AssessmentMaterial> upload(@PathVariable String stage,@PathVariable String id,@RequestParam String kind,@RequestParam("file") MultipartFile file) { return ApiResponse.ok(service.upload(AssessmentStage.fromPath(stage),id,kind,file)); }
    @DeleteMapping("/{id}/materials/{materialId}") public ApiResponse<Void> remove(@PathVariable String stage,@PathVariable String id,@PathVariable String materialId) { service.removeMaterial(AssessmentStage.fromPath(stage),id,materialId); return ApiResponse.ok(null); }
    @GetMapping("/{id}/materials/{materialId}") public ResponseEntity<byte[]> download(@PathVariable String stage,@PathVariable String id,@PathVariable String materialId) {
        var file=service.download(AssessmentStage.fromPath(stage),id,materialId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.metadata().mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.metadata().fileName(),StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options","nosniff").header(HttpHeaders.CACHE_CONTROL,"no-store")
                .body(file.bytes());
    }
}
