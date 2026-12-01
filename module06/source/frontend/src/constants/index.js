export const ROLE = {
  STUDENT: 1,
  ADMIN: 3,
}

export const ROLE_META = {
  [ROLE.STUDENT]: { label: '学生', shortLabel: '学生端', tone: 'student' },
  [ROLE.ADMIN]: { label: '团委管理员（教师）', shortLabel: '教师管理端', tone: 'admin' },
}

export const DEMO_ACCOUNTS = [
  {
    student_id: 'U202641903',
    student_name: '许安然',
    college_name: '计算机学院',
    phone: '',
    role_code: ROLE.STUDENT,
    identity_type: 'student',
    description: '大一学生，未担任社团负责人，可测试首次兴趣选择、社团加入、活动报名和讨论功能。',
  },
  {
    student_id: 'U202541802',
    student_name: '刘欣然',
    college_name: '经济与管理学院',
    phone: '',
    role_code: ROLE.STUDENT,
    identity_type: 'student',
    description: '大二学生，负责星河志愿服务社，可测试社团成员管理和活动负责人流程。',
  },
  {
    student_id: 'U202441925',
    student_name: '罗嘉宁',
    college_name: '人文学院',
    phone: '',
    role_code: ROLE.STUDENT,
    identity_type: 'student',
    description: '大三学生，负责光影摄影协会，可测试摄影类活动与社团管理流程。',
  },
  {
    student_id: 'U202341504',
    student_name: '赵欣怡',
    college_name: '建筑与艺术学院',
    phone: '',
    role_code: ROLE.STUDENT,
    identity_type: 'student',
    description: '大四学生，负责未来科技实践社，可测试科技类活动与社团管理流程。',
  },
  {
    student_id: 'E202500155',
    student_name: '骆允棠',
    college_name: '校团委',
    phone: '',
    role_code: ROLE.ADMIN,
    identity_type: 'teacher',
    description: '教师身份，担任团委管理员，审核社团与活动并完成学年社团考核。',
  },
]

export const CLUB_CATEGORIES = [
  '思想政治',
  '学术科技',
  '创新创业',
  '文艺体育',
  '公益实践',
]

export const HOBBY_TAGS = [
  {
    code: 'volunteer',
    label: '公益志愿',
    description: '社区服务、志愿行动与公益项目',
    categories: ['公益实践'],
    keywords: ['志愿', '公益', '社区', '服务', '陪伴', '助学', '敬老'],
  },
  {
    code: 'sports',
    label: '运动健身',
    description: '跑步、球类、飞盘与户外挑战',
    categories: ['文艺体育'],
    keywords: ['运动', '飞盘', '夜跑', '球', '健身', '跑步', '田径', '户外'],
  },
  {
    code: 'photography',
    label: '摄影影像',
    description: '校园摄影、影像创作与主题外拍',
    categories: ['文艺体育'],
    keywords: ['摄影', '影像', '外拍', '构图', '影展', '照片'],
  },
  {
    code: 'reading',
    label: '阅读写作',
    description: '阅读分享、文学创作与作品交流',
    categories: ['文艺体育'],
    keywords: ['阅读', '图书', '写作', '文学', '读书', '作品'],
  },
  {
    code: 'music_dance',
    label: '音乐舞蹈',
    description: '音乐、舞蹈、演出与舞台表达',
    categories: ['文艺体育'],
    keywords: ['音乐', '舞蹈', '乐队', '演出', '舞台', '歌'],
  },
  {
    code: 'technology',
    label: '学术科技',
    description: '科技实践、编程、竞赛与知识分享',
    categories: ['学术科技'],
    keywords: ['科技', '技术', '编程', '竞赛', '机器人', '人工智能', '讲座'],
  },
  {
    code: 'entrepreneurship',
    label: '创新创业',
    description: '创新项目、创业实践与商业探索',
    categories: ['创新创业'],
    keywords: ['创业', '商业', '项目', '路演', '创新'],
  },
  {
    code: 'environment',
    label: '环保行动',
    description: '低碳生活、旧物回收与生态实践',
    categories: ['公益实践'],
    keywords: ['环保', '回收', '低碳', '绿色', '生态', '旧衣', '垃圾分类'],
  },
  {
    code: 'social',
    label: '社交实践',
    description: '校园交流、公共表达与社群协作',
    categories: ['公益实践'],
    keywords: ['交流', '引导', '协作', '青年', '社交', '分享会', '公共'],
  },
  {
    code: 'civic',
    label: '思政实践',
    description: '主题宣讲、文明引导与社会观察',
    categories: ['思想政治'],
    keywords: ['思政', '宣讲', '反诈', '文明', '红色', '国防', '社会观察'],
  },
]

export const HOBBY_TAG_META = Object.fromEntries(
  HOBBY_TAGS.map((tag) => [tag.code, tag]),
)

export const MAX_HOBBY_TAGS = 5

export const CATEGORY_META = {
  思想政治: { color: '#a855f7', soft: '#f4eafe', icon: '旗' },
  学术科技: { color: '#2563eb', soft: '#e9f1ff', icon: '研' },
  创新创业: { color: '#e26b1f', soft: '#fff0e4', icon: '创' },
  文艺体育: { color: '#d94872', soft: '#fdebf1', icon: '艺' },
  公益实践: { color: '#167a55', soft: '#e7f6ef', icon: '益' },
}

export const ACTIVITY_TYPE = {
  SPORTS: 'sports',
  VOLUNTEER: 'volunteer',
}

export const ACTIVITY_TYPE_LABEL = {
  [ACTIVITY_TYPE.SPORTS]: '文体活动',
  [ACTIVITY_TYPE.VOLUNTEER]: '志愿活动',
}

export const ACTIVITY_STATUS = {
  0: { label: '待审核', type: 'warning' },
  1: { label: '已发布', type: 'success' },
  2: { label: '已驳回', type: 'danger' },
  3: { label: '已结束', type: 'info' },
}

export const AUDIT_RESULT = {
  0: { label: '待审核', type: 'warning' },
  1: { label: '已通过', type: 'success' },
  2: { label: '已驳回', type: 'danger' },
}

export const BIZ_TYPE = {
  1: '社团注册',
  2: '社团注销',
  3: '社团考核',
  4: '文体活动',
  5: '志愿活动',
  6: '社团资料变更',
}

export const JOIN_STATUS = {
  0: { label: '申请中', type: 'warning' },
  1: { label: '已加入', type: 'success' },
  2: { label: '已退出', type: 'info' },
}

export const HOUR_STATUS = {
  0: { label: '待核定', type: 'warning' },
  1: { label: '已核定', type: 'success' },
  2: { label: '不予认定', type: 'danger' },
}

export const ASSESS_GRADE_OPTIONS = ['优秀', '合格', '基本合格', '不合格']

export const ASSESSMENT_STATUS = {
  0: { label: '待审定', type: 'warning' },
  1: { label: '已审定', type: 'success' },
}

export const REGISTRATION_STATUS = {
  0: { label: '已报名', type: 'primary' },
  1: { label: '已签到', type: 'success' },
  2: { label: '已取消', type: 'info' },
}
