package com.group13.postgraduate.modules.m4.controller;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.Operation.*;
import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.levelView;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m4.model.dto.M4NominationRequests.*;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.Level;
import com.group13.postgraduate.modules.m4.service.impl.M4NominationLookup;
import com.group13.postgraduate.modules.m4.service.impl.M4NominationService;
import com.group13.postgraduate.modules.m4.service.impl.M4RulesService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m4")
public class M4NominationController {
    private final M4WorkflowStore db;
    private final M4RulesService rules;
    private final M4NominationLookup lookup;
    private final M4NominationService nominations;

    public M4NominationController(M4WorkflowStore db, M4RulesService rules,
            M4NominationLookup lookup, M4NominationService nominations) {
        this.db = db;
        this.rules = rules;
        this.lookup = lookup;
        this.nominations = nominations;
    }

    @GetMapping("/published-catalog")
    public ApiResponse<List<Map<String, Object>>> publishedCatalog(@RequestParam String unitId,
            @RequestParam String batchId, @RequestParam Level level) {
        return ApiResponse.ok(rules.publishedCatalog(db.scope(unitId, batchId, levelView(level)), level));
    }

    @GetMapping("/admission-rules")
    public ApiResponse<List<Map<String, Object>>> rules(@RequestParam String unitId, @RequestParam String batchId,
            @RequestParam long catalogEntryId) {
        return ApiResponse.ok(rules.rules(db.scope(unitId, batchId), catalogEntryId));
    }

    @PostMapping("/admission-rules")
    public ApiResponse<Long> createRule(@RequestParam String unitId, @RequestParam String batchId,
            @RequestBody @Valid Rule input) {
        return ApiResponse.ok(rules.createRule(db.scope(unitId, batchId, RULE_DRAFT), input));
    }

    @PostMapping("/admission-rules/{id}/approve")
    public ApiResponse<Void> approveRule(@RequestParam String unitId, @RequestParam String batchId, @PathVariable long id) {
        rules.changeRule(db.scope(unitId, batchId, RULE_APPROVE), id, true);
        return ApiResponse.ok(null);
    }

    @PostMapping("/admission-rules/{id}/disable")
    public ApiResponse<Void> disableRule(@RequestParam String unitId, @RequestParam String batchId, @PathVariable long id) {
        rules.changeRule(db.scope(unitId, batchId, RULE_APPROVE), id, false);
        return ApiResponse.ok(null);
    }

    @GetMapping("/admission-plans")
    public ApiResponse<List<Map<String, Object>>> plans(@RequestParam String unitId, @RequestParam String batchId,
            @RequestParam long catalogEntryId) {
        return ApiResponse.ok(rules.plans(db.scope(unitId, batchId), catalogEntryId));
    }

    @PostMapping("/admission-plans")
    public ApiResponse<Long> createPlan(@RequestParam String unitId, @RequestParam String batchId,
            @RequestBody @Valid Plan input) {
        return ApiResponse.ok(rules.createPlan(db.scope(unitId, batchId, PLAN_RECEIVE), input));
    }

    @GetMapping("/nominations/{level}")
    public ApiResponse<List<Map<String, Object>>> list(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable Level level) {
        var scope = db.scope(unitId, batchId);
        if (!db.hasOperation(scope, ENTRY_RECEIVE)) db.requireOperation(scope, levelView(level));
        return ApiResponse.ok(lookup.list(scope, level));
    }

    @PostMapping("/nomination-runs")
    public ApiResponse<M4NominationService.RunResult> run(@RequestParam String unitId, @RequestParam String batchId,
            @RequestBody @Valid Run input) {
        return ApiResponse.ok(nominations.run(db.scope(unitId, batchId, NOMINATION_RUN), input));
    }

    @GetMapping("/nominations/{level}/{id}/actions")
    public ApiResponse<List<Map<String, Object>>> decisions(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable Level level, @PathVariable long id) {
        return ApiResponse.ok(nominations.decisions(db.scope(unitId, batchId, levelView(level)), level, id));
    }

    @PostMapping("/nominations/{level}/{id}/actions")
    public ApiResponse<Map<String, Object>> action(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable Level level, @PathVariable long id, @RequestBody @Valid Action input) {
        return ApiResponse.ok(nominations.recordDecision(db.scope(unitId, batchId, levelView(level)), level, id, input));
    }

    @GetMapping("/nominations/MASTER/{id}/confirmations")
    public ApiResponse<List<Map<String, Object>>> confirmationHistory(@RequestParam String unitId,
            @RequestParam String batchId, @PathVariable long id) {
        return ApiResponse.ok(nominations.confirmations(db.scope(unitId, batchId, MASTER_VIEW), id));
    }

    @PostMapping("/nominations/MASTER/{id}/confirmations")
    public ApiResponse<Void> confirmation(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @RequestBody @Valid Confirmation input) {
        nominations.receiveConfirmation(db.scope(unitId, batchId, CONFIRMATION_RECEIVE), id, input);
        return ApiResponse.ok(null);
    }
}
