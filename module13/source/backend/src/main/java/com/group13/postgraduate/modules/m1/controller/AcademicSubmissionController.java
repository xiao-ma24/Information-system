package com.group13.postgraduate.modules.m1.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.AcademicMaterial;
import com.group13.postgraduate.modules.m1.service.AcademicSubmissionService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m1/academic-submissions")
public class AcademicSubmissionController {
    private final AcademicSubmissionService service;
    public AcademicSubmissionController(AcademicSubmissionService service) { this.service=service; }
    @GetMapping public ApiResponse<List<AcademicSubmissionResponse>> list(@RequestParam(required=false) String studentId) { return ApiResponse.ok(service.list(studentId)); }
    @GetMapping("/{id}") public ApiResponse<AcademicSubmissionResponse> find(@PathVariable String id) { return ApiResponse.ok(service.find(id)); }
    @PostMapping public ApiResponse<AcademicSubmissionResponse> create(@Valid @RequestBody AcademicSubmissionRequest input) { return ApiResponse.ok(service.create(input)); }
    @PutMapping("/{id}") public ApiResponse<AcademicSubmissionResponse> update(@PathVariable String id,@Valid @RequestBody AcademicSubmissionRequest input) { return ApiResponse.ok(service.update(id,input)); }
    @DeleteMapping("/{id}") public ApiResponse<Void> delete(@PathVariable String id) { service.delete(id); return ApiResponse.ok(null); }
    @PostMapping("/{id}/submit") public ApiResponse<AcademicSubmissionResponse> submit(@PathVariable String id) { return ApiResponse.ok(service.submit(id)); }
    @PostMapping("/{id}/review") public ApiResponse<AcademicSubmissionResponse> review(@PathVariable String id,@Valid @RequestBody AcademicReviewRequest input) { return ApiResponse.ok(service.review(id,input,false)); }
    @PostMapping("/{id}/confirm") public ApiResponse<AcademicSubmissionResponse> confirm(@PathVariable String id,@Valid @RequestBody AcademicReviewRequest input) { return ApiResponse.ok(service.review(id,input,true)); }
    @PostMapping(value="/{id}/materials",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AcademicMaterial> upload(@PathVariable String id,@RequestParam("file") MultipartFile file) { return ApiResponse.ok(service.upload(id,file)); }
    @DeleteMapping("/{id}/materials/{materialId}") public ApiResponse<Void> remove(@PathVariable String id,@PathVariable String materialId) { service.removeMaterial(id,materialId); return ApiResponse.ok(null); }
    @GetMapping("/{id}/materials/{materialId}") public ResponseEntity<byte[]> download(@PathVariable String id,@PathVariable String materialId) {
        var file=service.download(id,materialId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.metadata().mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.metadata().fileName(),StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options","nosniff").header(HttpHeaders.CACHE_CONTROL,"no-store")
                .body(file.bytes());
    }
}
