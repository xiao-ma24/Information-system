package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Schema(description = "仪表盘统计数据")
public class DashboardVO {

    @Schema(description = "设备总数", example = "50")
    private long totalEquipment;

    @Schema(description = "可用设备数", example = "35")
    private long availableEquipment;

    @Schema(description = "今日预约数", example = "12")
    private long todayReservations;

    @Schema(description = "总预约数", example = "320")
    private long totalReservations;

    @Schema(description = "待审核数", example = "5")
    private long pendingReviews;

    @Schema(description = "用户总数", example = "100")
    private long totalUsers;

    @Schema(description = "近7天预约趋势(日期->数量)")
    private List<TrendItem> reservationTrend;

    @Schema(description = "设备分类统计(分类->数量)")
    private List<CategoryItem> equipmentByCategory;

    @Schema(description = "设备状态统计(状态->数量)")
    private Map<String, Long> equipmentByStatus;

    @Data
    @Schema(description = "趋势数据项")
    public static class TrendItem {
        @Schema(description = "日期", example = "2026-02-24")
        private String date;
        @Schema(description = "数量", example = "5")
        private long count;
    }

    @Data
    @Schema(description = "分类统计项")
    public static class CategoryItem {
        @Schema(description = "分类名称", example = "光学仪器")
        private String category;
        @Schema(description = "数量", example = "10")
        private long count;
    }
}
