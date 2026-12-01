package com.ustb.asset.module3_lease.controller;

import com.ustb.asset.common.result.Result;
import com.ustb.asset.module3_lease.service.LeaseEmployeeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/employees")
public class LeaseEmployeeController {

    private final LeaseEmployeeService employeeService;

    public LeaseEmployeeController(LeaseEmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping("/{empId}/profile")
    public Result<Map<String, Object>> profile(@PathVariable String empId) {
        return Result.success(employeeService.profile(empId));
    }

    @GetMapping("/eligible")
    public Result<List<Map<String, Object>>> eligible() {
        return Result.success(employeeService.eligible());
    }
}
