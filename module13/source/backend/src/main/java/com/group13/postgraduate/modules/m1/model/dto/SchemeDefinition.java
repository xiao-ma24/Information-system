package com.group13.postgraduate.modules.m1.model.dto;

import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

/** 每个已登记方案都是不可变版本；课程及学分以该版本为准。 */
public record SchemeDefinition(
        @NotBlank @Size(max=200) String title,
        @NotBlank @Size(max=80) String unitId, @NotBlank @Size(max=80) String batchId,
        @NotBlank @Size(max=100) String major,
        @NotBlank @Pattern(regexp="MASTER|DOCTOR") String degreeLevel,
        @NotBlank @Pattern(regexp="ACADEMIC|PROFESSIONAL") String degreeType,
        @NotBlank @Size(max=40) String versionLabel,
        @Size(max=1000) String source,
        boolean demonstration,
        @NotNull @DecimalMin("0.1") @DecimalMax("200") @Digits(integer=3,fraction=1) BigDecimal minimumCredits,
        @NotNull @DecimalMin("0") @DecimalMax("200") @Digits(integer=3,fraction=1) BigDecimal minimumDegreeCredits,
        @Min(1) @Max(16) int maxSemester,
        @NotEmpty @Size(max=80) List<@NotNull @Valid Course> courses,
        @NotNull @Size(max=20) List<@NotNull @Valid Milestone> milestones) {
    public record Course(@NotBlank @Size(max=40) String code, @NotBlank @Size(max=100) String name,
            @NotBlank @Size(max=60) String category,
            @NotNull @DecimalMin("0.1") @DecimalMax("30") @Digits(integer=2,fraction=1) BigDecimal credits,
            boolean required, boolean degreeCourse) {}
    public record Milestone(@NotBlank @Size(max=40) String code, @NotBlank @Size(max=100) String name,
            boolean required) {}
}
