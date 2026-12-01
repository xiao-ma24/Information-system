package com.lab.reservation.dto.maintenance;

import lombok.Data;

import javax.validation.constraints.*;

public class ConsumableDTO {

    @Data
    public static class Create {
        @NotBlank @Size(max = 100)
        private String name;
        @NotBlank @Size(max = 20)
        private String unit;
        @NotNull @Min(0)
        private Integer quantity;
        @NotNull @Min(0)
        private Integer warningThreshold;
    }

    @Data
    public static class Update {
        @NotBlank @Size(max = 100)
        private String name;
        @NotBlank @Size(max = 20)
        private String unit;
        @NotNull @Min(0)
        private Integer warningThreshold;
    }

    @Data
    public static class StockChange {
        @NotNull @Min(1)
        private Integer quantity;
        @NotBlank @Size(max = 200)
        private String reason;
    }
}
