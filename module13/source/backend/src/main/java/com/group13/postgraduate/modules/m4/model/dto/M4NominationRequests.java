package com.group13.postgraduate.modules.m4.model.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

public final class M4NominationRequests {
    private M4NominationRequests() {}

    public enum Category { MASTER_FIRST, MASTER_EXEMPT, MASTER_TRANSFER, DOCTORAL_GENERAL }
    public enum TieBreak { NONE, RETEST, INITIAL }
    public enum Decision { PRECHECK, APPROVE, RETURN, PUBLISH, UPSTREAM_REVIEW }
    public enum Response { PENDING, ACCEPTED, REFUSED, EXPIRED, REVOKED }

    public record Parameters(@NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal initialWeight,
            @DecimalMin(value = "0", inclusive = false) BigDecimal maxInitial,
            @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal maxAssessment,
            @NotNull @DecimalMin("0") BigDecimal minimumAssessment, @NotNull TieBreak tieBreak,
            @DecimalMin("0") @DecimalMax("100") BigDecimal maxBonus,
            @Size(max=20) Set<@NotBlank @Pattern(regexp="[A-Z0-9_-]{1,32}") String> allowedBonusCodes) {
        public BigDecimal bonusLimit() {
            return maxBonus == null ? BigDecimal.ZERO : maxBonus;
        }

        public Set<String> bonusCodes() {
            return allowedBonusCodes == null ? Set.of() : allowedBonusCodes;
        }
    }

    public record Rule(@NotNull @Min(1) Long catalogEntryId, @NotNull Category category,
            @NotNull @Valid Parameters parameters, @NotBlank @Size(max = 255) String sourceRef) {}

    public record Plan(@NotNull @Min(1) Long catalogEntryId, @NotBlank @Size(max = 64) String planGroup,
            @NotNull @Min(0) Integer capacity, @NotBlank @Size(max = 255) String sourceRef) {}

    public record Run(@NotNull @Min(1) Long catalogEntryId, @NotNull Category category,
            @NotBlank @Size(max = 64) String planGroup) {}

    public record Action(@NotNull Decision decision, @NotBlank @Size(max = 255) String sourceRef) {}

    public record Confirmation(@NotBlank @Size(max = 64) String noticeNo, @NotNull LocalDateTime sentAt,
            LocalDateTime deadline, @NotNull Response response, LocalDateTime respondedAt,
            @NotBlank @Size(max = 255) String sourceRef) {}
}
