package com.group13.postgraduate.modules.m2.service;

import com.group13.postgraduate.common.auth.Role;
import static com.group13.postgraduate.common.auth.Role.*;

public enum DegreeStep {
    MASTER_OK("硕士导师审核","同意送审",TEACHER,"待提交送审"),
    PHD_LEVEL_BACK("博士预答辩","退回更正培养层次",ADMIN,"草稿退回"),
    PHD_PLAN("博士预答辩","登记预答辩安排",ADMIN,"预答辩结论登记"),
    PHD_OK("预答辩结论登记","登记预答辩通过",ADMIN,"待提交送审"),
    MASTER_BACK("硕士导师审核","退回修改",TEACHER,"草稿退回"),
    PHD_BACK("预答辩结论登记","登记需修改",ADMIN,"草稿退回"),
    RESUBMIT("草稿退回","重新提交材料",STUDENT,""),
    SUBMIT("待提交送审","提交送审材料",STUDENT,"送审推荐"),
    RECOMMEND("送审推荐","推荐本轮正式送审稿",TEACHER,"送审受理"),
    UNIT_RECOMMEND("送审推荐","培养单位推荐正式稿",ADMIN,"送审受理"),
    UNIT_BACK("送审推荐","培养单位退回正式稿",ADMIN,"待提交送审"),
    RECOMMEND_BACK("送审推荐","退回正式送审稿",TEACHER,"待提交送审"),
    INTAKE("送审受理","受理并分派评阅",ADMIN,"专家评阅"),
    INTAKE_BACK("送审受理","退回送审材料",ADMIN,"待提交送审"),
    REVIEW("专家评阅","提交评阅意见",TEACHER,"评阅汇总"),
    SUMMARY("评阅汇总","通过本轮评阅",ADMIN,"待申请答辩"),
    MODIFY("评阅汇总","要求正式修改",ADMIN,"论文修改"),
    REASSIGN("评阅汇总","安排重新评阅",ADMIN,"专家评阅"),
    REVISION("论文修改","提交修改稿和逐项回应",STUDENT,"导师核对修改"),
    VERIFY("导师核对修改","确认修改意见已回应",TEACHER,"修改核验"),
    REVISION_BACK("修改核验","退回修改稿",ADMIN,"论文修改"),
    REREVIEW("修改核验","转专家重新评阅",ADMIN,"专家评阅"),
    REVISION_OK("修改核验","核验通过",ADMIN,"待申请答辩"),
    APPLY("待申请答辩","提交答辩申请",STUDENT,"导师审核答辩"),
    ADVISE("导师审核答辩","推荐答辩",TEACHER,"答辩资格审核"),
    ADVISE_BACK("导师审核答辩","退回答辩申请",TEACHER,"待申请答辩"),
    QUALIFY_BACK("答辩资格审核","退回补充材料",ADMIN,"待申请答辩"),
    ARRANGE("答辩资格审核","核验材料并安排答辩",ADMIN,"答辩结论登记"),
    DEFENSE("答辩结论登记","登记答辩通过",ADMIN,"待上会"),
    DEFENSE_MODIFY("答辩结论登记","要求答辩后修改",ADMIN,"论文修改"),
    FAIL("答辩结论登记","登记答辩未通过",ADMIN,"答辩未通过"),
    NOMINATE("待上会","审核学院材料并列入批次",ADMIN,"待上会"),
    VOTE("待上会","登记上会表决",ADMIN,"授予登记"),
    GRANT("授予登记","登记正式授予决定",ADMIN,"待填报"),
    DENY("授予登记","登记不授予决定",ADMIN,"不授予"),
    CATEGORY("待填报","补录历史授予资料",ADMIN,"待填报"),
    SAVE_REPORT("待填报","保存报盘草稿",STUDENT,"待填报"),
    REPORT("待填报","提交报盘信息",STUDENT,"报盘确认"),
    RETURN_REPORT("报盘确认","退回补充",ADMIN,"待填报"),
    CONFIRM("报盘确认","确认报盘信息",ADMIN,"已确认");

    public final String from, label, to;
    public final Role role;
    DegreeStep(String from, String label, Role role, String to) {
        this.from = from;
        this.label = label;
        this.role = role;
        this.to = to;
    }
}
