package com.ustb.asset.module5_equipment.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module5_equipment.entity.AssetBorrow;
import com.ustb.asset.module5_equipment.service.EquipmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 设备资产接口
 * <p>
 * 路径前缀 /api/equipment —— 覆盖计算机、电子设备、大型试验仪器等
 * 固定资产的台账查询、校内借用、校外借用（两级审核 + 租金）、归还。
 */
@RestController
@RequestMapping("/api/equipment")
@RequiredArgsConstructor
public class EquipmentController {

    private final EquipmentService equipmentService;

    // ==================== 资产台账 ====================

    /** 资产台账分页 */
    @GetMapping("/assets")
    public Result<Map<String, Object>> assets(
            @RequestParam(required = false) Integer assetType,
            @RequestParam(required = false) String assetStatus,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(
                equipmentService.pageAssets(assetType, assetStatus, keyword, pageNum, pageSize));
    }

    /** 资产类别统计 */
    @GetMapping("/assets/stat")
    public Result<List<Map<String, Object>>> assetStat() {
        return Result.success(equipmentService.statByType());
    }

    /** 资产详情（含借用历史） */
    @GetMapping("/assets/{assetId}")
    public Result<Map<String, Object>> assetDetail(@PathVariable String assetId) {
        return Result.success(equipmentService.assetDetail(assetId));
    }

    // ==================== 借用记录 ====================

    /** 借用记录分页。borrowScope：1 校外，2 校内 */
    @GetMapping("/borrows")
    public Result<Map<String, Object>> borrows(
            @RequestParam(required = false) String borrowStatus,
            @RequestParam(required = false) String borrowScope,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        return Result.success(
                equipmentService.pageBorrows(borrowStatus, borrowScope, keyword, pageNum, pageSize));
    }

    /** 校内借用登记（无需审核，不收费） */
    @PostMapping("/borrow")
    public Result<AssetBorrow> borrow(@RequestParam String assetId,
                                      @RequestParam String empId,
                                      @RequestParam String borrowDate,
                                      @RequestParam String dueDate,
                                      @RequestParam(required = false) String purpose) {
        // 身份校验：普通教师只能以本人工号提交，防止伪造 empId
        com.ustb.asset.common.auth.LoginUserInfo login =
                com.ustb.asset.common.auth.LoginContext.get();
        String actualEmpId = (login != null && !login.isManager()) ? login.empId() : empId;
        return Result.success("借用登记成功",
                equipmentService.borrow(assetId, actualEmpId, borrowDate, dueDate, purpose));
    }

    // ==================== 校外借用 ====================

    /** 校外借用申请：提交后进入两级审核，同时锁定资产 */
    @PostMapping("/borrow/offsite")
    public Result<AssetBorrow> applyOffsite(@RequestParam String assetId,
                                            @RequestParam String empId,
                                            @RequestParam String borrowerUnit,
                                            @RequestParam(required = false) String borrowerContact,
                                            @RequestParam String borrowDate,
                                            @RequestParam String dueDate,
                                            @RequestParam String purpose,
                                            @RequestParam(required = false) String contractNo) {
        return Result.success("校外借用申请已提交，等待审核",
                equipmentService.applyOffsite(assetId, empId, borrowerUnit, borrowerContact,
                        borrowDate, dueDate, purpose, contractNo));
    }

    /** 校外借用审核：stage 1 初审 / 2 终审；result 1 通过 / 2 驳回 */
    @PostMapping("/borrows/{borrowId}/audit")
    public Result<Map<String, Object>> audit(@PathVariable Long borrowId,
                                             @RequestParam Integer stage,
                                             @RequestParam String result,
                                             @RequestParam String auditorId,
                                             @RequestParam(required = false) String opinion) {
        return Result.success("审核完成",
                equipmentService.audit(borrowId, stage, result, auditorId, opinion));
    }

    /** 租金试算：不写库 */
    @GetMapping("/rent/preview")
    public Result<Map<String, Object>> previewRent(@RequestParam String assetId,
                                                   @RequestParam String borrowDate,
                                                   @RequestParam String dueDate) {
        return Result.success(
                equipmentService.previewRent(assetId, borrowDate, dueDate));
    }

    /** 租金费率表 */
    @GetMapping("/rent/rates")
    public Result<Map<String, String>> rentRates() {
        return Result.success(equipmentService.rentRates());
    }

    // ==================== 归还与统计 ====================

    /** 归还登记 */
    @PostMapping("/borrows/{borrowId}/return")
    public Result<Void> giveBack(@PathVariable Long borrowId,
                                 @RequestParam String returnDate) {
        equipmentService.giveBack(borrowId, returnDate);
        return Result.success("归还登记成功", null);
    }

    /** 借用统计 */
    @GetMapping("/borrows/stat")
    public Result<Map<String, Object>> borrowStat() {
        return Result.success(equipmentService.borrowStat());
    }

    /** 刷新逾期状态 */
    @PostMapping("/borrows/refresh-overdue")
    public Result<Integer> refreshOverdue(@RequestParam(required = false) String today) {
        int n = equipmentService.refreshOverdue(today);
        return Result.success("已刷新 " + n + " 条逾期记录", n);
    }
}