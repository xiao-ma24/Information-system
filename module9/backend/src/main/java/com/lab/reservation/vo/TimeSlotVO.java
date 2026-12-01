package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "时段信息")
public class TimeSlotVO {
    @Schema(description = "开始时间", example = "09:00")
    private String startTime;
    @Schema(description = "结束时间", example = "10:00")
    private String endTime;
    @Schema(description = "是否可预约", example = "true")
    private boolean available;
    @Schema(description = "已占用该时段的预约ID(可预约时为null)")
    private Long reservationId;
}
