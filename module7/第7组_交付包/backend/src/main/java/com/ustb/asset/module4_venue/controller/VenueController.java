package com.ustb.asset.module4_venue.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module4_venue.dto.BorrowQuery;
import com.ustb.asset.module4_venue.dto.BorrowRequest;
import com.ustb.asset.module4_venue.entity.Borrow;
import com.ustb.asset.module4_venue.entity.Room;
import com.ustb.asset.module4_venue.service.VenueService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 教学场地接口（成员 4）
 * <p>
 * 路径前缀 /api/venue —— 该前缀归本模块使用，其他模块不得占用。
 */
@RestController
@RequestMapping("/api/venue")
@RequiredArgsConstructor
public class VenueController {

    private final VenueService venueService;

    /** 查询教学场地（不分页，供下拉框等使用） */
    @GetMapping("/rooms")
    public Result<List<Room>> rooms(@RequestParam(required = false) String subtype,
                                    @RequestParam(required = false) String orgId) {
        return Result.success(venueService.listVenuesBySubtype(subtype, orgId));
    }

    /** 分页查询教学场地：支持类型、楼栋、关键字筛选 */
    @GetMapping("/rooms/page")
    public Result<Map<String, Object>> roomsPage(
            @RequestParam(required = false) String subtype,
            @RequestParam(required = false) String buildingId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String labCategory,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "24") Integer pageSize) {
        return Result.success(venueService.pageVenues(subtype, buildingId, keyword, labCategory, pageNum, pageSize));
    }

    /** 楼栋列表（含各楼场地数） */
    @GetMapping("/buildings")
    public Result<List<Map<String, Object>>> buildings() {
        return Result.success(venueService.listBuildings());
    }

    /** 教室类型统计：各子类型的场地数与总容量 */
    @GetMapping("/rooms/stat")
    public Result<List<Map<String, Object>>> roomsStat() {
        return Result.success(venueService.statBySubtype());
    }

    /** 实验室专业类别统计：化学/物理/金工等 */
    @GetMapping("/labs/stat")
    public Result<List<Map<String, Object>>> labsStat() {
        return Result.success(venueService.statLabCategory());
    }

    /** 查询某场地某日已被占用的时段（用于前端时段选择时置灰） */
    @GetMapping("/occupied")
    public Result<List<Borrow>> occupied(
            @RequestParam String roomId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.success(venueService.listOccupied(roomId, date));
    }

    /** 提交借用申请 */
    @PostMapping("/borrow")
    public Result<Borrow> apply(@RequestBody @Valid BorrowRequest req) {
        // 身份校验：普通教师只能以本人工号提交，防止伪造 empId
        com.ustb.asset.common.auth.LoginUserInfo login =
                com.ustb.asset.common.auth.LoginContext.get();
        if (login != null && !login.isManager()) {
            req.setEmpId(login.empId());
        }
        Borrow b = venueService.apply(req);
        return Result.success("借用申请已提交，等待审核", b);
    }

    /** 分页查询借用记录 */
    @GetMapping("/borrow/page")
    public Result<Map<String, Object>> page(BorrowQuery query) {
        return Result.success(venueService.pageBorrow(query));
    }

    /** 审核借用申请：result 传 1 通过，2 退回；退回时 reason 记录原因 */
    @PostMapping("/borrow/{borrowId}/audit")
    public Result<Void> audit(@PathVariable Long borrowId,
                              @RequestParam String result,
                              @RequestParam String auditorId,
                              @RequestParam(required = false) String reason) {
        venueService.audit(borrowId, result, auditorId, reason);
        return Result.success("审核完成", null);
    }

    /** 撤销待审申请 */
    @DeleteMapping("/borrow/{borrowId}")
    public Result<Void> cancel(@PathVariable Long borrowId) {
        venueService.cancel(borrowId);
        return Result.success("申请已撤销", null);
    }

    /** 查询某场地的设备清单 */
    @GetMapping("/rooms/{roomId}/devices")
    public Result<List<Map<String, Object>>> devices(@PathVariable String roomId) {
        return Result.success(venueService.listDevices(roomId));
    }

    /** 查询可用资产（供设备关联时选择） */
    @GetMapping("/assets")
    public Result<List<Map<String, Object>>> assets(
            @RequestParam(required = false) String keyword) {
        return Result.success(venueService.listAssets(keyword));
    }

    /** 新增或更新场地设备关联 */
    @PostMapping("/rooms/{roomId}/devices")
    public Result<Void> saveDevice(@PathVariable String roomId,
                                   @RequestParam String assetId,
                                   @RequestParam(defaultValue = "1") Integer quantity) {
        venueService.saveDevice(roomId, assetId, quantity);
        return Result.success("设备关联已保存", null);
    }

    /** 撤除场地设备关联 */
    @DeleteMapping("/devices/{relId}")
    public Result<Void> removeDevice(@PathVariable Long relId) {
        venueService.removeDevice(relId);
        return Result.success("设备关联已撤除", null);
    }
}