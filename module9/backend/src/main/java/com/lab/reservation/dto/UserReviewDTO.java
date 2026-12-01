package com.lab.reservation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

public class UserReviewDTO {

    @Data
    @Schema(description = "用户审核请求")
    public static class ReviewRequest {
        @NotNull
        @Schema(description = "待审核用户ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "12")
        private Long userId;

        @NotBlank
        @Schema(description = "审核动作(approve/reject)", requiredMode = Schema.RequiredMode.REQUIRED, example = "approve")
        private String action;

        @Size(max = 500)
        @Schema(description = "审核备注", example = "材料齐全，审核通过")
        private String comment;
    }

    private UserReviewDTO() {
    }
}
