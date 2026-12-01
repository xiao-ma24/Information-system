package com.group13.postgraduate.modules.m4.controller;

import static com.group13.postgraduate.modules.m4.repository.M4WorkflowStore.Operation.*;

import com.group13.postgraduate.common.api.ApiResponse;
import com.group13.postgraduate.modules.m4.model.dto.M4CatalogRequests.*;
import com.group13.postgraduate.modules.m4.repository.M4WorkflowStore;
import com.group13.postgraduate.modules.m4.service.impl.M4CatalogService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("auth-mysql & cloud-mysql")
@RequestMapping("/api/m4")
public class M4CatalogController {
    private final M4WorkflowStore db;
    private final M4CatalogService catalogs;

    public M4CatalogController(M4WorkflowStore db, M4CatalogService catalogs) {
        this.db = db;
        this.catalogs = catalogs;
    }

    @GetMapping("/qualifications")
    public ApiResponse<List<Map<String,Object>>> qualifications(@RequestParam String unitId, @RequestParam String batchId) {
        return ApiResponse.ok(catalogs.qualifications(db.scope(unitId, batchId, CATALOG_VIEW)));
    }

    @PostMapping("/qualifications/import")
    public ApiResponse<Long> receive(@RequestParam String unitId, @RequestParam String batchId,
            @RequestBody @Valid Qualification input) {
        return ApiResponse.ok(catalogs.receiveQualification(db.scope(unitId, batchId, QUALIFICATION_RECEIVE), input));
    }

    @GetMapping("/catalogs")
    public ApiResponse<List<Map<String,Object>>> catalogs(@RequestParam String unitId, @RequestParam String batchId) {
        return ApiResponse.ok(catalogs.catalogs(db.scope(unitId, batchId, CATALOG_VIEW)));
    }

    @PostMapping("/catalogs")
    public ApiResponse<Long> create(@RequestParam String unitId, @RequestParam String batchId,
            @RequestBody @Valid Catalog input) {
        return ApiResponse.ok(catalogs.createCatalog(db.scope(unitId, batchId, CATALOG_DRAFT), input));
    }

    @GetMapping("/catalogs/{id}/actions")
    public ApiResponse<List<Map<String,Object>>> actions(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id) {
        return ApiResponse.ok(catalogs.actions(db.scope(unitId, batchId, CATALOG_VIEW), id));
    }

    @PostMapping("/catalogs/{id}/actions")
    public ApiResponse<Void> decide(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @RequestBody @Valid Decision input) {
        catalogs.decide(db.scope(unitId, batchId), id, input);
        return ApiResponse.ok(null);
    }

    @PostMapping("/catalogs/{id}/publish")
    public ApiResponse<Long> publish(@RequestParam String unitId, @RequestParam String batchId,
            @PathVariable long id, @RequestBody @Valid Publication input) {
        return ApiResponse.ok(catalogs.publish(db.scope(unitId, batchId, CATALOG_PUBLISH), id, input));
    }

    @PostMapping("/catalogs/{id}/withdraw")
    public ApiResponse<Void> withdraw(@RequestParam String unitId, @RequestParam String batchId, @PathVariable long id) {
        catalogs.withdraw(db.scope(unitId, batchId, CATALOG_PUBLISH), id);
        return ApiResponse.ok(null);
    }
}
