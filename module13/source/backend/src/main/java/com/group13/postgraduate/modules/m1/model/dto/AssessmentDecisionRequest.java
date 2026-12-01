package com.group13.postgraduate.modules.m1.model.dto;
import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record AssessmentDecisionRequest(
        @NotBlank @Pattern(regexp="APPROVE|RETURN|PASSED|FAILED") String decision,
        @NotBlank @Size(max=2000) String opinion,
        LocalDate assessedOn,
        @Size(max=500) String committeeMembers,
        @NotNull @Size(min=1,max=10) List<@NotNull @Valid Check> checks) {
    public record Check(@NotBlank @Size(max=40) String code,
            @NotBlank @Pattern(regexp="MEETS|NEEDS_WORK|NOT_APPLICABLE") String result,
            @NotBlank @Size(max=600) String comment) {}
}
