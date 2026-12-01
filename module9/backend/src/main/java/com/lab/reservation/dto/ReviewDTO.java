package com.lab.reservation.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public class ReviewDTO {

    @Data
    public static class ReviewRequest {
        @NotNull
        private Long reservationId;
        @NotBlank
        private String action;
        private String comment;
        private String modifiedStartTime;
        private String modifiedEndTime;
    }
}
