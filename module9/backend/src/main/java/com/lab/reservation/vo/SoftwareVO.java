package com.lab.reservation.vo;

import lombok.Data;

import java.util.List;

@Data
public class SoftwareVO {
    private Long id;
    private String name;
    private String version;
    private String category;
    private String features;
    private String publisher;
    private String vendorContact;
    private String vendorPhone;
    private String licenseType;
    private String lastUpdatedDate;
    private String nextUpdateDate;
    private String status;
    private Integer daysUntilUpdate;
    private Boolean updateAlert;
    private String remark;
    private String createdAt;
    private String updatedAt;
    private List<Long> labIds;
    private List<DeployedLabItem> deployedLabs;

    @Data
    public static class DeployedLabItem {
        private Long id;
        private String name;
        private String location;
        private String labType;
    }
}
