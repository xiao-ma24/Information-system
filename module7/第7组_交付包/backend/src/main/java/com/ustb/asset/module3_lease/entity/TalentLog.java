package com.ustb.asset.module3_lease.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_talent_log")
public class TalentLog {

    @TableId(type = IdType.AUTO)
    private Long logId;
    private String empId;
    private String action;
    private String result;
    private String operator;
    private LocalDateTime logTime;
    private String remark;
}
