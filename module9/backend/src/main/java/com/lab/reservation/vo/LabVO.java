package com.lab.reservation.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "实验室信息")
public class LabVO {
    @Schema(description = "实验室ID", example = "1")
    private Long id;
    @Schema(description = "实验室编号", example = "011-01-01")
    private String labCode;
    @Schema(description = "固定资产房间ID", example = "RM0000001406")
    private String assetRoomId;
    @Schema(description = "排课系统房间ID", example = "JSJ101")
    private String scheduleRoomId;
    @Schema(description = "组织机构编码", example = "110800")
    private String orgId;
    @Schema(description = "实验室名称", example = "物理实验室A")
    private String name;
    @Schema(description = "归属学院", example = "计算机科学与技术学院")
    private String department;
    @Schema(description = "位置", example = "理工楼3层301室")
    private String location;
    @Schema(description = "楼栋", example = "理工楼")
    private String building;
    @Schema(description = "楼层", example = "3")
    private Integer floor;
    @Schema(description = "房间号", example = "301")
    private String roomNumber;
    @Schema(description = "管理员姓名", example = "李老师")
    private String manager;
    @Schema(description = "管理员ID", example = "1")
    private Long managerId;
    @Schema(description = "容纳人数", example = "30")
    private Integer capacity;
    @Schema(description = "开放时间", example = "08:00")
    private String openTime;
    @Schema(description = "关闭时间", example = "22:00")
    private String closeTime;
    @Schema(description = "实验室描述")
    private String description;
    @Schema(description = "实验室软件环境特征")
    private String softwareFeatures;
    @Schema(description = "实验室图片URL")
    private String image;
    @Schema(description = "实验室状态(open/closed/maintenance)", example = "open")
    private String status;
    private String labType;
    @Schema(description = "设备数量", example = "15")
    private Integer equipmentCount;
    private List<Long> equipmentIds;
    private List<Long> softwareIds;
    private List<SoftwareVO> softwareList;
    @Schema(description = "创建时间", example = "2026-01-01 00:00:00")
    private String createdAt;
}
