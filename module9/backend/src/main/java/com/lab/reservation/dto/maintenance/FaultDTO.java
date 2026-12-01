package com.lab.reservation.dto.maintenance;

import lombok.Data;

import javax.validation.constraints.*;
import java.time.LocalDateTime;

public class FaultDTO {

    @Data
    public static class Submit {
        @NotNull @Min(1)
        private Long equipmentId;
        @NotBlank @Size(max = 500)
        @Pattern(regexp = "(?s)^(?=.*[\\u4e00-\\u9fa5a-zA-Z].*[\\u4e00-\\u9fa5a-zA-Z])[\\u4e00-\\u9fa5a-zA-Z0-9\\s，。、；：！？（）【】“”‘’,.!?:;()\\-/+·]+$",
                message = "故障描述请填写规范的文字说明，不能为纯数字或包含非法特殊字符")
        private String description;
    }

    @Data
    public static class Triage {
        @NotBlank @Pattern(regexp = "low|medium|high")
        private String severity;
    }

    @Data
    public static class Repair {
        @NotBlank @Size(max = 200)
        private String vendor;
    }

    @Data
    public static class Complete {
        @NotBlank @Size(max = 500)
        private String repairNote;
    }

    @Data
    public static class Accept {
        @NotNull
        private Boolean success;
        @Size(max = 500)
        private String note;
    }

    @Data
    public static class Closure {
        @NotNull
        private LocalDateTime startAt;
        @NotNull
        private LocalDateTime endAt;
        @NotBlank @Size(max = 500)
        private String reason;
    }
}
