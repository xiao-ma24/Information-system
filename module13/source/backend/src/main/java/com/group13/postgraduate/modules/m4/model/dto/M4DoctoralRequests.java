package com.group13.postgraduate.modules.m4.model.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public final class M4DoctoralRequests {
    private M4DoctoralRequests() {}

    public enum Review { PASSED, FAILED }
    public enum Exam { QUALIFIED, NOT_QUALIFIED, ABSENT }

    public record Material(@NotBlank @Size(max=32) String code, @NotBlank @Size(max=32) String type,
            @NotBlank @Size(max=255) String ref) {}

    public record Application(@NotNull @Min(1) Long catalogEntryId, @NotBlank @Size(max=64) String sourceApplicationNo,
            @NotBlank @Size(max=32) String candidateId, @Size(max=32) String tutorId,
            @NotBlank @Size(max=64) String planGroup, @NotNull @Min(1) Integer materialVersion,
            @NotEmpty @Size(max=40) List<@NotNull @Valid Material> materials) {}

    public record Screening(@NotNull @Min(1) Long catalogEntryId,
            @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer=3, fraction=2) BigDecimal minimum,
            @NotNull @Min(0) Integer maxShortlist, @Size(max=2000) String extra,
            @NotBlank @Size(max=255) String sourceRef) {}

    public record MaterialReview(@NotNull @Min(1) Integer materialVersion, @NotNull Review result,
            @DecimalMin("0") @DecimalMax("100") @Digits(integer=3, fraction=2) BigDecimal score,
            @NotBlank @Size(max=255) String evidence) {}

    public record Shortlist(@NotNull @Min(1) Long reviewId, @NotNull @Min(1) Long ruleId,
            @NotNull Boolean shortlisted, @NotNull Boolean conditionsMet, @NotBlank @Size(max=255) String evidence) {}

    public record Component(@NotBlank @Size(max=32) String code,
            @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer=3, fraction=2) BigDecimal score,
            @NotNull @DecimalMin(value="0", inclusive=false) @DecimalMax("100")
                @Digits(integer=3, fraction=2) BigDecimal maxScore) {}

    public record Assessment(@NotNull @Min(1) Long reviewId, @NotNull @Min(0) Integer expectedVersion,
            @NotNull Exam result, @NotBlank @Size(max=255) String schemeRef,
            @NotNull @Size(max=30) List<@NotNull @Valid Component> components) {}
}
