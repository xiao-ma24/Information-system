package com.group13.postgraduate.modules.m1.model.entity;

import java.time.LocalDateTime;

public record AssessmentReview(String reviewId, String actorId, String actorRole, String actionCode,
        String opinion, AssessmentReviewDetails details, LocalDateTime createdAt) {}
