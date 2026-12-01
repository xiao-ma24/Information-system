package com.group13.postgraduate.modules.m4.model.dto;

import com.group13.postgraduate.modules.m4.model.entity.MasterRetestApplication.ReviewStatus;
import com.group13.postgraduate.modules.m4.model.entity.MasterRetestScore.RetestResult;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;

public final class MasterRetestRequests {
    private MasterRetestRequests() {}

    public record Review(@NotNull ReviewStatus status, @NotBlank @Size(max = 255) String note) {}

    public record Score(@NotNull @Min(0) Integer expectedVersion,
            @DecimalMin("0") @DecimalMax("500") @Digits(integer = 3, fraction = 2) BigDecimal initialScore,
            @Size(max = 255) String initialScoreRef,
            @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal retestScore,
            @NotNull RetestResult result, @Size(max = 20) List<@NotNull @Valid Bonus> bonuses) {
        public Score(Integer expectedVersion, BigDecimal initialScore, String initialScoreRef,
                BigDecimal retestScore, RetestResult result) {
            this(expectedVersion, initialScore, initialScoreRef, retestScore, result, List.of());
        }

        public List<Bonus> reportedBonuses() {
            return bonuses == null ? List.of() : bonuses;
        }
    }

    public record Bonus(@NotBlank @Pattern(regexp="[A-Z0-9_-]{1,32}") String code,
            @NotNull @DecimalMin(value="0", inclusive=false) @DecimalMax("100")
                @Digits(integer=3, fraction=2) BigDecimal score,
            @NotBlank @Size(max=255) String sourceRef) {}
}
