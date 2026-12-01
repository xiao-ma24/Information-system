package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

/**
 * 教职工表 ast_employee（本组公共表）
 * <p>
 * 适配说明：本组表结构比同学原版简洁，字段对应关系：
 * <ul>
 *   <li>原 dept → org_id</li>
 *   <li>原 title → employee_title</li>
 *   <li>原 empStatus(Integer) → employee_status(CHAR)，'1' 在职</li>
 * </ul>
 */
@Data
@TableName("ast_employee")
public class LeaseEmployee {

    /** 工号（主键） */
    @TableId(type = IdType.INPUT)
    private String empId;

    /** 姓名 */
    private String empName;

    /** 在职状态：'1' 在职，'0' 离职 */
    private String employeeStatus;

    /** 职称：教授/副教授/讲师/助教/行政 */
    private String employeeTitle;

    /** 用工类型：1 在编，2 合同制 */
    private Integer hireType;

    /** 部门编号；关联 ast_organization.org_id */
    private String orgId;

    /** 角色编号 */
    private Long roleId;

    /** 同步时间 */
    private LocalDate syncTime;

    // ==================== 兼容同学代码的别名 ====================

    /** 兼容原 LeaseEmployee.dept → orgId */
    public String getDept() {
        return this.orgId;
    }

    /** 兼容原 LeaseEmployee.dept → orgId */
    public void setDept(String dept) {
        this.orgId = dept;
    }

    /** 兼容原 LeaseEmployee.title → employeeTitle */
    public String getTitle() {
        return this.employeeTitle;
    }

    /** 兼容原 LeaseEmployee.title → employeeTitle */
    public void setTitle(String title) {
        this.employeeTitle = title;
    }

    /** 兼容原 LeaseEmployee.empStatus(Integer) 的读法 */
    public Integer getEmpStatus() {
        return "1".equals(this.employeeStatus) ? 1 : 0;
    }

    /** 兼容原 LeaseEmployee.empStatus(Integer) 的写法 */
    public void setEmpStatus(Integer status) {
        this.employeeStatus = (status != null && status == 1) ? "1" : "0";
    }

    /** 兼容同学代码：本组表无 hireDate 字段 */
    public java.time.LocalDate getHireDate() {
        return this.syncTime;
    }
}
