package com.lab.reservation.vo.maintenance;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FaultVO {
    private Long id;
    private Long equipmentId;
    private String equipmentName;
    private Long labId;
    private String labName;
    private String labLocation;
    private Long reporterId;
    private String reporterName;
    private String description;
    private String severity;
    private String status;
    private String vendor;
    private String repairNote;
    private String acceptanceNote;
    private Long closureId;
    private Long stateRecordId;
    private Long handlerId;
    private String handlerName;
    private LocalDateTime handledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
