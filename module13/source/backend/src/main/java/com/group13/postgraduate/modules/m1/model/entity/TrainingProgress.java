package com.group13.postgraduate.modules.m1.model.entity;

import java.math.BigDecimal;
import java.util.List;
import com.group13.postgraduate.modules.m1.model.dto.ProgressRequest;

/** 来源快照一经建立不可修改；人工核对意见单独存放。 */
public final class TrainingProgress {
    private TrainingProgress() {}
    public record Item(String code, String name, String status, String detail, List<String> evidence) {}
    public record Snapshot(String studentId, String studentName, String planId, String schemeId,
            String schemeVersion, String ruleId, String requirementSource, boolean demonstration,
            BigDecimal earnedCredits, BigDecimal earnedDegreeCredits,
            List<Item> items, String sourceStamp) {}
    public record DegreeSummary(String checkId, int version, String status, Snapshot snapshot,
            ProgressRequest.Review review, String scope) {}
}
