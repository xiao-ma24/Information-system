package com.group13.postgraduate.modules.m1.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.PracticeMaterial;
import com.group13.postgraduate.modules.m1.service.PracticeSubmissionService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m1/practice-submissions")
public class PracticeSubmissionController {
    private final PracticeSubmissionService service;
    public PracticeSubmissionController(PracticeSubmissionService service) { this.service=service; }
    @GetMapping("/students") public ApiResponse<List<com.group13.postgraduate.modules.m1.model.entity.StudentReference>> students() { return ApiResponse.ok(service.students()); }
    @GetMapping public ApiResponse<List<PracticeSubmissionResponse>> list(@RequestParam(required=false) String studentId) { return ApiResponse.ok(service.list(studentId)); }
    @GetMapping("/{id}") public ApiResponse<PracticeSubmissionResponse> find(@PathVariable String id) { return ApiResponse.ok(service.find(id)); }
    @PostMapping public ApiResponse<PracticeSubmissionResponse> create(@Valid @RequestBody PracticeSubmissionRequest input) { return ApiResponse.ok(service.create(input)); }
    @PutMapping("/{id}") public ApiResponse<PracticeSubmissionResponse> update(@PathVariable String id,@Valid @RequestBody PracticeSubmissionRequest input) { return ApiResponse.ok(service.update(id,input)); }
    @DeleteMapping("/{id}") public ApiResponse<Void> delete(@PathVariable String id) { service.delete(id); return ApiResponse.ok(null); }
    @PostMapping("/{id}/submit") public ApiResponse<PracticeSubmissionResponse> submit(@PathVariable String id) { return ApiResponse.ok(service.submit(id)); }
    @PostMapping("/{id}/review") public ApiResponse<PracticeSubmissionResponse> review(@PathVariable String id,@Valid @RequestBody PracticeDecisionRequest input) { return ApiResponse.ok(service.review(id,input,false)); }
    @PostMapping("/{id}/confirm") public ApiResponse<PracticeSubmissionResponse> confirm(@PathVariable String id,@Valid @RequestBody PracticeDecisionRequest input) { return ApiResponse.ok(service.review(id,input,true)); }
    @PostMapping(value="/{id}/materials",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PracticeMaterial> upload(@PathVariable String id,@RequestParam String kind,@RequestParam("file") MultipartFile file) { return ApiResponse.ok(service.upload(id,kind,file)); }
    @DeleteMapping("/{id}/materials/{materialId}") public ApiResponse<Void> remove(@PathVariable String id,@PathVariable String materialId) { service.removeMaterial(id,materialId); return ApiResponse.ok(null); }
    @GetMapping("/{id}/materials/{materialId}") public ResponseEntity<byte[]> download(@PathVariable String id,@PathVariable String materialId) {
        var file=service.download(id,materialId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.metadata().mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.metadata().fileName(),StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options","nosniff").header(HttpHeaders.CACHE_CONTROL,"no-store")
                .body(file.bytes());
    }
}
