package com.group13.postgraduate.modules.m1.model.entity;

import java.time.LocalDateTime;

public record AcademicReview(String reviewId, String actorId, String actorRole, String actionCode,
        String opinion, LocalDateTime createdAt) {}
