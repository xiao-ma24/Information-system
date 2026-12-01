package com.lab.reservation.vo.maintenance;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class EquipmentScrapVO {
    private Long id;
    private Long equipmentId;
    private String equipmentName;
    private Long stateRecordId;
    private String handoverNo;
    private String reason;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime createdAt;
}
