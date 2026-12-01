package com.ustb.asset.common.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统登录账号 sys_account
 * <p>
 * 一个教职工一个账号，密码 SHA256 加盐存储（盐值见 AuthService.SALT）。
 */
@Data
@TableName("sys_account")
public class SysAccount {

    /** 账号编号 */
    @TableId(type = IdType.AUTO)
    private Long accountId;

    /** 工号；FK → ast_employee.emp_id */
    private String empId;

    /** 密码 SHA256（加盐） */
    private String password;

    /** 账号状态：'1' 启用，'0' 禁用 */
    private String accountStatus;

    /** 最后登录时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastLogin;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}