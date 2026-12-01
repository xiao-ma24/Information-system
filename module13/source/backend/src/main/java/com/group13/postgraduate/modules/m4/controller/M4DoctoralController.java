package com.group13.postgraduate.modules.m4.controller;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.Operation.*;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m4.model.dto.M4DoctoralRequests.*;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import com.group13.postgraduate.modules.m4.service.impl.M4DoctoralService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m4/doctoral")
public class M4DoctoralController {
    private final M4WorkflowStore db;
    private final M4DoctoralService doctors;

    public M4DoctoralController(M4WorkflowStore db, M4DoctoralService doctors) {
        this.db = db;
        this.doctors = doctors;
    }

    @GetMapping("/applications")
    public ApiResponse<List<Map<String,Object>>> list(@RequestParam String unitId, @RequestParam String batchId) {
        return ApiResponse.ok(doctors.applications(db.scope(unitId, batchId, DOCTOR_VIEW)));
    }

    @PostMapping("/applications/import")
    public ApiResponse<Long> receive(@RequestParam String unitId, @RequestParam String batchId,
            @RequestBody @Valid Application input) {
        return ApiResponse.ok(doctors.receive(db.scope(unitId, batchId, DOCTOR_RECEIVE), input));
    }

    @GetMapping("/applications/{id}")
    public ApiResponse<M4DoctoralService.Details> details(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id) {
        return ApiResponse.ok(doctors.details(db.scope(unitId, batchId, DOCTOR_VIEW), id));
    }

    @GetMapping("/conditions")
    public ApiResponse<List<Map<String,Object>>> conditions(@RequestParam String unitId, @RequestParam String batchId,
            @RequestParam long catalogEntryId) {
        return ApiResponse.ok(doctors.conditions(db.scope(unitId, batchId, DOCTOR_VIEW), catalogEntryId));
    }

    @PostMapping("/conditions")
    public ApiResponse<Long> createCondition(@RequestParam String unitId, @RequestParam String batchId,
            @RequestBody @Valid Screening input) {
        return ApiResponse.ok(doctors.createCondition(db.scope(unitId, batchId, DOCTOR_CONDITION_DRAFT), input));
    }

    @PostMapping("/conditions/{id}/confirm")
    public ApiResponse<Void> confirmCondition(@RequestParam String unitId, @RequestParam String batchId, @PathVariable long id) {
        doctors.changeCondition(db.scope(unitId, batchId, DOCTOR_CONDITION_CONFIRM), id, true);
        return ApiResponse.ok(null);
    }

    @PostMapping("/conditions/{id}/disable")
    public ApiResponse<Void> disableCondition(@RequestParam String unitId, @RequestParam String batchId, @PathVariable long id) {
        doctors.changeCondition(db.scope(unitId, batchId, DOCTOR_CONDITION_CONFIRM), id, false);
        return ApiResponse.ok(null);
    }

    @PostMapping("/applications/{id}/material-review")
    public ApiResponse<Long> review(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @RequestBody @Valid MaterialReview input) {
        return ApiResponse.ok(doctors.review(db.scope(unitId, batchId, DOCTOR_REVIEW), id, input));
    }

    @PostMapping("/applications/{id}/shortlist")
    public ApiResponse<Void> shortlist(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @RequestBody @Valid Shortlist input) {
        doctors.shortlist(db.scope(unitId, batchId, DOCTOR_REVIEW), id, input);
        return ApiResponse.ok(null);
    }

    @PostMapping("/applications/{id}/assessments")
    public ApiResponse<Long> assessment(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @RequestBody @Valid Assessment input) {
        return ApiResponse.ok(doctors.assessment(db.scope(unitId, batchId, DOCTOR_SCORE), id, input));
    }
}
