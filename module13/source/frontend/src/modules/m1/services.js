// 增加一个对象即可新增事项入口；id 同时用于页面地址。
export default [
  {
    id: "supervisor",
    label: "导师信息",
    roleLabels: { TEACHER: "学生指导" },
    description: "查看本人导师、办理导师选择申请及查询指导学生。",
    icon: "users",
    implemented: true,
  },
  {
    id: "plan",
    label: "培养计划",
    description: "管理端制定课程与环节安排，导师确认，管理端备案，保留历次版本。",
    icon: "file",
    implemented: true,
  },
  {
    id: "proposal",
    label: "开题管理",
    description: "提交开题报告与文献总结，导师审阅，登记考核结果。",
    implemented: true,
  },
  {
    id: "midterm",
    label: "中期考核",
    description: "关联已通过的开题，提交中期进展并办理考核。",
    implemented: true,
  },
  {
    id: "activities",
    label: "学术活动",
    description: "登记和查看学术活动；活动认定暂未开放。",
    implemented: true,
  },
  {
    id: "practice",
    label: "专业实践",
    description: "提交分段实践与材料，导师审核，管理端登记考核结论。",
    implemented: true,
  },
  {
    id: "progress",
    label: "培养核对",
    description: "查看当前培养完成情况，管理端核对后将培养摘要送至学位管理。",
    icon: "list",
    implemented: true,
  },
];
