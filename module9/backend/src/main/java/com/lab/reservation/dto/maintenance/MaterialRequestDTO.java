package com.lab.reservation.dto.maintenance;

import lombok.Data;

import javax.validation.constraints.*;

public class MaterialRequestDTO {

    @Data
    public static class Submit {
        @NotBlank @Size(max = 100)
        private String itemName;
        @NotNull @Min(1)
        private Integer quantity;
        @NotBlank @Size(max = 500)
        @Pattern(regexp = "(?s)^(?=.*[\\u4e00-\\u9fa5a-zA-Z].*[\\u4e00-\\u9fa5a-zA-Z])[\\u4e00-\\u9fa5a-zA-Z0-9\\s，。、；：！？（）【】“”‘’,.!?:;()\\-/+·]+$",
                message = "申请用途请填写规范的文字说明，不能为纯数字或包含非法特殊字符")
        private String purpose;
    }

    @Data
    public static class Link {
        @NotBlank @Size(max = 100)
        private String externalOrderNo;
    }

    @Data
    public static class Complete {
        @NotBlank @Size(max = 500)
        private String resultNote;
    }
}
