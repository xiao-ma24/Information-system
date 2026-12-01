package com.lab.reservation.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Min;

public class RuleDTO {

    @Data
    public static class CreateRequest {
        @NotBlank
        private String name;
        private Long equipmentId;
        private Long labId;
        @NotBlank
        private String targetRole;
        @NotNull
        @Min(1)
        private Integer maxDuration;
        @NotNull
        @Min(0)
        private Integer maxAdvanceDays;
        @NotNull
        @Min(0)
        private Integer minCancelHours;
        @NotNull
        @Min(1)
        private Integer maxActiveReservations;
        @NotNull
        private Integer priority;
        @NotNull
        @Min(0)
        private Integer minCreditScore;
    }

    @Data
    public static class ToggleRequest {
        private Boolean enabled;
    }
}
