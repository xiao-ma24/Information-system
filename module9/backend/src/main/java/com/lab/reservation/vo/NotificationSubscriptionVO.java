package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "通知订阅项")
public class NotificationSubscriptionVO {

    @Schema(description = "事件类型", example = "approve")
    private String eventType;

    @Schema(description = "是否启用", example = "true")
    private boolean enabled;
}
