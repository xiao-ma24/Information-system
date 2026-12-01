package com.group13.postgraduate.modules.m1.model.dto;
import jakarta.validation.constraints.*;

public record PracticeDecisionRequest(
        @NotBlank @Pattern(regexp="APPROVE|RETURN|PASSED|FAILED") String decision,
        @NotBlank @Size(max=2000) String opinion) {}
