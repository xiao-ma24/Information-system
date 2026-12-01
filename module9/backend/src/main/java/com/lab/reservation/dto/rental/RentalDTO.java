package com.lab.reservation.dto.rental;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

public class RentalDTO {

    @Data
    public static class Create {
        @NotBlank @Size(max = 100)
        private String externalOrg;
        @NotBlank @Size(max = 50)
        private String contactName;
        @NotBlank @Size(max = 20)
        private String contactPhone;
        @NotBlank @Size(max = 50)
        private String contractNo;
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2)
        private BigDecimal amount;

        @NotNull @Min(1)
        private Long labId;
        @Min(1)
        private Long equipmentId;
        @NotBlank
        private String date;
        @NotBlank @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d")
        private String startTime;
        @NotBlank @Pattern(regexp = "(?:[01]\\d|2[0-3]):[0-5]\\d")
        private String endTime;
        @NotBlank @Size(max = 500)
        private String purpose;
        @NotNull @Min(1)
        private Integer participants;
        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class Payment {
        @NotBlank @Pattern(regexp = "paid|refunded")
        private String paymentStatus;
        @Size(max = 500)
        private String remark;
        @Size(max = 100)
        private String voucherNo;
        @Size(max = 40)
        private String subjectCode;
    }

    @Data
    public static class Handover {
        @NotBlank @Size(max = 50)
        private String handoverNo;
    }

    @Data
    public static class Return {
        @NotBlank @Size(max = 50)
        private String returnNo;
        @Size(max = 50)
        private String issueNo;
    }

    @Data
    public static class Query {
        private String date;
        private String keyword;
        private String paymentStatus;
        private String status;
        private int page = 1;
        private int size = 10;
    }
}
