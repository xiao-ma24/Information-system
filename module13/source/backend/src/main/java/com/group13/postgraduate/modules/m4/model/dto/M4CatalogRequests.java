package com.group13.postgraduate.modules.m4.model.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class M4CatalogRequests {
    private M4CatalogRequests() {}

    public enum Education { MASTER, DOCTOR }
    public enum Degree { ACADEMIC, PROFESSIONAL }
    public enum StudyMode { FULL_TIME, PART_TIME }
    public enum AcademicTitle { 教授, 副教授, 讲师 }
    public enum QualificationStatus { VALID, REVOKED }
    public enum CatalogAction { SUBMIT, PRECHECK, APPROVE, RETURN }

    public record Qualification(@NotBlank @Size(max=64) String sourceNo, @NotNull @Min(1) Integer sourceVersion,
            @NotBlank @Size(max=32) String tutorId, @NotNull AcademicTitle academicTitle,
            @NotNull @Min(2000) Integer admissionYear, @NotBlank @Size(max=32) String majorCode,
            @Size(max=32) String directionCode, @NotNull Education education,
            @NotNull Degree degree, @NotNull StudyMode studyMode,
            @NotNull QualificationStatus status, @NotNull @Min(0) Integer postGrade) {}

    public record Catalog(@NotBlank @Size(max=64) String entryCode, @Min(1) Long previousId,
            @NotNull @Min(2000) Integer admissionYear, @NotBlank @Size(max=32) String majorCode,
            @NotBlank @Size(max=100) String majorName, @Size(max=32) String directionCode,
            @Size(max=100) String directionName, @NotNull Education education, @NotNull Degree degree,
            @NotNull StudyMode studyMode, @Min(0) Integer plannedQuota, @Min(1) Long quotaOwnerId) {}

    public record Decision(@NotNull CatalogAction action, @NotBlank @Size(max=255) String sourceRef) {}
    public record Publication(@NotEmpty @Size(max=1000) List<@NotNull @Min(1) Long> qualificationIds) {}
}
