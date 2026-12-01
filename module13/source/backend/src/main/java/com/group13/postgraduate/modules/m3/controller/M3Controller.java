package com.group13.postgraduate.modules.m3.controller;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m3.model.dto.M3Requests.*;
import com.group13.postgraduate.modules.m3.model.entity.M3Models.*;
import com.group13.postgraduate.modules.m3.service.M3Service;

import jakarta.validation.Valid;

import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m3")
public class M3Controller {
    private final M3Service service;

    public M3Controller(M3Service service) {
        this.service = service;
    }

    @GetMapping("/context")
    public ApiResponse<?> context() {
        return ApiResponse.ok(service.context());
    }

    @GetMapping("/applications")
    public ApiResponse<?> applications(@RequestParam String category) {
        return ApiResponse.ok(service.applications(category));
    }

    @GetMapping("/applications/{id}")
    public ApiResponse<?> application(@PathVariable String id) {
        return ApiResponse.ok(service.application(id));
    }

    @PostMapping("/applications")
    public ApiResponse<?> create(@Valid @RequestBody ApplicationInput input) {
        return ApiResponse.ok(service.createApplication(input));
    }

    @PutMapping("/applications/{id}")
    public ApiResponse<?> update(
            @PathVariable String id, @Valid @RequestBody ApplicationInput input) {
        return ApiResponse.ok(service.updateApplication(id, input));
    }

    @DeleteMapping("/applications/{id}")
    public ApiResponse<?> delete(@PathVariable String id) {
        service.deleteApplication(id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/applications/{id}/submit")
    public ApiResponse<?> submit(@PathVariable String id) {
        return ApiResponse.ok(service.submit(id));
    }

    @PostMapping("/applications/{id}/decision")
    public ApiResponse<?> decide(@PathVariable String id, @Valid @RequestBody Decision input) {
        return ApiResponse.ok(service.decide(id, input));
    }

    @PostMapping("/applications/{id}/confirm")
    public ApiResponse<?> confirm(@PathVariable String id, @Valid @RequestBody Confirmation input) {
        return ApiResponse.ok(service.confirm(id, input));
    }

    @PostMapping(
            value = "/applications/{id}/materials",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<?> upload(
            @PathVariable String id, @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(service.upload(id, file));
    }

    @DeleteMapping("/applications/{id}/materials/{materialId}")
    public ApiResponse<?> remove(@PathVariable String id, @PathVariable String materialId) {
        service.removeMaterial(id, materialId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/applications/{id}/materials/{materialId}")
    public ResponseEntity<byte[]> download(
            @PathVariable String id, @PathVariable String materialId) {
        var f = service.download(id, materialId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.metadata().mediaType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(f.metadata().fileName(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(f.bytes());
    }

    @PostMapping("/publicities")
    public ApiResponse<?> publicity(@Valid @RequestBody PublicityInput input) {
        return ApiResponse.ok(service.publicity(input));
    }

    @PostMapping("/publicities/{id}/close")
    public ApiResponse<?> close(
            @PathVariable String id, @Valid @RequestBody PublicityClosure input) {
        return ApiResponse.ok(service.closePublicity(id, input));
    }

    @PostMapping("/handovers")
    public ApiResponse<?> handover(@Valid @RequestBody HandoverInput input) {
        return ApiResponse.ok(service.handover(input));
    }

    @GetMapping("/resources/{type}/{id}")
    public ApiResponse<?> resource(@PathVariable String type, @PathVariable String id) {
        return ApiResponse.ok(service.handoverDetail(type, id));
    }

    @GetMapping("/grants")
    public ApiResponse<?> grants() {
        return ApiResponse.ok(service.grants());
    }

    @GetMapping("/grants/{id}")
    public ApiResponse<?> grantDetail(@PathVariable String id) {
        return ApiResponse.ok(service.grantDetail(id));
    }

    @PostMapping("/grants")
    public ApiResponse<?> createGrant(@Valid @RequestBody GrantInput input) {
        return ApiResponse.ok(service.grant(null, input));
    }

    @PutMapping("/grants/{id}")
    public ApiResponse<?> updateGrant(
            @PathVariable String id, @Valid @RequestBody GrantInput input) {
        return ApiResponse.ok(service.grant(id, input));
    }

    @PostMapping("/grants/{id}/confirm")
    public ApiResponse<?> confirmGrant(@PathVariable String id) {
        return ApiResponse.ok(service.confirmGrant(id));
    }

    @GetMapping("/jobs")
    public ApiResponse<?> jobs() {
        return ApiResponse.ok(service.jobs());
    }

    @PostMapping("/jobs")
    public ApiResponse<?> job(@Valid @RequestBody JobInput input) {
        return ApiResponse.ok(service.job(input));
    }

    @PutMapping("/jobs/{id}/state")
    public ApiResponse<?> jobState(@PathVariable String id, @Valid @RequestBody JobState input) {
        return ApiResponse.ok(service.jobState(id, input));
    }

    @PostMapping("/jobs/{id}/apply")
    public ApiResponse<?> apply(@PathVariable String id, @Valid @RequestBody JobApplication input) {
        return ApiResponse.ok(service.apply(id, input));
    }

    @PutMapping("/jobs/{id}/teacher")
    public ApiResponse<?> jobTeacher(
            @PathVariable String id, @Valid @RequestBody JobTeacher input) {
        return ApiResponse.ok(service.jobTeacher(id, input));
    }

    @GetMapping("/appointments")
    public ApiResponse<?> appointments() {
        return ApiResponse.ok(service.appointments());
    }

    @PostMapping("/appointments/{id}/withdraw")
    public ApiResponse<?> withdrawAppointment(@PathVariable String id) {
        return ApiResponse.ok(service.withdrawAppointment(id));
    }

    @PostMapping("/appointments/{id}/decision")
    public ApiResponse<?> hire(@PathVariable String id, @Valid @RequestBody Decision input) {
        return ApiResponse.ok(service.hire(id, input));
    }

    @PostMapping("/appointments/{id}/assessments")
    public ApiResponse<?> assess(
            @PathVariable String id, @Valid @RequestBody AssessmentInput input) {
        return ApiResponse.ok(service.assess(id, input));
    }

    @PostMapping("/assessments/{id}/allowance")
    public ApiResponse<?> allowance(
            @PathVariable String id, @Valid @RequestBody AllowanceInput input) {
        return ApiResponse.ok(service.allowance(id, input));
    }

    @GetMapping("/other")
    public ApiResponse<?> other() {
        return ApiResponse.ok(service.other());
    }

    @PostMapping("/other/programs")
    public ApiResponse<?> program(@Valid @RequestBody ProgramInput input) {
        return ApiResponse.ok(service.program(input));
    }

    @PostMapping("/other/programs/{id}/results")
    public ApiResponse<?> result(
            @PathVariable String id, @Valid @RequestBody OtherResultInput input) {
        return ApiResponse.ok(service.otherResult(id, input));
    }

    @PostMapping("/payments")
    public ApiResponse<?> payment(@Valid @RequestBody PaymentInput input) {
        return ApiResponse.ok(service.payment(input));
    }
}
