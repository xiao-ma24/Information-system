package com.group13.postgraduate.modules.m4.model.entity;

import java.time.LocalDateTime;

public record MasterRetestApplication(long applicationId, String candidateId, String sourceApplicationNo,
        int admissionYear, String unitId, String batchId, String majorCode, String majorName,
        String selectionCategory, LocalDateTime retestConfirmedAt,
        boolean catalogReady, ReviewStatus reviewStatus, String reviewerId, LocalDateTime reviewedAt,
        String reviewNote) {
    public enum ReviewStatus { PENDING, PASSED, FAILED }
}
