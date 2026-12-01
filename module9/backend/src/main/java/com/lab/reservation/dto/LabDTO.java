package com.lab.reservation.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Min;
import javax.validation.constraints.Pattern;
import java.util.List;

public class LabDTO {

    @Data
    public static class CreateRequest {
        private String labCode;
        private String assetRoomId;
        private String scheduleRoomId;
        private String orgId;
        @NotBlank
        private String name;
        private String department;
        @NotBlank
        private String location;
        @NotBlank
        private String building;
        @NotNull
        private Integer floor;
        @NotBlank
        private String roomNumber;
        @NotNull
        private Long managerId;
        @NotNull
        @Min(0)
        private Integer capacity;
        @NotBlank
        @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d")
        private String openTime;
        @NotBlank
        @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d")
        private String closeTime;
        private String description;
        private String softwareFeatures;
        @Pattern(regexp = "teaching|research|shared")
        private String labType;
        private List<Long> softwareIds;
        private List<Long> equipmentIds;
    }
}
