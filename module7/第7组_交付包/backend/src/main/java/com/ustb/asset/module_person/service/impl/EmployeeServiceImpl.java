package com.ustb.asset.module_person.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ustb.asset.module_person.entity.Employee;
import com.ustb.asset.module_person.mapper.EmployeeMapper;
import com.ustb.asset.module_person.service.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 人员服务实现
 */
@Service
@RequiredArgsConstructor
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeMapper employeeMapper;

    @Override
    public List<Employee> listActive() {
        LambdaQueryWrapper<Employee> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Employee::getEmployeeStatus, "1")
               .orderByAsc(Employee::getEmpId);
        return employeeMapper.selectList(wrapper);
    }

    @Override
    public Employee getById(String empId) {
        return employeeMapper.selectById(empId);
    }
}