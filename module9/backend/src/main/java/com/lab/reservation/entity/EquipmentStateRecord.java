package com.lab.reservation.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("equipment_state_record")
public class EquipmentStateRecord {
    @TableId(type=IdType.AUTO) private Long id;
    private Long equipmentId;
    private String fromStatus;
    private String toStatus;
    private String reason;
    private Long operatorId;
    @TableField(fill=FieldFill.INSERT) private LocalDateTime createdAt;
}
