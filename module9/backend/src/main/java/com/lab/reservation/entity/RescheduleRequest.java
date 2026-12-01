package com.lab.reservation.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.*;
@Data @TableName("reschedule_request")
public class RescheduleRequest {
    @TableId(type=IdType.AUTO) private Long id;
    private Long reservationId;
    private Long applicantId;
    private Long ownerId;
    private Long oldLabId;
    private Long oldEquipmentId;
    private LocalDate oldDate;
    private String oldStartTime;
    private String oldEndTime;
    private Long labId;
    private Long equipmentId;
    private LocalDate date;
    private String startTime;
    private String endTime;
    private String reason;
    private String status;
    private Long reviewerId;
    private String reviewComment;
    private LocalDateTime reviewedAt;
    @TableField(fill=FieldFill.INSERT) private LocalDateTime createdAt;
    @TableField(fill=FieldFill.INSERT_UPDATE) private LocalDateTime updatedAt;
}
