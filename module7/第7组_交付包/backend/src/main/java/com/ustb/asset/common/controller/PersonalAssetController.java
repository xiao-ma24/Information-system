package com.ustb.asset.common.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.common.service.PersonalAssetService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 个人资产视图接口（跨模块）
 * <p>
 * 路径前缀 /api/asset —— 不与四个业务模块的接口前缀冲突。
 */
@RestController
@RequestMapping("/api/asset")
@RequiredArgsConstructor
public class PersonalAssetController {

    private final PersonalAssetService personalAssetService;

    /** 查询某人占用的全部资产：工位 / 办公室 / 周转房 / 场地借用 */
    @GetMapping("/personal/{empId}")
    public Result<Map<String, Object>> personal(@PathVariable String empId) {
        return Result.success(personalAssetService.query(empId));
    }

    /** 全校资产占用概览 */
    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        return Result.success(personalAssetService.overview());
    }
}