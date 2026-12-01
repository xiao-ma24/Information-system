package com.group13.postgraduate.modules.m1.model.entity;
import java.time.LocalDateTime;
import com.group13.postgraduate.modules.m1.model.dto.PersonalPlanRequest;
public record PersonalTrainingPlan(String planId, String studentId, String unitId, String batchId,
        String teacherId, String schemeId, int versionNo, int revision, String status,
        PersonalPlanRequest content, LocalDateTime updatedAt) {
    public boolean editable() { return status.equals("DRAFT") || status.equals("RETURNED"); }
}
