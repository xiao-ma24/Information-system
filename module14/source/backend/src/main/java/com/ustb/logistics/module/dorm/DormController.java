package com.ustb.logistics.module.dorm;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.BizException;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 宿舍管理接口。
 *
 * 权限：
 *   学生 / 教职工      —— 提交住宿、退宿申请，查看自己的申请
 *   公寓管理员         —— 物业服务中心 + 岗位含「宿管」：台账、审批、入住、退宿、调换
 *   系统管理员         —— 只读
 *
 * <pre>
 * GET  /api/dorms/overview              台账总览
 * GET  /api/dorms/buildings             楼栋列表
 * GET  /api/dorms/rooms                 房间列表
 * GET  /api/dorms/rooms/{id}/beds       房间床位
 * GET  /api/dorms/free-beds             空床位（审批时选床用）
 * GET  /api/dorms/applies               申请列表
 * GET  /api/dorms/applies/{id}          申请详情
 * POST /api/dorms/applies               提交申请
 * PUT  /api/dorms/applies/{id}/approve  审批
 * POST /api/dorms/applies/{id}/checkin  办理入住
 * POST /api/dorms/applies/{id}/checkout 办理退宿
 * POST /api/dorms/changes               调换床位
 * GET  /api/dorms/checkins              入住记录
 * GET  /api/dorms/changes/list          调换记录
 * GET  /api/dorms/checkouts             退宿记录
 * </pre>
 */
@RestController
@RequestMapping("/api/dorms")
public class DormController {

    private final DormService service;
    private final AccessService access;

    public DormController(DormService service, AccessService access) {
        this.service = service;
        this.access = access;
    }

    /** 台账类：公寓管理员、系统管理员可看；学生看不到别人的房间 */
    private CurrentUser requireDormStaff() {
        CurrentUser user = access.current();
        access.require(access.isDormManager(user) || access.isSysAdmin(user), user, "使用宿舍台账");
        return user;
    }

    // ---------------- 台账 ----------------

    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview() {
        requireDormStaff();
        return ApiResult.ok(service.overview());
    }

    @GetMapping("/buildings")
    public ApiResult<List<Map<String, Object>>> buildings() {
        requireDormStaff();
        return ApiResult.ok(service.buildings());
    }

