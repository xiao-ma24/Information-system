package com.group13.postgraduate.modules.m1.model.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import com.group13.postgraduate.modules.m1.model.entity.AcademicActivity;

public record AcademicActivityResponse(String activityRecordId, String studentId, String studentName,
        String activityTitle, String activityType, LocalDate activityDate, String participationRole,
        String languageCode, String recordText, LocalDateTime createdAt, LocalDateTime updatedAt) {
    public static AcademicActivityResponse from(AcademicActivity a, String name) {
        return new AcademicActivityResponse(a.activityRecordId(), a.studentId(), name, a.activityTitle(),
                a.activityType(), a.activityDate(), a.participationRole(), a.languageCode(), a.recordText(),
                a.createdAt(), a.updatedAt());
    }
}
