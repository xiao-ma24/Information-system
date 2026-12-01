package com.group13.postgraduate.modules.m1.model.entity;

/** 业务数据；当前尚无对应云库表，不是JPA实体。 */
public record TrainingPlan(String id, String studentId, String unitId,
        String batchId, String title, int requiredCredits) {}
