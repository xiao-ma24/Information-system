package com.group13.postgraduate.modules.m1.model.dto;

import java.time.LocalDate;
import java.time.ZoneId;
import jakarta.validation.constraints.*;
import com.group13.postgraduate.common.api.ApiException;
import com.group13.postgraduate.modules.m1.model.entity.AssessmentStage;
import org.springframework.http.HttpStatus;

public record AssessmentSubmissionRequest(
        @NotBlank @Size(max=300) String topicTitle,
        @NotNull LocalDate reportDate,
        @NotBlank @Size(max=10000) String summary,
        @NotBlank @Size(max=10000) String nextPlan,
        @Size(max=32) String proposalId) {
    public void validateFor(AssessmentStage stage) {
        if (reportDate.isAfter(LocalDate.now(ZoneId.of("Asia/Shanghai")))) invalid("报告日期不能晚于今天");
        boolean linked=proposalId!=null && !proposalId.isBlank();
        if (stage==AssessmentStage.MIDTERM && !linked) invalid("请选择本人已通过的开题记录");
        if (stage==AssessmentStage.PROPOSAL && linked) invalid("开题申报无需关联前期记录");
    }
    private static void invalid(String message) {
        throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_ASSESSMENT",message);
    }
}
