package com.ustb.asset.module5_equipment.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module5_equipment.service.AssetScrapService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 资产报废管理
 * <p>
 * 挂在设备资产模块下，路径前缀 /api/equipment/scrap。
 * <p>
 * 流程：申请报废 → 管理人员审批 → 通过后资产状态置为「报废」。
 * 按需求简化，不涉及折旧率与损耗率计算。
 */
@RestController
@RequestMapping("/api/equipment/scrap")
@RequiredArgsConstructor
public class AssetScrapController {

    private final AssetScrapService scrapService;

    /** 提交报废申请 */
    @PostMapping("/apply")
    public Result<Map<String, Object>> apply(@RequestParam String assetId,
                                             @RequestParam String reason) {
        return Result.success(scrapService.apply(assetId, reason));
    }

    /** 审批报废申请 */
    @PostMapping("/{scrapId}/audit")
    public Result<Map<String, Object>> audit(@PathVariable Long scrapId,
                                             @RequestParam Boolean pass,
                                             @RequestParam(required = false) String opinion) {
        return Result.success(scrapService.audit(scrapId, Boolean.TRUE.equals(pass), opinion));
    }

    /** 报废记录分页 */
    @GetMapping("/page")
    public Result<Map<String, Object>> page(
            @RequestParam(required = false) String auditStatus,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(scrapService.page(auditStatus, keyword, pageNum, pageSize));
    }

    /** 我提交的报废申请（普通教师查看自己提的） */
    @GetMapping("/mine")
    public Result<Map<String, Object>> mine(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(scrapService.myScraps(pageNum, pageSize));
    }

    /** 报废统计 */
    @GetMapping("/stat")
    public Result<Map<String, Object>> stat() {
        return Result.success(scrapService.stat());
    }

    /** 可申请报废的资产列表 */
    @GetMapping("/scrapable")
    public Result<List<Map<String, Object>>> scrapable(
            @RequestParam(required = false) String keyword) {
        return Result.success(scrapService.scrapableAssets(keyword));
    }
}