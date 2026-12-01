// 七个角色入口（开发期无登录，直接以角色进入对应工作台）
export const roles = [
  { key: 'student', name: '学生', subtitle: 'Student', desc: '国际访学、国内访学的申请与进度查询', icon: 'User', color: '#409eff' },
  { key: 'teacher', name: '教师', subtitle: 'Teacher', desc: '因公外派申请、总结与经费核销', icon: 'Avatar', color: '#67c23a' },
  { key: 'jiaowu', name: '教务处', subtitle: 'Academic Affairs', desc: '名额、项目与录取名单发布', icon: 'OfficeBuilding', color: '#e6a23c' },
  { key: 'approver', name: '审批人员', subtitle: 'Approver', desc: '各业务审核、年度评审与 HSK 审核', icon: 'Stamp', color: '#f56c6c' },
  { key: 'intl', name: '留学生管理人员', subtitle: 'Intl Student Office', desc: '留学生护照管理', icon: 'School', color: '#909399' },
  { key: 'archivist', name: '归档人员', subtitle: 'Archivist', desc: '备案、护照使用记录与归档（备案人员已并入）', icon: 'FolderChecked', color: '#9c27b0' },
  { key: 'visitor', name: '访客', subtitle: 'Visitor', desc: '查看公告、提交申请材料', icon: 'Reading', color: '#00bcd4' },
]

// 各角色侧边栏菜单（path 决定路由与视图文件路径）
// intlOnly: 仅留学生可见（本校学生不可见）；无标记项默认本校学生可见、留学生不可见
export const menus = {
  student: [
    { title: '工作台', path: '/student/home', icon: 'Odometer' },
    { title: '国际访学', icon: 'Promotion', children: [
      { title: '访学项目公告', path: '/student/abroad/projects', icon: 'Document' },
      { title: '我的访学申请', path: '/student/abroad/apply', icon: 'EditPen' },
      { title: '出境与返校', path: '/student/abroad/trip', icon: 'Position' },
      { title: '返校报到', path: '/student/abroad/return', icon: 'CircleCheck' },
      { title: '助学金申请', path: '/student/abroad/grant', icon: 'Money' },
    ] },
    { title: '国内访学', icon: 'Van', children: [
      { title: '访学登记', path: '/student/domestic/filing', icon: 'DocumentAdd' },
      { title: '返校报到', path: '/student/domestic/return', icon: 'CircleCheck' },
    ] },
    { title: 'HSK 成绩提交', path: '/student/hsk', icon: 'Tickets', intlOnly: true },
  ],
  teacher: [
    { title: '工作台', path: '/teacher/home', icon: 'Odometer' },
    { title: '因公外派出国', icon: 'Promotion', children: [
      { title: 'CSC 项目', path: '/teacher/csc', icon: 'Document' },
      { title: '出访申请', path: '/teacher/apply', icon: 'EditPen' },
      { title: '我的申请进度', path: '/teacher/applications', icon: 'List' },
      { title: '出访与回国登记', path: '/teacher/trip', icon: 'Position' },
      { title: '总结与成果', path: '/teacher/summary', icon: 'Notebook' },
      { title: '经费核销申请', path: '/teacher/expense', icon: 'Money' },
    ] },
  ],
  jiaowu: [
    { title: '工作台', path: '/jiaowu/home', icon: 'Odometer' },
    { title: '国内交流生（来校）', icon: 'School', children: [
      { title: '名额管理', path: '/jiaowu/exchange/quota', icon: 'Tickets' },
      { title: '录取名单', path: '/jiaowu/exchange/admission', icon: 'List' },
    ] },
    { title: '来华留学生', icon: 'School', children: [
      { title: '录取通知书/JW表发布', path: '/jiaowu/intl/admission', icon: 'Document' },
    ] },
    { title: '因公外派', icon: 'Promotion', children: [
      { title: 'CSC 项目管理', path: '/jiaowu/csc', icon: 'Document' },
    ] },
    { title: '国际访学', icon: 'Promotion', children: [
      { title: '项目公告管理', path: '/jiaowu/abroad/projects', icon: 'DocumentAdd' },
    ] },
  ],
  approver: [
    { title: '工作台', path: '/approver/home', icon: 'Odometer' },
    { title: '国内交流生（来校）', path: '/approver/m1', icon: 'School' },
    { title: '来华留学生', path: '/approver/m3', icon: 'School' },
    { title: '学生国际访学', path: '/approver/m4', icon: 'Promotion' },
    { title: '审批记录', path: '/approver/records', icon: 'List' },
  ],
  intl: [
    { title: '工作台', path: '/intl/home', icon: 'Odometer' },
    { title: '学籍信息', path: '/intl/students', icon: 'User' },
    { title: '留学生护照管理', path: '/intl/passport', icon: 'Postcard' },
  ],
  archivist: [
    { title: '工作台', path: '/archivist/home', icon: 'Odometer' },
    { title: '备案管理', path: '/archivist/filing', icon: 'DocumentAdd' },
    { title: '护照使用记录', path: '/archivist/passport', icon: 'Postcard' },
    { title: '归档管理', path: '/archivist/archive', icon: 'Folder' },
  ],
  visitor: [
    { title: '首页', path: '/visitor/home', icon: 'Odometer' },
    { title: '公告中心', path: '/visitor/announcements', icon: 'Bell' },
    { title: '提交申请材料', path: '/visitor/apply', icon: 'EditPen' },
  ],
}