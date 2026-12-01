package com.lab.reservation.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data @TableName("equipment_config")
public class EquipmentConfig {
    @TableId(type=IdType.AUTO) private Long id;
    private Long equipmentId;
    private String os;
    private String software;
    private String spec;
    private String remark;
    private Long updatedBy;
    @TableField(fill=FieldFill.INSERT_UPDATE) private LocalDateTime updatedAt;
}
