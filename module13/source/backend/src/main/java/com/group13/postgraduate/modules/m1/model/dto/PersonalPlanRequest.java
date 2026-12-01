package com.group13.postgraduate.modules.m1.model.dto;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record PersonalPlanRequest(@Min(0) int revision, @NotBlank @Size(max=200) String title,
        @NotNull @Size(max=80) List<@NotNull @Valid CourseSelection> courses,
        @NotNull @Size(max=20) List<@NotNull @Valid MilestoneArrangement> milestones,
        @NotNull @Size(max=2000) String note) {
    public record CourseSelection(@NotBlank @Size(max=40) String courseCode, @Min(1) @Max(16) int semester) {}
    public record MilestoneArrangement(@NotBlank @Size(max=40) String code, @Min(1) @Max(16) int semester,
            @NotBlank @Size(max=1000) String arrangement) {}
    public record Create(@NotBlank @Size(max=80) String studentId, @NotBlank @Size(max=32) String schemeId,
            @NotBlank @Size(max=2000) String reason) {}
    public record Context(@NotBlank @Pattern(regexp="MASTER|DOCTOR") String degreeLevel,
            @NotBlank @Pattern(regexp="ACADEMIC|PROFESSIONAL") String degreeType) {}
    public record Action(@Min(0) int revision, @NotBlank @Size(max=2000) String opinion) {}
}
