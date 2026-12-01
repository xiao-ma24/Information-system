package com.ustb.asset.module4_venue.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 场地借用申请入参
 */
@Data
public class BorrowRequest {

    /** 场地编号 */
    @NotBlank(message = "请选择场地")
    private String roomId;

    /** 申请人工号 */
    @NotBlank(message = "请选择申请人")
    private String empId;

    /** 借用日期 */
    @NotNull(message = "请选择借用日期")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate borrowDate;

    /** 开始时间 */
    @NotNull(message = "请选择开始时间")
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime timeStart;

    /** 结束时间 */
    @NotNull(message = "请选择结束时间")
    @JsonFormat(pattern = "HH:mm:ss")
    private LocalTime timeEnd;

    /** 使用人数 */
    @NotNull(message = "请填写使用人数")
    @Min(value = 1, message = "使用人数至少为 1")
    private Integer personNum;

    /** 用途 */
    private String purpose;
}