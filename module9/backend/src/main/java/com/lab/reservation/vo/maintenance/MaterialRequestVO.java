package com.lab.reservation.vo.maintenance;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MaterialRequestVO {
    private Long id;
    private Long requesterId;
    private String requesterName;
    private String itemName;
    private Integer quantity;
    private String purpose;
    private String status;
    private String externalOrderNo;
    private String resultNote;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
