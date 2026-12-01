package com.group13.postgraduate.modules.m4.controller;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.Operation.*;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m4.model.dto.M4MasterIntake;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import com.group13.postgraduate.modules.m4.service.impl.M4MasterIntakeService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m4/master/applications")
public class M4MasterIntakeController {
    private final M4WorkflowStore db;
    private final M4MasterIntakeService intake;

    public M4MasterIntakeController(M4WorkflowStore db, M4MasterIntakeService intake) {
        this.db = db;
        this.intake = intake;
    }

    @PostMapping("/import")
    public ApiResponse<Long> receive(@RequestParam String unitId, @RequestParam String batchId,
            @RequestBody @Valid M4MasterIntake input) {
        return ApiResponse.ok(intake.receive(db.scope(unitId, batchId, MASTER_RECEIVE), input));
    }

    @GetMapping("/{id}/intake")
    public ApiResponse<M4MasterIntakeService.IntakeHistory> history(@RequestParam String unitId,
            @RequestParam String batchId, @PathVariable long id) {
        return ApiResponse.ok(intake.history(db.scope(unitId, batchId, MASTER_VIEW), id));
    }
}
