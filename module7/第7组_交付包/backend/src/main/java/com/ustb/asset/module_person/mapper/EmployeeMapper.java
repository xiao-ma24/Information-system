package com.ustb.asset.module_person.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ustb.asset.module_person.entity.Employee;
import org.apache.ibatis.annotations.Mapper;

/**
 * 人员表 Mapper
 * <p>
 * 继承 BaseMapper 后，单表增删改查无需写 SQL。
 */
@Mapper
public interface EmployeeMapper extends BaseMapper<Employee> {
}