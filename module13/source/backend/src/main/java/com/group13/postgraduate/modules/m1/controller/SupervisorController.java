package com.group13.postgraduate.modules.m1.controller;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorProfile;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorApplication;
import com.group13.postgraduate.modules.m1.model.entity.SupervisorStudent;
import com.group13.postgraduate.modules.m1.service.SupervisorService;
import jakarta.validation.Valid;
import java.util.List;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m1/supervisors")
public class SupervisorController {
    private final SupervisorService service;
    public SupervisorController(SupervisorService service) { this.service = service; }
    @GetMapping
    public ApiResponse<SupervisorSearchResponse> search(@RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String department, @RequestParam(defaultValue = "") String major,
            @RequestParam(defaultValue = "") String title, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(service.search(new SupervisorSearchRequest(keyword, department, major, title, page, pageSize)));
    }
    @GetMapping("/filters")
    public ApiResponse<SupervisorFilters> filters() { return ApiResponse.ok(service.filters()); }
    @GetMapping("/{teacherId}")
    public ApiResponse<SupervisorProfile> find(@PathVariable String teacherId) { return ApiResponse.ok(service.find(teacherId)); }
    @GetMapping("/mine")
    public ApiResponse<StudentSupervisorState> mine() { return ApiResponse.ok(service.mine()); }
    @GetMapping("/applications")
    public ApiResponse<List<SupervisorApplication>> applications() { return ApiResponse.ok(service.applications()); }
    @GetMapping("/students")
    public ApiResponse<List<SupervisorStudent>> myStudents() { return ApiResponse.ok(service.myStudents()); }
    @PostMapping(value = "/applications", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<SupervisorApplication> apply(@Valid @ModelAttribute SupervisorApplicationRequest request,
            @RequestPart("resume") MultipartFile resume) {
        return ApiResponse.ok(service.apply(request, resume));
    }
    @GetMapping("/applications/{applicationId}/resume")
    public ResponseEntity<byte[]> resume(@PathVariable String applicationId) {
        var file = service.resume(applicationId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.metadata().mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.metadata().fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff").header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(file.bytes());
    }
    @PostMapping("/applications/{applicationId}/review")
    public ApiResponse<SupervisorApplication> review(@PathVariable String applicationId,
            @Valid @RequestBody SupervisorDecisionRequest request) { return ApiResponse.ok(service.review(applicationId, request)); }
    @GetMapping("/{teacherId}/students")
    public ApiResponse<List<SupervisorStudent>> students(@PathVariable String teacherId) { return ApiResponse.ok(service.students(teacherId)); }
}
