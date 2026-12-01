import assert from "node:assert/strict";
import test from "node:test";
import { makeProgress, serviceStages } from "./progress.js";

function progress(...stages) {
  return makeProgress({ thesis:{stage:stages.at(-1)}, history:stages.map(stage_after => ({stage_after})) }).phases;
}
test("硕士审核与博士预答辩分别归入对应的菜单和流程", () => {
  const master = progress("硕士导师审核","待提交送审");
  assert.ok(!master.some(p=>p.label==="正式答辩"));
  assert.equal(progress("硕士导师审核","论文修改","待上会").find(p=>p.active).label,"学位评定");
  assert.equal(master[0].label,"硕士导师审核");
  assert.ok(!master.some(p => p.label.includes("预答辩")));
  assert.equal(progress("博士预答辩","草稿退回")[0].state,"正在办理");
  assert.ok(serviceStages.defense.includes("博士预答辩"));
  assert.ok(!serviceStages["pre-defense"].includes("博士预答辩"));
});
test("答辩后修改与评阅后修改分别留痕，复核后再次进入正式答辩", () => {
  const path=progress("硕士导师审核","专家评阅","论文修改","待申请答辩","答辩结论登记","论文修改","修改核验","答辩结论登记");
  assert.equal(path.find(p=>p.active).label,"正式答辩");
  assert.deepEqual(path.filter(p=>p.label.endsWith("后修改")).map(p=>p.state),["已办理","已办理"]);
});
test("上会未通过在评定环节结束；空历史不推定已完成", () => {
  const ended=progress("待上会","不授予");
  assert.equal(ended.find(p=>p.active).label,"学位评定");
  assert.equal(ended.at(-1).state,"未办理");
  assert.equal(makeProgress({thesis:{stage:"专家评阅"},history:[]}).phases[0].state,"无可见记录");
});

test("不授予详情跳转到作出决定的环节，历史不完整时仍可查看", () => {
  for (const [stages, service] of [
    [["待上会", "不授予"], "evaluation"],
    [["待上会", "授予登记", "不授予"], "grant"],
    [[], "grant"],
  ]) {
    const track = makeProgress({ thesis: {stage:"不授予"}, history:stages.map(stage_after => ({stage_after})) });
    assert.equal(track.service, service);
  }
});
