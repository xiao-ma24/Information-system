package com.group13.postgraduate.modules.m1.model.entity;

import java.time.LocalDateTime;
import com.group13.postgraduate.modules.m1.model.dto.AcademicSubmissionRequest;

public record AcademicSubmission(String submissionId, String studentId, String unitId, String batchId,
        AcademicSubmissionRequest content, String status, boolean recognizedActivity,
        LocalDateTime createdAt, LocalDateTime updatedAt) {
    public boolean editable() { return status.equals("DRAFT") || status.endsWith("RETURNED"); }
}
