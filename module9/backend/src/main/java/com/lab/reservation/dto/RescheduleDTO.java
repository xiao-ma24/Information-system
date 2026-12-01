package com.lab.reservation.dto;
import lombok.Data;
import javax.validation.constraints.*;
public class RescheduleDTO {
    @Data public static class Create {
        @NotNull @Min(1) private Long labId;
        @Min(1) private Long equipmentId;
        @NotBlank private String date;
        @NotBlank private String startTime;
        @NotBlank private String endTime;
        @NotBlank @Size(max=500) private String reason;
    }
    @Data public static class Review {
        @NotBlank @Pattern(regexp="approve|reject") private String action;
        @Size(max=500) private String comment;
    }
}
