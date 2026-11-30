package com.ustb.logistics.module.repair;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.BizException;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 报修工单接口
 * <pre>
 * GET    /api/repair-orders                     列表（学生/教职工只能看到自己的）
 * GET    /api/repair-orders/{id}                详情（本人或内部人员）
 * POST   /api/repair-orders                     新建工单（单号自动生成）
 * PUT    /api/repair-orders/{id}/status         受理 / 完成 / 取消（仅内部人员）
 * GET    /api/repair-orders/statistics          按状态统计
 * GET    /api/repair-orders/statistics/fault    按故障类型统计
 * </pre>
 */
@RestController
@RequestMapping("/api/repair-orders")
public class RepairOrderController {

    private final RepairOrderService service;
    private final AccessService access;

    public RepairOrderController(RepairOrderService service, AccessService access) {
        this.service = service;
        this.access = access;
    }

    @GetMapping
    public ApiResult<PageResult<Map<String, Object>>> list(
            @RequestParam(required = false) String orderNo,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Long reporterId,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        CurrentUser user = access.current();
        // 学生 / 教职工：忽略前端传的 reporterId，强制只看自己
        Long effective = access.effectiveReporterId(user, reporterId);
        // 后勤员工 / 公寓管理员：按「本部门 + 未分配 + 本人」过滤
        boolean deptScope = access.canViewDeptRepairs(user);
        String dept = deptScope ? user.department() : null;
        Long me = deptScope ? user.personId() : null;
        return ApiResult.ok(service.list(orderNo, status, effective, dept, me, dateFrom, dateTo, page, size));
    }

    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable Long id) {
        CurrentUser user = access.current();
        Map<String, Object> row = service.detail(id);
        access.assertRepairVisible(user, row);
        return ApiResult.ok(row);
    }

    /**
     * 新建报修：**只有服务对象（学生、教职工）可以提交**。
     * 后勤内部人员不走这个入口 —— 他们的维修需求走内部工单或申领。
     */
    @PostMapping
    public ApiResult<Map<String, Object>> create(@RequestBody CreateReq req) {
        CurrentUser user = access.current();
        access.require(access.canSubmitRepair(user), user, "提交报修（仅学生与教职工可报修）");
        return ApiResult.ok(service.create(user.personId(), req.location(),
                req.faultType(), req.description(), req.urgency()));
    }

    /**
     * 状态变更，按目标状态分别鉴权：
     *   1 派发 → 部门管理员
     *   2 完成 → 只有该工单的处理人本人
     *   3 取消 → 报修人本人（未受理）或部门管理员
     */
    @PutMapping("/{id}/status")
    public ApiResult<Map<String, Object>> changeStatus(@PathVariable Long id, @RequestBody StatusReq req) {
        CurrentUser user = access.current();
        Map<String, Object> row = service.detail(id);
        access.assertRepairVisible(user, row);

        Integer status = req.status();
        if (status == null) {
            throw new BizException("目标状态不能为空");
        }
        switch (status) {
            case 1 -> access.require(access.canDispatch(user), user, "派发工单（财务室不参与维修派单）");
            case 2 -> access.requireHandler(user, row);
            case 3 -> access.requireReporterOrDeptAdmin(user, row);
            default -> { /* 其余状态由 service 校验 */ }
        }

        return ApiResult.ok(service.changeStatus(id, status, req.handlerId(),
                req.handleResult(), req.cancelReason()));
    }

    /** 统计同样按身份收窄：学生只看自己的，后勤员工看本部门，管理员看全校 */
    @GetMapping("/statistics")
    public ApiResult<List<Map<String, Object>>> statistics() {
        CurrentUser user = access.current();
        Long reporter = access.isSelfOnly(user) ? user.personId() : null;
        boolean deptScope = access.canViewDeptRepairs(user);
        return ApiResult.ok(service.statistics(reporter,
                deptScope ? user.department() : null,
                deptScope ? user.personId() : null));
    }

    @GetMapping("/statistics/fault")
    public ApiResult<List<Map<String, Object>>> statisticsByFault() {
        CurrentUser user = access.current();
        Long reporter = access.isSelfOnly(user) ? user.personId() : null;
        boolean deptScope = access.canViewDeptRepairs(user);
        return ApiResult.ok(service.statisticsByFaultType(reporter,
                deptScope ? user.department() : null,
                deptScope ? user.personId() : null));
    }

    /** 新建报修工单的请求体 */
    public record CreateReq(Long reporterId,
                            String location,
                            String faultType,
                            String description,
                            Integer urgency) {
    }

    /** 变更状态的请求体，按目标状态选填对应字段 */
    public record StatusReq(Integer status,
                            Long handlerId,
                            String handleResult,
                            String cancelReason) {
    }
}
