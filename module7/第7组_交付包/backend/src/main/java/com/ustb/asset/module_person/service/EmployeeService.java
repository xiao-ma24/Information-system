package com.ustb.asset.module_person.service;

import com.ustb.asset.module_person.entity.Employee;

import java.util.List;

/**
 * 人员服务接口
 */
public interface EmployeeService {

    /** 查询全部在职人员 */
    List<Employee> listActive();

    /** 按工号查询 */
    Employee getById(String empId);
}