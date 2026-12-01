package com.lab.reservation.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.util.List;

public class SoftwareDTO {

    @Data
    public static class CreateRequest {
        @NotBlank
        private String name;
        @NotBlank
        private String version;
        private String category;
        private String features;
        private String publisher;
        private String vendorContact;
        private String vendorPhone;
        private String licenseType;
        private String lastUpdatedDate;
        private String nextUpdateDate;
        private String remark;
        private List<Long> labIds;
    }

    @Data
    public static class CompleteUpdateRequest {
        @NotBlank
        private String version;
        private String nextUpdateDate;
        private String remark;
    }
}
