package com.ustb.asset.module2_office.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module2_office.entity.AreaStandard;
import com.ustb.asset.module2_office.entity.OverAreaFee;
import com.ustb.asset.module2_office.entity.SpaceUsage;
import com.ustb.asset.module2_office.service.OfficeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 办公场地接口（成员 2：办公用房 + 办公工位）
 * <p>
 * 路径前缀 /api/office —— 该前缀归本模块使用。
 */
@RestController
@RequestMapping("/api/office")
@RequiredArgsConstructor
public class OfficeController {

    private final OfficeService officeService;

    // ==================== 空间查询 ====================

    /** 分页查询空间。roomType：01 用房，02 工位，不传则为全部 */
    @GetMapping("/spaces")
    public Result<Map<String, Object>> spaces(
            @RequestParam(required = false) String roomType,
            @RequestParam(required = false) String buildingId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String orgId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(
                officeService.pageSpaces(roomType, buildingId, keyword, status, orgId, pageNum, pageSize));
    }

    /** 楼栋列表 */
    @GetMapping("/buildings")
    public Result<List<Map<String, Object>>> buildings() {
        return Result.success(officeService.listBuildings());
    }

    /** 空间类型统计 */
    @GetMapping("/stat")
    public Result<List<Map<String, Object>>> stat() {
        return Result.success(officeService.statByType());
    }

    // ==================== 分配管理 ====================

    /** 分页查询当前占用登记 */
    @GetMapping("/usage")
    public Result<Map<String, Object>> usage(
            @RequestParam(required = false) Integer usageType,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(
                officeService.pageUsage(usageType, keyword, pageNum, pageSize));
    }

    /** 分配：usageType 1 用房，2 工位 */
    @PostMapping("/assign")
    public Result<SpaceUsage> assign(@RequestParam String roomId,
                                     @RequestParam String empId,
                                     @RequestParam Integer usageType,
                                     @RequestParam String startDate) {
        SpaceUsage u = officeService.assign(roomId, empId, usageType, startDate);
        return Result.success("分配成功", u);
    }

    /** 释放 */
    @PostMapping("/usage/{usageId}/release")
    public Result<Void> release(@PathVariable Long usageId,
                                @RequestParam String endDate) {
        officeService.release(usageId, endDate);
        return Result.success("已释放", null);
    }

    /** 变更（先释放后占用） */
    @PostMapping("/usage/{usageId}/transfer")
    public Result<Map<String, Object>> transfer(@PathVariable Long usageId,
                                                @RequestParam String newRoomId,
                                                @RequestParam String changeDate) {
        return Result.success("变更成功",
                officeService.transfer(usageId, newRoomId, changeDate));
    }

    // ==================== 面积标准 ====================

    /** 面积标准列表 */
    @GetMapping("/standards")
    public Result<List<AreaStandard>> standards() {
        return Result.success(officeService.listStandards());
    }

    /** 保存面积标准 */
    @PostMapping("/standards")
    public Result<Void> saveStandard(@RequestParam String title,
                                     @RequestParam BigDecimal requiredArea,
                                     @RequestParam String validFrom,
                                     @RequestParam(required = false) String remark) {
        officeService.saveStandard(title, requiredArea, validFrom, remark);
        return Result.success("面积标准已保存", null);
    }

    // ==================== 超标计费 ====================

    /** 计费单分页 */
    @GetMapping("/fees")
    public Result<Map<String, Object>> fees(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String payStatus,
            @RequestParam(required = false) Integer feeYear,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(
                officeService.pageFees(keyword, payStatus, feeYear, pageNum, pageSize));
    }

    /** 单条计费 */
    @PostMapping("/fees/calc")
    public Result<OverAreaFee> calc(@RequestParam Long usageId,
                                    @RequestParam(defaultValue = "2026") Integer year) {
        return Result.success("计费完成", officeService.calcFee(usageId, year));
    }

    /** 批量计费 */
    @PostMapping("/fees/batch")
    public Result<Map<String, Object>> batchCalc(
            @RequestParam(defaultValue = "2026") Integer year) {
        return Result.success("批量计费完成", officeService.batchCalcFee(year));
    }

    /** 缴费登记 */
    @PostMapping("/fees/{feeId}/pay")
    public Result<Void> pay(@PathVariable Long feeId) {
        officeService.payFee(feeId);
        return Result.success("缴费已登记", null);
    }

    /** 计费统计 */
    @GetMapping("/fees/stat")
    public Result<List<Map<String, Object>>> feeStat() {
        return Result.success(officeService.statFee());
    }

    /** 单价 */
    @GetMapping("/unit-price")
    public Result<BigDecimal> unitPrice() {
        return Result.success(officeService.getUnitPrice());
    }
}