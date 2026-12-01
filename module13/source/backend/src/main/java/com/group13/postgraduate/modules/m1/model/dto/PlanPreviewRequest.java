package com.group13.postgraduate.modules.m1.model.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlanPreviewRequest(
        @NotBlank(message = "请选择学生") @Size(max = 64, message = "学生编号过长") String studentId,
        @NotBlank(message = "请选择单位") @Size(max = 64, message = "单位编号过长") String unitId,
        @NotBlank(message = "请选择批次") @Size(max = 64, message = "批次编号过长") String batchId,
        @NotBlank(message = "请填写计划名称") @Size(max = 120, message = "计划名称最多120字") String title,
        @Min(value = 1, message = "学分必须在1至80之间")
        @Max(value = 80, message = "学分必须在1至80之间") int requiredCredits) {}
