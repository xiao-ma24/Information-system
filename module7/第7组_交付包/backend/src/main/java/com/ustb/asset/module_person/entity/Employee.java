package com.ustb.asset.module_person.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

/**
 * 人员表 ast_employee
 * <p>
 * 依据《系统数据字典统一版》G07 定义。
 * 本表由第 7 组维护，emp_id 为外键，指向第 4 组（师资管理）的 hr_employee.emp_id。
 * org_id 指向 DBA 组统一组织机构，role_id 指向 DBA 组统一角色。
 */
@Data
@TableName("ast_employee")
public class Employee {

    /** 工号，人事系统提供，全校唯一；FK → hr_employee.emp_id */
    @TableId(type = IdType.INPUT)
    private String empId;

    /** 姓名 */
    private String empName;

    /** 所属部门编号；FK → org_organization.org_id */
    private String orgId;

    /** 职称：教授/副教授/讲师/助教/行政 */
    private String employeeTitle;

    /** 人员类别：1在岗 2新入职 3引进人才 4外派回校 */
    private Integer hireType;

    /** 角色编号；FK → sys_role.role_id */
    private Long roleId;

    /** 在职状态：1在职 0离职/调出 */
    private String employeeStatus;

    /** 与人事系统最后一次同步时间 */
    private LocalDate syncTime;
}