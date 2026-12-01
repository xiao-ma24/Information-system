package com.lab.reservation.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Min;
import javax.validation.constraints.Size;
import javax.validation.constraints.Pattern;

public class ReservationDTO {

    @Data
    public static class CreateRequest {
        @Min(1)
        private Long labId;
        @Pattern(regexp = "student|teacher|external|teaching|shared")
        private String sourceType;
        @Size(max = 100)
        private String courseName;
        @Size(max = 50)
        private String courseTeacher;
        @Min(1)
        private Integer weekNo;
        @Min(1)
        private Long equipmentId;
        @NotBlank
        private String date;
        @NotBlank
        @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d")
        private String startTime;
        @NotBlank
        @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d")
        private String endTime;
        @NotBlank
        @Size(max = 500)
        @Pattern(regexp = "(?s)^(?=.*[\\u4e00-\\u9fa5a-zA-Z].*[\\u4e00-\\u9fa5a-zA-Z])[\\u4e00-\\u9fa5a-zA-Z0-9\\s，。、；：！？（）【】“”‘’,.!?:;()\\-/+·]+$",
                message = "预约用途请填写规范的文字说明，不能为纯数字或包含非法特殊字符")
        private String purpose;
        @NotNull
        @Min(1)
        private Integer participants;
        @Size(max = 500)
        private String remark;
        @Size(max = 50)
        private String advisor;
        @Size(max = 500)
        private String equipmentRequirement;
    }

    @Data
    public static class QueryRequest {
        private Long labId;
        private String sourceType;
        private Long equipmentId;
        private Long userId;
        private String status;
        private String dateFrom;
        private String dateTo;
        private int page = 1;
        private int size = 10;
    }
}
