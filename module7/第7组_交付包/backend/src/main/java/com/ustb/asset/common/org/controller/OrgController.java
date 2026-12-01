package com.ustb.asset.common.org.controller;

import com.ustb.asset.common.org.service.OrgService;
import com.ustb.asset.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 部门关系接口
 * <p>
 * 供前端判断「房间能否分配给某人」时使用。
 */
@RestController
@RequestMapping("/api/org")
@RequiredArgsConstructor
public class OrgController {

    private final OrgService orgService;

    /** 二级单位列表（学院级），供下拉框用 */
    @GetMapping("/colleges")
    public Result<List<Map<String, Object>>> colleges() {
        return Result.success(orgService.listColleges());
    }

    /**
     * 查询某人的可分配房间范围。
     * <p>
     * 返回其二级单位（学院）及下属部门编号，
     * 前端据此限制「分配工位/用房」时可选的人员。
     */
    @GetMapping("/emp-scope")
    public Result<Map<String, Object>> empScope(@RequestParam String empId) {
        List<String> ids = orgService.allocatableOrgIds(empId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("empId", empId);
        m.put("collegeName", ids.isEmpty() ? "-" : orgService.nameOf(ids.get(0)));
        m.put("orgIds", ids);
        return Result.success(m);
    }

    /**
     * 查询某房间可分配的人员范围：即房间归属二级单位下的所有人。
     */
    @GetMapping("/room-scope")
    public Result<Map<String, Object>> roomScope(@RequestParam String roomId) {
        return Result.success(orgService.roomScope(roomId));
    }
}