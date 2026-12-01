package com.lab.reservation.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

public class EquipmentDTO {

    @Data
    public static class CreateRequest {
        @NotBlank
        private String name;
        @NotBlank
        private String model;
        @NotBlank
        private String serialNumber;
        @NotBlank
        private String category;
        private String department;
        private Long labId;
        private String description;
        private String manufacturer;
        private String vendorContact;
        private String vendorPhone;
        private String purchaseDate;
        private Integer serviceLifeYears;
        private BigDecimal value;
    }
}
