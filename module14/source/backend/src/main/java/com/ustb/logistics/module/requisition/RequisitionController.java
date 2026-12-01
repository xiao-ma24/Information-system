package com.ustb.logistics.module.requisition;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 申领单接口（主单 + 明细）
 * <pre>
 * GET  /api/requisitions                        列表（状态/申领人/部门筛选，分页）
 * GET  /api/requisitions/{id}                   主单 + 明细
 * POST /api/requisitions                        新建申领（主单与明细一次提交，事务）
 * PUT  /api/requisitions/{id}/approve           单位负责人审批
 * PUT  /api/requisitions/{id}/plan-check        计划管理科核对（通过 / 退回）
 * PUT  /api/requisitions/{id}/budget-check      财务室预算核对（通过 / 退回）
 *                                               通过后自动生成最终申领单（终态），之后移交物资管理组
 * PUT  /api/requisitions/{id}/cancel            取消
 * GET  /api/requisitions/statistics             状态分布
 * GET  /api/requisitions/statistics/dept        按部门统计
 * </pre>
 */
@RestController
@RequestMapping("/api/requisitions")
public class RequisitionController {

    private final RequisitionService service;
    private final AccessService access;

    public RequisitionController(RequisitionService service, AccessService access) {
        this.service = service;
        this.access = access;
    }

    @GetMapping
    public ApiResult<PageResult<Map<String, Object>>> list(
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Long applicantId,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        // 后勤员工只能看本部门的申领；部门管理员 / 财务 / 系统管理员可看全校
        CurrentUser user = access.current();
        String dept = department;
        if (AccessService.STAFF.equals(user.role())) {
            dept = user.department();
        }
        return ApiResult.ok(service.list(status, applicantId, dept, dateFrom, dateTo, page, size));
    }

    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResult.ok(service.detail(id));
    }

    @PostMapping
    public ApiResult<Map<String, Object>> create(@RequestBody CreateReq req) {
        CurrentUser user = access.current();
        access.require(access.canSubmitRequisition(user), user, "提交申领");
        List<RequisitionService.ItemReq> items = req.items() == null
                ? List.of()
                : req.items().stream()
                .map(i -> new RequisitionService.ItemReq(i.itemType(), i.itemId(), i.quantity()))
                .toList();
        // 后勤员工只能为自己申领；部门管理员可代录
        Long applicantId = access.isDeptAdmin(user)
                ? (req.applicantId() == null ? user.personId() : req.applicantId())
                : user.personId();
        String dept = (req.department() == null || req.department().isBlank())
                ? user.department() : req.department();
        return ApiResult.ok(service.create(applicantId, dept, req.purpose(), items));
    }

    /** 单位负责人审批：仅部门管理员 */
    @PutMapping("/{id}/approve")
    public ApiResult<Map<String, Object>> approve(@PathVariable Long id, @RequestBody ApproveReq req) {
        CurrentUser approver = access.current();
        access.require(access.isOffice(approver), approver, "审批申领单（仅办公室）");
        return ApiResult.ok(service.approve(id, approver.personId(), req.pass(), req.reason()));
    }

    /** 计划管理科核对：仅部门管理员 */
    @PutMapping("/{id}/plan-check")
    public ApiResult<Map<String, Object>> planCheck(@PathVariable Long id, @RequestBody CheckReq req) {
        access.require(access.canPlanCheck(access.current()), access.current(), "做计划核对（需计划管理科的部门管理员）");
        return ApiResult.ok(service.planCheck(id, req.checkBy(), req.pass(), req.remark()));
    }

    /** 预算核对：仅财务。通过后自动生成最终申领单（终态） */
    @PutMapping("/{id}/budget-check")
    public ApiResult<Map<String, Object>> budgetCheck(@PathVariable Long id, @RequestBody CheckReq req) {
        access.require(access.canBudgetCheck(access.current()), access.current(), "做预算核对（需财务室人员）");
        return ApiResult.ok(service.budgetCheck(id, req.checkBy(), req.pass(), req.remark()));
    }

    @PutMapping("/{id}/cancel")
    public ApiResult<Map<String, Object>> cancel(@PathVariable Long id) {
        CurrentUser user = access.current();
        Map<String, Object> row = service.detail(id);
        Long applicant = row.get("applicant_id") == null ? null : ((Number) row.get("applicant_id")).longValue();
        access.require(applicant != null && applicant.equals(user.personId()), user, "取消申领单（仅本人）");
        return ApiResult.ok(service.cancel(id));
    }

    @GetMapping("/statistics")
    public ApiResult<List<Map<String, Object>>> statistics() {
        return ApiResult.ok(service.statistics());
    }

    @GetMapping("/statistics/dept")
    public ApiResult<List<Map<String, Object>>> statisticsByDept() {
        return ApiResult.ok(service.statisticsByDept());
    }

    public record ItemDto(Integer itemType, Long itemId, BigDecimal quantity) {
    }

    public record CreateReq(Long applicantId,
                            String department,
                            String purpose,
                            List<ItemDto> items) {
    }

    public record ApproveReq(Boolean pass, String reason) {
    }

    public record CheckReq(Long checkBy, Boolean pass, String remark) {
    }
}
