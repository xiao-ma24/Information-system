package com.group13.postgraduate.modules.m1.model.dto;

import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class ProgressRequest {
    private ProgressRequest() {}
    public record Rule(@NotBlank String schemeId, @NotBlank @Size(max=1000) String source,
            @Min(1) @Max(100) int minimumActivities, @Min(0) @Max(100) int minimumForeignActivities,
            boolean demonstration) {}
    public record Course(@NotBlank @Size(max=40) String code,
            @NotBlank @Pattern(regexp="PASSED|FAILED|PENDING") String result) {}
    public record Evidence(@NotBlank @Size(max=1000) String source, @NotNull @PastOrPresent LocalDate asOf,
            @NotBlank @Pattern(regexp="COMPLETE|PARTIAL|UNAVAILABLE") String coverage, boolean demonstration,
            @NotNull @Size(max=100) List<@NotNull @Valid Course> courses) {}
    public record Create(@Min(0) int expectedVersion, @NotBlank @Size(max=2000) String reason) {}
    public record Send(@Min(0) int revision) {}
    public record ItemReview(@NotBlank String code, @NotBlank @Size(max=1000) String opinion) {}
    public record Review(@Min(0) int revision, @NotBlank @Size(max=2000) String opinion,
            @NotEmpty @Size(max=150) List<@NotNull @Valid ItemReview> items) {}
    public record Correction(@NotBlank @Size(max=100) String itemCode,
            @NotBlank @Size(max=4000) String explanation) {}
    public record Action(@Min(0) int revision, @NotBlank @Size(max=4000) String opinion) {}
}