    @GetMapping("/rooms")
    public ApiResult<List<Map<String, Object>>> rooms(
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) Integer status) {
        requireDormStaff();
        return ApiResult.ok(service.rooms(buildingId, status));
    }

    @GetMapping("/rooms/{id}/beds")
    public ApiResult<List<Map<String, Object>>> beds(@PathVariable Long id) {
        requireDormStaff();
        return ApiResult.ok(service.beds(id));
    }

    @GetMapping("/free-beds")
    public ApiResult<List<Map<String, Object>>> freeBeds(
            @RequestParam(required = false) Long buildingId) {
        requireDormStaff();
        return ApiResult.ok(service.freeBeds(buildingId));
    }

    @GetMapping("/checkins")
    public ApiResult<List<Map<String, Object>>> checkins(
            @RequestParam(required = false) Long personId,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo) {
        CurrentUser user = access.current();
        if (access.isSelfOnly(user)) {
            access.require(access.canApplyDorm(user), user, "查看入住记录（仅学生）");
            personId = user.personId();      // 学生只能看自己的
        } else {
            requireDormStaff();
        }
        return ApiResult.ok(service.checkins(personId, dateFrom, dateTo));
    }

    @GetMapping("/changes/list")
    public ApiResult<List<Map<String, Object>>> changes(
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo) {
        requireDormStaff();
        return ApiResult.ok(service.changes(dateFrom, dateTo));
    }

    @GetMapping("/checkouts")
    public ApiResult<List<Map<String, Object>>> checkouts(
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo) {
        requireDormStaff();
        return ApiResult.ok(service.checkouts(dateFrom, dateTo));
    }

    // ---------------- 申请 ----------------

    @GetMapping("/applies")
    public ApiResult<PageResult<Map<String, Object>>> applies(
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) Long applicantId,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        CurrentUser user = access.current();
        if (access.isSelfOnly(user)) {
            access.require(access.canApplyDorm(user), user, "查看住宿申请（仅学生）");
            applicantId = user.personId();
        } else {
            requireDormStaff();
        }
        return ApiResult.ok(service.applies(status, type, applicantId, dateFrom, dateTo, page, size));
    }

    @GetMapping("/applies/{id}")
    public ApiResult<Map<String, Object>> applyDetail(@PathVariable Long id) {
        CurrentUser user = access.current();
        Map<String, Object> row = service.applyDetail(id);
        if (access.isSelfOnly(user)) {
            Long owner = ((Number) row.get("applicant_id")).longValue();
            if (!owner.equals(user.personId())) {
                throw new BizException(403, "只能查看自己的住宿申请");
            }
        } else {
            requireDormStaff();
        }
        return ApiResult.ok(row);
    }

    /** 提交申请：**仅学生**（教职工不参与学生公寓） */
    @PostMapping("/applies")
    public ApiResult<Map<String, Object>> submit(@RequestBody ApplyReq req) {
        CurrentUser user = access.current();
        access.require(access.canApplyDorm(user), user, "提交住宿/退宿申请（仅学生）");
        // 院系/部门没填就取登录人档案里的值（申请表该字段非空）
        String dept = (req.department() == null || req.department().isBlank())
                ? user.department() : req.department();
        return ApiResult.ok(service.submitApply(req.applyType(), user.personId(),
                dept, req.semester(), req.roomType(),
                req.expectCheckinDate(), req.expectCheckoutDate(), req.applyReason()));
    }

    /** 审批：公寓管理员 */
    @PutMapping("/applies/{id}/approve")
    public ApiResult<Map<String, Object>> approve(@PathVariable Long id, @RequestBody ApproveReq req) {
        CurrentUser user = access.current();
        access.require(access.isDormManager(user), user, "审批住宿申请");
        return ApiResult.ok(service.approve(id, user.personId(), req.pass(), req.opinion(), req.bedId()));
    }

    /** 办理入住：公寓管理员 */
    @PostMapping("/applies/{id}/checkin")
    public ApiResult<Map<String, Object>> checkin(@PathVariable Long id,
                                                  @RequestParam(required = false) String checkinDate) {
        CurrentUser user = access.current();
        access.require(access.isDormManager(user), user, "办理入住");
        return ApiResult.ok(service.checkin(id, user.personId(), checkinDate));
    }

    /** 办理退宿：公寓管理员 */
    @PostMapping("/applies/{id}/checkout")
    public ApiResult<Map<String, Object>> checkout(@PathVariable Long id, @RequestBody CheckoutReq req) {
        CurrentUser user = access.current();
        access.require(access.isDormManager(user), user, "办理退宿");
        return ApiResult.ok(service.checkout(id, user.personId(), req.itemCheckResult(),
                req.settlementAmount(), req.checkoutDate(), req.remark()));
    }

    /** 调换床位：公寓管理员 */
    @PostMapping("/changes")
    public ApiResult<Map<String, Object>> change(@RequestBody ChangeReq req) {
        CurrentUser user = access.current();
        access.require(access.isDormManager(user), user, "办理床位调换");
        return ApiResult.ok(service.change(req.personId(), req.newBedId(), req.reason(), user.personId()));
    }

    // ---------------- 请求体 ----------------

    public record ApplyReq(Integer applyType, String department, String semester, String roomType,
                           String expectCheckinDate, String expectCheckoutDate, String applyReason) {
    }

    public record ApproveReq(Boolean pass, String opinion, Long bedId) {
    }

    public record CheckoutReq(Integer itemCheckResult, BigDecimal settlementAmount,
                              String checkoutDate, String remark) {
    }

    public record ChangeReq(Long personId, Long newBedId, String reason) {
    }
}
