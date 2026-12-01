package com.lab.reservation.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("order_event")
public class OrderEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reservationId;
    private Long userId;
    private String action;
    private String operator;
    private String comment;
    private LocalDateTime timestamp;
}
