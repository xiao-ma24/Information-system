package com.group13.postgraduate.modules.m1.model.entity;

import java.time.LocalDateTime;
import com.group13.postgraduate.modules.m1.model.dto.PracticeSubmissionRequest;

public record PracticeSubmission(String submissionId, String studentId, String unitId, String batchId,
        PracticeSubmissionRequest content, String status,
        LocalDateTime createdAt, LocalDateTime updatedAt) {
    public boolean editable() { return status.equals("DRAFT") || status.endsWith("RETURNED"); }
}
