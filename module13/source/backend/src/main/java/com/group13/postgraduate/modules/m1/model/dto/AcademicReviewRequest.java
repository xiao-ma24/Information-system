package com.group13.postgraduate.modules.m1.model.dto;

import jakarta.validation.constraints.*;

public record AcademicReviewRequest(@NotNull Boolean approved, @NotBlank @Size(max=2000) String opinion,
        boolean recognizedActivity) {}
