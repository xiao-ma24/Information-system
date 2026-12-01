package com.group13.postgraduate.modules.m1.controller;

import java.util.List;
import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m1.model.dto.*;
import com.group13.postgraduate.modules.m1.model.entity.StudentReference;
import com.group13.postgraduate.modules.m1.service.AcademicActivityService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m1/academic-activities")
public class AcademicActivityController {
    private final AcademicActivityService activities;
    public AcademicActivityController(AcademicActivityService activities) { this.activities = activities; }
    @GetMapping("/students")
    public ApiResponse<List<StudentReference>> students() { return ApiResponse.ok(activities.students()); }
    @GetMapping
    public ApiResponse<List<AcademicActivityResponse>> list(@RequestParam(required = false) String studentId) {
        return ApiResponse.ok(activities.list(studentId));
    }
    @GetMapping("/{id}")
    public ApiResponse<AcademicActivityResponse> find(@PathVariable String id) { return ApiResponse.ok(activities.find(id)); }
    @PostMapping
    public ApiResponse<AcademicActivityResponse> create(@Valid @RequestBody AcademicActivityRequest input) { return ApiResponse.ok(activities.create(input)); }
    @PutMapping("/{id}")
    public ApiResponse<AcademicActivityResponse> update(@PathVariable String id, @Valid @RequestBody AcademicActivityRequest input) {
        return ApiResponse.ok(activities.update(id, input));
    }
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable String id) { activities.delete(id); return ApiResponse.ok(null); }
}
