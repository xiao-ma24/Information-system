package com.lab.reservation.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public class UsageDTO {

    @Data
    public static class ActionRequest {
        @NotNull
        private Long reservationId;
        @NotBlank
        private String action;
        private String condition;
        private String remark;
    }
}
