package com.group13.postgraduate.modules.m1.model.dto;

import java.time.LocalDate;
import jakarta.validation.constraints.*;

// 首版页面枚举为课堂约定，不代表正式学校认定标准。归属信息只从服务端取。
public record AcademicActivityRequest(
        @NotBlank(message = "请填写活动名称") @Size(max = 300, message = "活动名称最多300字") String activityTitle,
        @NotBlank(message = "请选择活动类型")
        @Pattern(regexp = "LECTURE|CONFERENCE|SEMINAR|OTHER", message = "请选择有效的活动类型") String activityType,
        @NotNull(message = "请选择活动日期") @PastOrPresent(message = "活动日期不能晚于今天") LocalDate activityDate,
        @NotBlank(message = "请选择参与方式")
        @Pattern(regexp = "ATTENDEE|PRESENTER|ORGANIZER", message = "请选择有效的参与方式") String participationRole,
        @Pattern(regexp = "ZH|EN|OTHER|UNKNOWN", message = "请选择有效的活动语言") String languageCode,
        @NotBlank(message = "请填写活动内容或收获") @Size(max = 10000, message = "活动记录最多10000字") String recordText) {}
