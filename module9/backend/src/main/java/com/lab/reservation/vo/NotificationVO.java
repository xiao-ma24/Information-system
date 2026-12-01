package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "通知信息")
public class NotificationVO {

    @Schema(description = "通知ID", example = "1")
    private Long id;

    @Schema(description = "通知标题", example = "预约审核通过")
    private String title;

    @Schema(description = "通知内容", example = "您预约的示波器已通过审核")
    private String content;

    @Schema(description = "通知类型(reservation/review/system)", example = "review")
    private String type;

    @Schema(description = "是否已读", example = "false")
    private boolean read;

    @Schema(description = "关联预约ID", example = "10")
    private Long reservationId;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;
}
