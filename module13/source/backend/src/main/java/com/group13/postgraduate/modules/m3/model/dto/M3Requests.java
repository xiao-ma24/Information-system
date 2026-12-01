package com.group13.postgraduate.modules.m3.model.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class M3Requests {
    private M3Requests() {}

    public record ApplicationInput(
            @NotBlank @Pattern(regexp = "SCHOLARSHIP|HONOR") String category,
            @NotBlank @Pattern(regexp = "NATIONAL|EXCELLENT|MERIT|CADRE") String project,
            @NotBlank @Size(max = 80) String period,
            @NotBlank @Size(max = 300) String ruleRef,
            @NotBlank @Size(max = 10000) String statement) {}

    public record Decision(
            @NotBlank @Pattern(regexp = "APPROVE|RETURN|REJECT") String action,
            @NotBlank @Size(max = 2000) String opinion,
            @NotBlank @Size(max = 300) String evidenceRef) {}

    public record Confirmation(
            @NotBlank @Size(max = 300) String resultRef,
            @NotBlank @Size(max = 2000) String opinion) {}

    public record PublicityInput(
            @NotEmpty @Size(max = 100) List<@NotBlank @Size(max = 36) String> applicationIds,
            @NotNull LocalDate startsOn,
            @NotNull LocalDate endsOn,
            @Min(1) @Max(366) int requiredDays,
            @NotBlank @Size(max = 300) String calendarRef,
            @NotBlank @Size(max = 300) String noticeRef,
            @NotNull @Size(max = 366) List<@NotNull LocalDate> holidays,
            @NotNull @Size(max = 366) List<@NotNull LocalDate> makeupDays) {}

    public record PublicityClosure(
            @NotBlank @Size(max = 300) String evidenceRef, @NotNull Boolean objectionsResolved) {}

    public record HandoverInput(
            @NotBlank @Pattern(regexp = "APPLICATION|GRANT|ALLOWANCE") String resourceType,
            @NotEmpty @Size(max = 100) List<@NotBlank @Size(max = 36) String> resourceIds,
            @NotBlank @Size(max = 200) String recipient,
            @NotBlank @Size(max = 100) String channel,
            @NotBlank @Size(max = 300) String evidenceRef) {}

    public record GrantInput(
            @NotBlank @Size(max = 80) String studentId,
            @NotBlank @Size(max = 80) String period,
            @NotNull LocalDate startsOn,
            @NotNull LocalDate endsOn,
            @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal amount,
            @NotBlank @Pattern(regexp = "ELIGIBLE|INELIGIBLE|SUSPENDED|PENDING") String eligibility,
            @NotBlank @Size(max = 300) String evidenceRef,
            @NotBlank @Size(max = 2000) String reason,
            @Min(1) int expectedRevision) {}

    public record JobInput(
            @NotBlank @Pattern(regexp = "TEACHING|ADMIN|RESEARCH") String kind,
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 80) String unitId,
            @NotBlank @Size(max = 80) String batchId,
            @NotNull LocalDate startsOn,
            @NotNull LocalDate endsOn,
            @Min(1) @Max(999) int capacity,
            @NotBlank @Size(max = 2000) String requirements,
            @NotBlank @Size(max = 300) String sourceRef,
            @Size(max = 80) String responsibleTeacherId) {}

    public record JobTeacher(@NotBlank @Size(max = 80) String responsibleTeacherId) {}

    public record JobState(@NotNull Boolean open) {}

    public record JobApplication(@NotBlank @Size(max = 2000) String statement) {}

    public record AssessmentInput(
            @NotBlank @Size(max = 80) String period,
            @NotNull LocalDate startsOn,
            @NotNull LocalDate endsOn,
            @NotNull Boolean passed,
            @NotBlank @Size(max = 2000) String opinion,
            @NotBlank @Size(max = 300) String evidenceRef) {}

    public record AllowanceInput(
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal amount,
            @NotBlank @Size(max = 300) String evidenceRef) {}

    public record ProgramInput(
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 80) String unitId,
            @NotBlank @Size(max = 80) String batchId,
            @NotBlank @Size(max = 80) String period,
            @NotBlank @Size(max = 2000) String requirements,
            @NotNull @Size(max = 2000) String missingRules,
            @NotBlank @Size(max = 300) String sourceRef) {}

    public record OtherResultInput(
            @NotBlank @Size(max = 80) String studentId,
            @NotBlank @Size(max = 2000) String result,
            @NotBlank @Size(max = 300) String sourceRef) {}

    public record PaymentInput(
            @NotBlank @Pattern(regexp = "APPLICATION|GRANT|ALLOWANCE") String resourceType,
            @NotBlank @Size(max = 36) String resourceId,
            @NotBlank @Size(max = 300) String receiptRef,
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal amount,
            @NotNull @PastOrPresent LocalDate paidOn,
            @NotBlank @Size(max = 300) String sourceRef) {}
}
