package com.group13.postgraduate.modules.m4.model.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record MasterRetestScore(int version, BigDecimal initialScore, String initialScoreRef,
        BigDecimal retestScore, RetestResult result, String verifiedBy, LocalDateTime verifiedAt, List<Bonus> bonuses) {
    public MasterRetestScore(int version, BigDecimal initialScore, String initialScoreRef,
            BigDecimal retestScore, RetestResult result, String verifiedBy, LocalDateTime verifiedAt) {
        this(version, initialScore, initialScoreRef, retestScore, result, verifiedBy, verifiedAt, List.of());
    }

    public record Bonus(String code, BigDecimal score, String sourceRef) {}

    public enum RetestResult { QUALIFIED, NOT_QUALIFIED, ABSENT }
}
