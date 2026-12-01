package com.lab.reservation.vo.maintenance;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class FaultLogVO {
    private Long id;
    private Long faultId;
    private String action;
    private String fromStatus;
    private String toStatus;
    private String note;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime createdAt;
}
