package com.lab.reservation.vo.maintenance;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConsumableMovementVO {
    private Long id;
    private Long stockId;
    private String stockName;
    private Integer changeQuantity;
    private String reason;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime createdAt;
}
