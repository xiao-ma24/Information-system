package com.lab.reservation.vo.maintenance;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConsumableStockVO {
    private Long id;
    private String materialCode;
    private String name;
    private String unit;
    private Integer quantity;
    private Integer warningThreshold;
    private boolean lowStock;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
