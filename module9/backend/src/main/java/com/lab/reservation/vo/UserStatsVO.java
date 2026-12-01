package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "用户个人统计数据")
public class UserStatsVO {

    @Schema(description = "总预约数")
    private long totalReservations;

    @Schema(description = "待审核数")
    private long pendingReservations;

    @Schema(description = "已通过数")
    private long approvedReservations;

    @Schema(description = "已完成数")
    private long completedReservations;

    @Schema(description = "已拒绝数")
    private long rejectedReservations;

    @Schema(description = "注册天数")
    private long registeredDays;
}
