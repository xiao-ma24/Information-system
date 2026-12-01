package com.ustb.asset.common.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.common.service.OperationLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 操作日志查询接口
 * <p>
 * 各模块的业务操作会自动写入日志，这里只提供查询。
 */
@RestController
@RequestMapping("/api/log")
@RequiredArgsConstructor
public class OperationLogController {

    private final OperationLogService logService;

    /** 分页查询操作日志 */
    @GetMapping("/page")
    public Result<Map<String, Object>> page(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String empId,
            @RequestParam(required = false) String operType,
            @RequestParam(required = false) String tableName) {
        return Result.success(logService.page(pageNum, pageSize, empId, operType, tableName));
    }

    /** 操作类型选项 */
    @GetMapping("/types")
    public Result<List<Map<String, Object>>> types() {
        return Result.success(logService.operTypes());
    }
}