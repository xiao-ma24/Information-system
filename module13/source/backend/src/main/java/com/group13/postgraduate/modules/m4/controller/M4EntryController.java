package com.group13.postgraduate.modules.m4.controller;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.Operation.*;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m4.model.dto.M4EntryRequests.*;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import com.group13.postgraduate.modules.m4.service.impl.M4HandoffService;
import com.group13.postgraduate.modules.m4.service.impl.M4OfficialEntryService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m4")
public class M4EntryController {
    private final M4WorkflowStore db;
    private final M4OfficialEntryService entries;
    private final M4HandoffService handoffs;

    public M4EntryController(M4WorkflowStore db, M4OfficialEntryService entries, M4HandoffService handoffs) {
        this.db = db;
        this.entries = entries;
        this.handoffs = handoffs;
    }

    @GetMapping("/admissions")
    public ApiResponse<List<Map<String, Object>>> admissions(@RequestParam String unitId, @RequestParam String batchId) {
        return ApiResponse.ok(entries.current(db.scope(unitId, batchId, ENTRY_VIEW)));
    }

    @GetMapping("/admissions/{id}/history")
    public ApiResponse<M4OfficialEntryService.EntryHistory> history(@RequestParam String unitId,
            @RequestParam String batchId, @PathVariable long id) {
        return ApiResponse.ok(entries.history(db.scope(unitId, batchId, ENTRY_VIEW), id));
    }

    @PostMapping("/admissions/import")
    public ApiResponse<Map<String, Object>> accept(@RequestParam String unitId, @RequestParam String batchId,
            @RequestBody @Valid OfficialResult input) {
        return ApiResponse.ok(entries.accept(db.scope(unitId, batchId, ENTRY_RECEIVE), input));
    }

    @PostMapping("/admissions/{id}/arrival")
    public ApiResponse<Map<String, Object>> arrival(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @RequestBody @Valid Arrival input) {
        return ApiResponse.ok(entries.arrival(db.scope(unitId, batchId, ENTRY_ARRIVE), id, input));
    }

    @PostMapping("/admissions/{id}/preliminary")
    public ApiResponse<Map<String, Object>> preliminary(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @RequestBody @Valid Preliminary input) {
        return ApiResponse.ok(entries.preliminary(db.scope(unitId, batchId, ENTRY_PRELIMINARY), id, input));
    }

    @PutMapping("/admissions/{id}/online-checkin-code")
    public ApiResponse<Void> onlineCode(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @RequestBody @Valid OnlineCode input) {
        handoffs.recordOnlineCode(db.scope(unitId, batchId, ONLINE_CODE_RECEIVE), id, input.code());
        return ApiResponse.ok(null);
    }

    @GetMapping("/handoff-batches")
    public ApiResponse<List<Map<String, Object>>> batches(@RequestParam String unitId, @RequestParam String batchId) {
        return ApiResponse.ok(handoffs.list(db.scope(unitId, batchId, HANDOFF_VIEW)));
    }

    @PostMapping("/handoff-batches")
    public ApiResponse<M4HandoffService.Preview> preview(@RequestParam String unitId, @RequestParam String batchId) {
        return ApiResponse.ok(handoffs.create(db.scope(unitId, batchId, HANDOFF_PREVIEW)));
    }

    @GetMapping("/handoff-batches/{id}")
    public ApiResponse<List<Map<String, Object>>> details(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id) {
        return ApiResponse.ok(handoffs.details(db.scope(unitId, batchId, HANDOFF_VIEW), id));
    }

    @GetMapping("/handoff-batches/{id}/history")
    public ApiResponse<List<Map<String, Object>>> handoffHistory(@RequestParam String unitId,
            @RequestParam String batchId, @PathVariable long id) {
        return ApiResponse.ok(handoffs.history(db.scope(unitId, batchId, HANDOFF_VIEW), id));
    }

    @PostMapping("/handoff-batches/{id}/freeze")
    public ApiResponse<Map<String, Object>> freeze(@RequestParam String unitId,
            @RequestParam String batchId, @PathVariable long id) {
        return ApiResponse.ok(handoffs.freeze(db.scope(unitId, batchId, HANDOFF_FREEZE), id));
    }

    @PostMapping("/handoff-batches/{id}/void")
    public ApiResponse<Void> cancel(@RequestParam String unitId, @RequestParam String batchId, @PathVariable long id) {
        handoffs.voidBatch(db.scope(unitId, batchId, HANDOFF_FREEZE), id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/handoff-batches/{id}/file")
    public ApiResponse<M4HandoffService.Download> file(@RequestParam String unitId,
            @RequestParam String batchId, @PathVariable long id) {
        return ApiResponse.ok(handoffs.download(db.scope(unitId, batchId, HANDOFF_FILE), id));
    }
}
