package com.group13.postgraduate.modules.m1.model.entity;

import java.time.LocalDateTime;

public record SupervisorApplication(String applicationId, String studentId, String studentName,
        String department, String major, String unitId, String batchId, String teacherId, String teacherName,
        String message, String status, String opinion, LocalDateTime createdAt, LocalDateTime reviewedAt,
        SupervisorResume resume) {}
