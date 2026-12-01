package com.lab.reservation.dto.maintenance;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class ScrapDTO {

    @Data
    public static class Create {
        @NotBlank @Size(max = 100)
        private String handoverNo;
        @NotBlank @Size(max = 500)
        private String reason;
    }
}
