package com.ustb.logistics.module.schedule;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.PageResult;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 排班接口
 * <pre>
 * GET    /api/schedules                    列表（日期区间 / 人员 / 状态筛选）
 * GET    /api/schedules/{id}               详情
 * POST   /api/schedules                    新建排班（校验同人同日同班次唯一）
 * PUT    /api/schedules/{id}/status        确认 / 取消
 * DELETE /api/schedules/{id}               删除
 * GET    /api/schedules/summary/daily      每日排班人数汇总
 * GET    /api/schedules/summary/workload   人员工作量排行
 * </pre>
 */
@RestController
@RequestMapping("/api/schedules")
public class ScheduleController {

    private final ScheduleService service;
    private final AccessService access;

    public ScheduleController(ScheduleService service, AccessService access) {
        this.service = service;
        this.access = access;
    }

    @GetMapping
    public ApiResult<PageResult<Map<String, Object>>> list(
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(required = false) Long personId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        CurrentUser user = access.current();
        // 后勤员工 / 公寓管理员只看本部门；部门管理员、系统管理员看全校
        String deptScope = AccessService.STAFF.equals(user.role()) ? user.department() : null;
        return ApiResult.ok(service.list(dateFrom, dateTo, personId, status, deptScope, page, size));
    }

    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResult.ok(service.detail(id));
    }

    /** 编制排班：仅部门管理员 */
    @PostMapping
    public ApiResult<Map<String, Object>> create(@RequestBody CreateReq req) {
        CurrentUser user = access.current();
        access.require(access.canManageSchedule(user), user, "编制排班");
        return ApiResult.ok(service.create(req.personId(), req.workDate(), req.shiftType(),
                req.startTime(), req.endTime(), req.workArea(), user.personId()));
    }

    /**
     * 状态变更（确认 / 取消）：**只能操作自己的排班**。
     * 管理员的权限体现在「编制 / 删除」，而不是替别人确认排班。
     */
    @PutMapping("/{id}/status")
    public ApiResult<Map<String, Object>> changeStatus(@PathVariable Long id, @RequestBody StatusReq req) {
        CurrentUser user = access.current();
        Map<String, Object> row = service.detail(id);
        boolean isOwner = row.get("person_id") != null
                && ((Number) row.get("person_id")).longValue() == user.personId();
        if (!isOwner) {
            throw new com.ustb.logistics.common.BizException(403, "只能确认或取消自己的排班");
        }
        return ApiResult.ok(service.changeStatus(id, req.status()));
    }

    /** 删除排班：仅部门管理员 */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        CurrentUser user = access.current();
        access.require(access.canManageSchedule(user), user, "删除排班");
        service.delete(id);
        return ApiResult.ok();
    }

    @GetMapping("/summary/daily")
    public ApiResult<List<Map<String, Object>>> daily(
            @RequestParam String dateFrom,
            @RequestParam String dateTo) {
        CurrentUser user = access.current();
        // 后勤员工只看本部门汇总；部门管理员、系统管理员看全校
        String deptScope = AccessService.STAFF.equals(user.role()) ? user.department() : null;
        return ApiResult.ok(service.dailySummary(dateFrom, dateTo, deptScope));
    }

    @GetMapping("/summary/workload")
    public ApiResult<List<Map<String, Object>>> workload(
            @RequestParam String dateFrom,
            @RequestParam String dateTo) {
        CurrentUser user = access.current();
        String deptScope = AccessService.STAFF.equals(user.role()) ? user.department() : null;
        return ApiResult.ok(service.workload(dateFrom, dateTo, deptScope));
    }

    public record CreateReq(Long personId,
                            String workDate,
                            String shiftType,
                            String startTime,
                            String endTime,
                            String workArea) {
    }

    public record StatusReq(Integer status) {
    }
}
