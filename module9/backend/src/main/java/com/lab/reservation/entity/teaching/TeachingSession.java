package com.lab.reservation.entity.teaching;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("teaching_session")
public class TeachingSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long courseId;
    private Long reservationId;
    private Integer weekNo;
    private String batchNo;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
