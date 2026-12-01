package com.group13.postgraduate.modules.m1.model.entity;

import java.util.List;

/** 保存当次审查项目名称及意见，后续修改清单不改变历史。旧记录允许为空。 */
public record AssessmentReviewDetails(String committeeMembers, List<Check> checks) {
    public record Check(String code, String label, String result, String comment) {}
}
