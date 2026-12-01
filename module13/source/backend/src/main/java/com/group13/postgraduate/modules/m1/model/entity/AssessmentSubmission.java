package com.group13.postgraduate.modules.m1.model.entity;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.group13.postgraduate.modules.m1.model.dto.AssessmentSubmissionRequest;

public record AssessmentSubmission(String submissionId, AssessmentStage stage, String studentId,
        String unitId, String batchId, AssessmentSubmissionRequest content, String status,
        LocalDate assessedOn, LocalDateTime createdAt, LocalDateTime updatedAt) {
    public boolean editable() { return status.equals("DRAFT") || status.endsWith("RETURNED"); }
}
