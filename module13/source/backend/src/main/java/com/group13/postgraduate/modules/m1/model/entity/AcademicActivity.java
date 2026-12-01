package com.group13.postgraduate.modules.m1.model.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 登记事实；不包含认定状态、有效次数或学分。 */
public record AcademicActivity(String activityRecordId, String studentId, String activityTitle,
        String activityType, LocalDate activityDate, String participationRole, String languageCode,
        String recordText, String unitId, String batchId, LocalDateTime createdAt, LocalDateTime updatedAt) {}
