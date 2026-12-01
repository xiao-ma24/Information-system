package com.ustb.logistics.module.complaint;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.BizException;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 投诉接口。
 *
 * 权限：
 *   学生 / 教职工   —— 提交投诉、查看自己的投诉
 *   办公室           —— 查看全部、分派（指定责任部门与处理人）
 *   处理人本人       —— 办结
 *
 * <pre>
 * GET  /api/complaints              列表
 * GET  /api/complaints/{id}         详情 + 流转记录
 * GET  /api/complaints/statistics   各状态数量
 * POST /api/complaints              提交投诉
 * PUT  /api/complaints/{id}/assign  分派（办公室）
 * PUT  /api/complaints/{id}/close   办结（处理人本人）
 * </pre>
 */
@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService service;
    private final AccessService access;

    public ComplaintController(ComplaintService service, AccessService access) {
        this.service = service;
        this.access = access;
    }

    @GetMapping
    public ApiResult<List<Map<String, Object>>> list(
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo) {
        CurrentUser user = access.current();
        Long complainantId = access.isSelfOnly(user) ? user.personId() : null;
        Long handlerId = (!access.isSelfOnly(user) && !access.isOffice(user)) ? user.personId() : null;
        access.require(access.isSelfOnly(user) || access.isOffice(user) || handlerId != null, user, "查看投诉建议");
        return ApiResult.ok(service.list(status, type, complainantId, handlerId, dateFrom, dateTo));
    }

    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable Long id) {
        CurrentUser user = access.current();
        Map<String, Object> row = service.detail(id);
        boolean isHandler = row.get("handler_id") != null && ((Number) row.get("handler_id")).longValue() == user.personId();
        access.require(access.isSelfOnly(user) || access.isOffice(user) || isHandler, user, "查看投诉建议");
        if (access.isSelfOnly(user)) {
            Long owner = ((Number) row.get("complainant_id")).longValue();
            if (!owner.equals(user.personId())) {
                throw new BizException(403, "只能查看自己提交的投诉");
            }
        }
        return ApiResult.ok(row);
    }

    @GetMapping("/statistics")
    public ApiResult<Map<String, Object>> statistics() {
        CurrentUser user = access.current();
        access.require(access.isOffice(user), user, "查看投诉统计（需办公室）");
        return ApiResult.ok(service.statistics());
    }

    /** 提交投诉：学生、教职工 */
    @PostMapping
    public ApiResult<Map<String, Object>> create(@RequestBody CreateReq req) {
        CurrentUser user = access.current();
        access.require(access.isSelfOnly(user), user, "提交投诉（仅学生与教职工）");
        return ApiResult.ok(service.create(user.personId(), req.complaintTarget(),
                req.complaintType(), req.contentFileId()));
    }

    /** 分派：办公室 */
    @PutMapping("/{id}/assign")
    public ApiResult<Map<String, Object>> assign(@PathVariable Long id, @RequestBody AssignReq req) {
        CurrentUser user = access.current();
        access.require(access.isOffice(user), user, "分派投诉（需办公室）");
        return ApiResult.ok(service.assign(id, user.personId(), req.responsibleDept(), req.handlerId()));
    }

    /** 办结：办公室 */
    @PutMapping("/{id}/close")
    public ApiResult<Map<String, Object>> close(@PathVariable Long id, @RequestBody CloseReq req) {
        CurrentUser user = access.current();
        Map<String, Object> row = service.detail(id);
        Long handler = row.get("handler_id") == null ? null : ((Number) row.get("handler_id")).longValue();
        if (handler == null || !handler.equals(user.personId())) {
            throw new BizException(403, "只有该投诉的处理人可以办结");
        }
        return ApiResult.ok(service.close(id, user.personId(), req.result()));
    }

    public record CreateReq(String complaintTarget, String complaintType, Long contentFileId) {
    }

    public record AssignReq(String responsibleDept, Long handlerId) {
    }

    public record CloseReq(String result) {
    }
}
