package com.lab.reservation.dto;
import lombok.Data;
import javax.validation.constraints.*;
public class ResourceDTO {
    @Data public static class Query {
        @Pattern(regexp="teaching|research|shared") private String labType;
        @Min(0) private Integer capacityMin;
        @Pattern(regexp="open|closed|maintenance") private String status;
        @Size(max=100) private String keyword;
        @Size(max=100) private String configKeyword;
        @Min(1) private int page=1;
        @Min(1) @Max(100) private int size=10;
    }
    @Data public static class Config {
        @Size(max=100) private String os;
        @Size(max=2000) private String software;
        @Size(max=2000) private String spec;
        @Size(max=500) private String remark;
    }
    @Data public static class State {
        @NotBlank @Pattern(regexp="maintenance|available|scrapped") private String status;
        @NotBlank @Size(max=500) private String reason;
    }
}
