package com.group13.postgraduate.modules.m1.model.entity;

import java.util.ArrayList;
import java.util.List;

/** 依据手册整理的课堂审查清单，并非学校统一评分表；来源见后端README第11节。 */
public record AssessmentReviewCriterion(String code, String label, String hint, boolean allowNotApplicable) {
    private static AssessmentReviewCriterion item(String code, String label, String hint) {
        return new AssessmentReviewCriterion(code, label, hint, false);
    }
    public static List<AssessmentReviewCriterion> forStage(AssessmentStage stage, boolean admin) {
        var items = new ArrayList<AssessmentReviewCriterion>();
        if (stage == AssessmentStage.PROPOSAL) {
            items.add(item("TOPIC_VALUE", "选题价值与研究目标", "评价研究问题是否明确，选题是否具有学术价值或应用价值。"));
            items.add(item("LITERATURE", "文献调研与研究基础", "结合文献总结，评价已有研究、前沿问题和拟解决问题的梳理是否充分。"));
            items.add(item("RESEARCH_DESIGN", "研究内容与方法", "评价研究内容、关键问题、研究方法和技术路线是否对应。"));
            items.add(item("FEASIBILITY", "可行性与进度计划", "评价资料、数据或实验条件是否具备，研究安排是否可执行。"));
        } else {
            items.add(item("PROGRESS", "开题计划执行与研究进展", "对照关联开题，说明已完成工作、计划偏差及原因。"));
            items.add(item("OUTCOMES", "阶段成果与研究能力", "评价阶段成果、证据及本人实际贡献，说明取得的进展。"));
            items.add(item("PROBLEMS", "存在问题与改进方案", "检查数据、方法或实验中存在的问题，以及调整措施是否可行。"));
            items.add(item("NEXT_PLAN", "后续研究与完成计划", "评价剩余任务、时间安排和完成论文的可行性。"));
        }
        items.add(item("INTEGRITY", "学术规范与真实性", "核查数据来源、引文准确性和原创性；存在疑点时说明核实情况。"));
        items.add(new AssessmentReviewCriterion("ETHICS_SAFETY", "伦理、保密与实验安全", "涉及伦理、保密或实验安全时核查相应手续；不涉及须说明原因。", true));
        if (admin) items.add(item("PROCEDURE", "材料与考核过程", "核对报告及附件、导师意见、考核小组意见和答辩问答，说明材料与结论是否一致。"));
        return List.copyOf(items);
    }
}
