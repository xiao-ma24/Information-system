package com.ustb.logistics.module.notice;

import com.ustb.logistics.common.ApiResult;
import com.ustb.logistics.common.BizException;
import com.ustb.logistics.module.auth.AccessService;
import com.ustb.logistics.module.auth.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 公告接口。
 *
 * 权限：
 *   学生 / 教职工   —— 只能看「已发布」的公告
 *   后勤员工 / 部门管理员 / 系统管理员 —— 可起草、提交审核、看全部状态
 *   办公室           —— 审核（通过 / 退回）、撤回
 *
 * <pre>
 * GET    /api/notices                 列表
 * GET    /api/notices/{id}            详情（含正文文件信息）
 * GET    /api/notices/files           可选正文文件
 * GET    /api/notices/statistics      各状态数量
 * POST   /api/notices                 新建草稿
 * PUT    /api/notices/{id}/submit     提交审核
 * PUT    /api/notices/{id}/review     审核（办公室）
 * PUT    /api/notices/{id}/withdraw   撤回（办公室）
 * DELETE /api/notices/{id}            删除（仅草稿 / 已退回）
 * </pre>
 */
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService service;
    private final AccessService access;

    public NoticeController(NoticeService service, AccessService access) {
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
        // 服务对象只能看已发布的
        Boolean publishedOnly = access.isSelfOnly(user) ? Boolean.TRUE : null;
        return ApiResult.ok(service.list(status, type, publishedOnly, dateFrom, dateTo));
    }

    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable Long id) {
        CurrentUser user = access.current();
        Map<String, Object> row = service.detail(id);
        int status = ((Number) row.get("notice_status")).intValue();
        if (access.isSelfOnly(user) && status != 2) {
            throw new BizException(403, "该公告尚未发布");
        }
        return ApiResult.ok(row);
    }

    @GetMapping("/files")
    public ApiResult<List<Map<String, Object>>> files() {
        access.current();
        return ApiResult.ok(service.availableFiles());
    }

    @GetMapping("/statistics")
    public ApiResult<Map<String, Object>> statistics() {
        access.current();
        return ApiResult.ok(service.statistics());
    }

    /** 起草：后勤内部人员 */
    /** 起草：仅部门管理员 */
    @PostMapping
    public ApiResult<Map<String, Object>> create(@RequestBody CreateReq req) {
        CurrentUser user = access.current();
        access.require(access.isDeptAdmin(user), user, "起草公告（仅部门管理员）");
        return ApiResult.ok(service.create(req.title(), req.noticeType(), req.contentFileId(), user.personId()));
    }

    /** 提交审核：部门管理员只能提交自己的草稿 */
    /** 编辑草稿/被退回的公告 */
    @PutMapping("/{id}")
    public ApiResult<Map<String, Object>> update(@PathVariable Long id, @RequestBody CreateReq req) {
        CurrentUser user = access.current();
        access.require(access.isDeptAdmin(user) || access.isOffice(user), user, "编辑公告");
        return ApiResult.ok(service.update(id, req.title(), req.noticeType(), req.contentFileId(),
                user.personId(), access.isOffice(user)));
    }

    @PutMapping("/{id}/submit")
    public ApiResult<Map<String, Object>> submit(@PathVariable Long id) {
        CurrentUser user = access.current();
        access.require(access.isDeptAdmin(user), user, "提交公告审核（仅部门管理员）");
        Map<String, Object> row = service.detail(id);
        Long publisher = row.get("publisher_id") == null ? null : ((Number) row.get("publisher_id")).longValue();
        if (publisher == null || !publisher.equals(user.personId())) {
            throw new BizException(403, "只能提交自己起草的公告");
        }
        return ApiResult.ok(service.submit(id));
    }

    /** 审核：办公室 */
    @PutMapping("/{id}/review")
    public ApiResult<Map<String, Object>> review(@PathVariable Long id, @RequestBody ReviewReq req) {
        CurrentUser user = access.current();
        access.require(access.isOffice(user), user, "审核公告（需办公室）");
        return ApiResult.ok(service.review(id, user.personId(), req.pass(), req.opinion()));
    }

    /** 撤回：办公室 */
    @PutMapping("/{id}/withdraw")
    public ApiResult<Map<String, Object>> withdraw(@PathVariable Long id) {
        CurrentUser user = access.current();
        access.require(access.isOffice(user), user, "撤回公告（需办公室）");
        return ApiResult.ok(service.withdraw(id));
    }

    /** 删除：办公室（后勤员工只能看，不能删） */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        CurrentUser user = access.current();
        access.require(access.isOffice(user), user, "删除公告（需办公室）");
        service.delete(id);
        return ApiResult.ok();
    }

    public record CreateReq(String title, String noticeType, Long contentFileId) {
    }

    public record ReviewReq(Boolean pass, String opinion) {
    }
}
