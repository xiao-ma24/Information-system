const intake = ["待提交送审","送审推荐","送审受理"];
const review = ["专家评阅","评阅汇总"];
const revision = ["论文修改","导师核对修改","修改核验"];
const defense = ["待申请答辩","导师审核答辩","答辩资格审核","答辩结论登记","答辩未通过"];
const grant = ["授予登记","待填报","报盘确认","已确认","不授予"];

export const serviceStages = {
  "pre-defense": ["硕士导师审核","草稿退回",...revision],
  defense: ["博士预答辩","预答辩结论登记",...defense],
  review: [...intake,...review], evaluation: ["待上会"], grant,
};

const owners = {
  "硕士导师审核":"导师审核草稿", "博士预答辩":"管理员核对学籍并安排预答辩", "预答辩结论登记":"管理员登记预答辩结论", "草稿退回":"学生修改并重新提交",
  "待提交送审":"学生提交正式送审材料", "送审推荐":"导师核对本轮正式稿并填写推荐意见", "送审受理":"管理员受理并分派专家", "专家评阅":"受邀专家填写评阅意见",
  "评阅汇总":"管理员汇总本轮意见", "论文修改":"学生提交修改稿和逐项回应", "导师核对修改":"导师核对修改情况",
  "修改核验":"管理员核验修改稿", "待申请答辩":"学生提交答辩申请", "导师审核答辩":"导师审核答辩申请",
  "答辩资格审核":"管理员核验资格并安排答辩", "答辩结论登记":"管理员登记答辩结论",
  "待上会":"管理员登记会议表决", "授予登记":"管理员登记正式决定", "待填报":"学生填写报盘信息",
  "报盘确认":"管理员核对本轮报盘信息",
};

export function makeProgress(detail) {
  const stage = detail.thesis.stage;
  const trail = [...detail.history.map(h => h.stage_after), stage];
  const firstChecks=trail.filter(s=>s==="博士预答辩" || s==="硕士导师审核");
  const phd = firstChecks.at(-1)==="博士预答辩";
  const initial = phd ? "博士预答辩" : trail.includes("硕士导师审核") ? "硕士导师审核" : "送审前审核";
  const phases = [
    { label:initial, icon:"book", stages:[initial,"预答辩结论登记","草稿退回"] },
    { label:"论文送审", icon:"file", stages:intake },
    { label:"专家评阅", icon:"users", stages:review },
    { label:"正式答辩", icon:"graduation", stages:defense },
    { label:"学位评定", icon:"library", stages:["待上会"] },
    { label:"授予与报盘", icon:"award", stages:grant },
  ];
  const direct = detail.masterAssessment || (initial==="硕士导师审核" && !trail.some(s=>defense.includes(s)));
  if (direct && !trail.some(s=>defense.includes(s))) phases.splice(phases.findIndex(p=>p.label==="正式答辩"),1);
  let afterDefense = false;
  const visited = new Set();
  let current;
  const entries = new Map();
  let index = 0;
  let previous;
  for (const value of trail) {
    if (defense.includes(value)) afterDefense = true;
    const label = afterDefense ? "答辩后修改" : "评阅后修改";
    if (revision.includes(value) && !phases.some(p => p.label === label)) {
      const before = afterDefense || !phases.some(p=>p.label==="正式答辩") ? "学位评定" : "正式答辩";
      phases.splice(phases.findIndex(p => p.label === before),0,{ label, icon:"file", stages:revision });
    }
    current = phases.find(p => revision.includes(value) ? p.label === label : p.stages.includes(value));
    if (value === "不授予" && previous?.label === "学位评定") current = previous;
    previous = current;
    if (current) {
      visited.add(current);
      if (!entries.has(current)) entries.set(current, []);
      if (detail.history[index]) entries.get(current).push(detail.history[index]);
    }
    index++;
  }
  const terminal = ["不授予","答辩未通过","已确认"].includes(stage);
  const service = stage === "不授予" && current?.stages.includes("待上会")
    ? "evaluation"
    : Object.keys(serviceStages).find(id => serviceStages[id].includes(stage)) || "review";
  return { stage, service, instruction: stage==="待上会" && !detail.thesis.evaluationBatch ? "管理员核验学院材料并列入评定批次" : owners[stage] || (terminal ? "本次办理已结束" : "请查看办理记录"), phases: phases.map(p => ({
    ...p, records:entries.get(p) || [], active:p===current, state:p===current ? (terminal ? stage : "正在办理") : visited.has(p) ? "已办理" : !detail.history.length ? "无可见记录" : terminal ? "未办理" : "待办理",
  })) };
}
