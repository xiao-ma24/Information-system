package com.ustb.asset.module_person.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module_person.entity.Employee;
import com.ustb.asset.module_person.service.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 人员接口（公共模块）
 * <p>
 * 路径前缀 /api/person —— 该前缀由公共模块统一使用，其他模块不得占用。
 */
@RestController
@RequestMapping("/api/person")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    /** 查询全部在职人员 */
    @GetMapping("/list")
    public Result<List<Employee>> list() {
        return Result.success(employeeService.listActive());
    }

    /** 按工号查询 */
    @GetMapping("/{empId}")
    public Result<Employee> getById(@PathVariable String empId) {
        Employee emp = employeeService.getById(empId);
        if (emp == null) {
            return Result.fail("人员不存在：" + empId);
        }
        return Result.success(emp);
    }
}