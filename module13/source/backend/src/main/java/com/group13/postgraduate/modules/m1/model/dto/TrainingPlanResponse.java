package com.group13.postgraduate.modules.m1.model.dto;

import com.group13.postgraduate.modules.m1.model.entity.TrainingPlan;

/** 当前接口使用内存数据，响应明确标记未持久化；不把展示标记混进业务实体。 */
public record TrainingPlanResponse(String id, String studentId, String unitId,
        String batchId, String title, int requiredCredits, String source, boolean persisted) {
    public static TrainingPlanResponse fromInMemory(TrainingPlan plan) {
        // 保留已有响应标记，后续数据库接口需按真实存储来源返回。
        return new TrainingPlanResponse(plan.id(), plan.studentId(), plan.unitId(),
                plan.batchId(), plan.title(), plan.requiredCredits(), "SCAFFOLD_EXAMPLE", false);
    }
}
