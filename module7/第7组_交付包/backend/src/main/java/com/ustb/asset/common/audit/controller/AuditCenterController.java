package com.ustb.asset.common.audit.controller;

import com.ustb.asset.common.audit.service.AuditCenterService;
import com.ustb.asset.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 审核中心
 * <p>
 * 集中处理三类待审事项，避免审核功能散落在各业务模块里：
 * <ul>
 *   <li>教学场地借用</li>
 *   <li>设备资产借用（含校内、校外两级）</li>
 *   <li>人才住房资格</li>
 * </ul>
 * 全部接口仅管理人员可用。
 */
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditCenterController {

    private final AuditCenterService auditCenterService;

    /**
     * 待办汇总：各类待审数量，用于导航角标。
     */
    @GetMapping("/summary")
    public Result<Map<String, Object>> summary() {
        return Result.success(auditCenterService.summary());
    }

    /**
     * 待审列表。
     *
     * @param type 类型：venue / equipment / talent，不传则全部
     */
    @GetMapping("/pending")
    public Result<Map<String, Object>> pending(
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(auditCenterService.pending(type, page, pageSize));
    }

    /**
     * 审核。
     *
     * @param type  类型：venue / equipment / talent
     * @param id    业务主键（借用编号 / 工号）
     * @param body  { pass: true/false, remark: '审核意见' }
     */
    @PostMapping("/{type}/{id}")
    public Result<Void> audit(@PathVariable String type,
                              @PathVariable String id,
                              @RequestBody Map<String, Object> body) {
        boolean pass = Boolean.TRUE.equals(body.get("pass"));
        String remark = body.get("remark") == null ? null : String.valueOf(body.get("remark"));
        auditCenterService.audit(type, id, pass, remark);
        return Result.success(pass ? "审核通过" : "已驳回", null);
    }

    /**
     * 已审记录查询。
     */
    @GetMapping("/history")
    public Result<Map<String, Object>> history(
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(auditCenterService.history(type, page, pageSize));
    }
}