export default [
  { id: "pre-defense", label: "论文审核与修改", icon: "book", description: "提交论文申请，办理硕士导师审核、草稿补正和正式修改核验。", entry: "硕士草稿提交后由导师审核；博士预答辩在答辩管理中办理。", implemented: true },
  { id: "review", label: "论文评阅", icon: "file", description: "受理送审材料，分派评阅任务，汇总专家意见。", entry: "通过送审前审核后，学生可提交正式送审材料。", implemented: true },
  { id: "defense", label: "答辩管理", icon: "users", description: "办理博士预答辩、正式答辩资格审核、会议安排及结论登记。", entry: "博士草稿提交后进入预答辩；博士在评阅及必要修改通过后申请正式答辩。", implemented: true },
  { id: "evaluation", label: "学位评定", icon: "library", description: "查看上会论文，核对会议票数，登记学位评定决定。", entry: "硕士评阅及必要修改通过、博士正式答辩通过后，分别进入待上会名单。", implemented: true },
  { id: "grant", label: "授予与报盘", icon: "award", description: "登记授予决定，保存报盘草稿，提交并确认填报信息。", entry: "上会决定为同意授予后，管理员可以登记正式授予决定。", implemented: true },
];
