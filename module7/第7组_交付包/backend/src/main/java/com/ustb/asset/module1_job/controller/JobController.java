package com.ustb.asset.module1_job.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module1_job.service.JobService;
import com.ustb.asset.module2_office.entity.SpaceUsage;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 办公工位接口（成员 1）
 * <p>
 * 路径前缀 /api/job —— 该前缀归本模块使用。
 */
@RestController
@RequestMapping("/api/job")
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;

    /** 分页查询工位 */
    @GetMapping("/list")
    public Result<Map<String, Object>> list(
            @RequestParam(required = false) String buildingId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String orgId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(
                jobService.pageJobs(buildingId, keyword, status, orgId, pageNum, pageSize));
    }

    /** 楼栋列表 */
    @GetMapping("/buildings")
    public Result<List<Map<String, Object>>> buildings() {
        return Result.success(jobService.listBuildings());
    }

    /** 工位统计 */
    @GetMapping("/stat")
    public Result<Map<String, Object>> stat() {
        return Result.success(jobService.stat());
    }

    /** 工位占用记录分页 */
    @GetMapping("/usage")
    public Result<Map<String, Object>> usage(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String buildingId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(
                jobService.pageUsage(keyword, buildingId, pageNum, pageSize));
    }

    /** 查某人占用的全部工位 */
    @GetMapping("/by-employee/{empId}")
    public Result<List<Map<String, Object>>> byEmployee(@PathVariable String empId) {
        return Result.success(jobService.listByEmployee(empId));
    }

    /** 分配工位 */
    @PostMapping("/assign")
    public Result<SpaceUsage> assign(@RequestParam String roomId,
                                     @RequestParam String empId,
                                     @RequestParam String startDate) {
        return Result.success("工位分配成功",
                jobService.assign(roomId, empId, startDate));
    }

    /** 批量分配工位 */
    @PostMapping("/batch-assign")
    public Result<Map<String, Object>> batchAssign(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<String> roomIds = (List<String>) body.get("roomIds");
        String empId = (String) body.get("empId");
        String startDate = (String) body.get("startDate");
        return Result.success("批量分配完成",
                jobService.batchAssign(roomIds, empId, startDate));
    }

    /** 释放工位 */
    @PostMapping("/usage/{usageId}/release")
    public Result<Void> release(@PathVariable Long usageId,
                                @RequestParam String endDate) {
        jobService.release(usageId, endDate);
        return Result.success("已释放", null);
    }

    /** 工位变更：先释放原工位，再占用新工位（同一事务，失败则原工位不变） */
    @PostMapping("/usage/{usageId}/transfer")
    public Result<Map<String, Object>> transfer(@PathVariable Long usageId,
                                                @RequestParam String newRoomId,
                                                @RequestParam String changeDate) {
        return Result.success("工位变更成功",
                jobService.transfer(usageId, newRoomId, changeDate));
    }

    /** 人员调动：自动释放其名下所有工位 */
    @PostMapping("/release-by-employee")
    public Result<Map<String, Object>> releaseByEmployee(@RequestParam String empId,
                                                         @RequestParam String changeDate) {
        return Result.success("已释放该人员名下全部工位",
                jobService.releaseByEmployee(empId, changeDate));
    }
}