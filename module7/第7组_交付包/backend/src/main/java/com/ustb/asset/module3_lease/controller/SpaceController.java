package com.ustb.asset.module3_lease.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module3_lease.entity.Space;
import com.ustb.asset.module3_lease.service.SpaceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/spaces")
public class SpaceController {

    private final SpaceService spaceService;

    public SpaceController(SpaceService spaceService) {
        this.spaceService = spaceService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) Integer status,
                                                       @RequestParam(required = false) String building,
                                                       @RequestParam(required = false) String keyword) {
        return Result.success(spaceService.list(status, building, keyword));
    }

    @GetMapping("/vacant")
    public Result<List<Space>> vacant() {
        return Result.success(spaceService.vacant());
    }

    @GetMapping("/buildings")
    public Result<List<String>> buildings() {
        return Result.success(spaceService.buildings());
    }

    @PostMapping
    public Result<Space> create(@RequestBody Space space) {
        return Result.success(spaceService.create(space));
    }

    @PutMapping("/{spaceId}")
    public Result<Space> update(@PathVariable String spaceId, @RequestBody Space space) {
        return Result.success(spaceService.update(spaceId, space));
    }
}
