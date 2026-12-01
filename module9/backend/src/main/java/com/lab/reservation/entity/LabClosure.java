package com.lab.reservation.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("lab_closure")
public class LabClosure {
    @TableId(type=IdType.AUTO) private Long id;
    private Long labId;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String reason;
    private String status;
    private Long createdBy;
    private Long cancelledBy;
    private LocalDateTime cancelledAt;
    @TableField(fill=FieldFill.INSERT) private LocalDateTime createdAt;
    @TableField(fill=FieldFill.INSERT_UPDATE) private LocalDateTime updatedAt;
}
