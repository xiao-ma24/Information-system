package com.ustb.asset.common.apply.controller;

import com.ustb.asset.common.apply.service.MyApplyService;
import com.ustb.asset.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 我的申请
 * <p>
 * 教师查看自己提交的全部申请及其审核进度：
 * 场地借用、设备借用、人才住房资格。
 * 普通教师只能看自己的；管理人员传入 empId 可查任意人。
 */
@RestController
@RequestMapping("/api/my-apply")
@RequiredArgsConstructor
public class MyApplyController {

    private final MyApplyService myApplyService;

    /** 我的申请列表 */
    @GetMapping
    public Result<Map<String, Object>> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String empId) {
        return Result.success(myApplyService.list(type, empId));
    }

    /** 我的申请统计（各状态数量） */
    @GetMapping("/stat")
    public Result<Map<String, Object>> stat(@RequestParam(required = false) String empId) {
        return Result.success(myApplyService.stat(empId));
    }

    /** 可借的场地列表（供申请时选择） */
    @GetMapping("/venue-options")
    public Result<List<Map<String, Object>>> venueOptions(
            @RequestParam(required = false) String keyword) {
        return Result.success(myApplyService.venueOptions(keyword));
    }

    /** 可借的设备列表（供申请时选择） */
    @GetMapping("/asset-options")
    public Result<List<Map<String, Object>>> assetOptions(
            @RequestParam(required = false) String keyword) {
        return Result.success(myApplyService.assetOptions(keyword));
    }
}