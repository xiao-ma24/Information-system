import { eligible, projects, statuses } from './api.js';

export const caseModules = [
  {
    id: 'scholarship',
    label: '国家奖学金',
    category: 'SCHOLARSHIP',
    endpoint: '/applications?category=SCHOLARSHIP',
    createLabel: '新增国奖申请',
    createRole: 'STUDENT',
    steps: [
      '申请与材料',
      '导师意见',
      '单位评议与公示',
      '学校审定与公示',
      '结果与交接',
    ],
  },
  {
    id: 'stipend',
    label: '国家助学金',
    endpoint: '/grants',
    createLabel: '新增助学金核定',
    createRole: 'ADMIN',
    steps: [
      '登记资格与金额',
      '核验并确认',
      '名单交接与回执',
      '变化重新核定（保留原版）',
    ],
  },
  {
    id: 'honors',
    label: '个人评优',
    category: 'HONOR',
    endpoint: '/applications?category=HONOR',
    createLabel: '新增评优申请',
    createRole: 'STUDENT',
    steps: ['申请与材料', '单位评议与公示', '授权主体审定与公示', '结果与交接'],
  },
];

export const caseStages = {
  DRAFT: '填报／登记',
  REVIEW: '审核／核定',
  PUBLICITY: '公示',
  RESULT: '结果／交接',
  REJECTED: '未通过',
};

export function allowedCaseModules(user) {
  const granted = user?.menus?.find((m) => m.name === 'awards')?.services || [];
  return caseModules.filter((m) => granted.includes(m.id));
}

export function caseStage(service, status) {
  if (status === 'REJECTED') return 'REJECTED';
  if (['CONFIRMED', 'HANDED'].includes(status)) return 'RESULT';
  if (['UNIT_PUBLICITY', 'SCHOOL_PUBLICITY'].includes(status))
    return 'PUBLICITY';
  if (service !== 'stipend' && ['DRAFT', 'RETURNED'].includes(status))
    return 'DRAFT';
  return 'REVIEW';
}

export function caseAction(service, record, role) {
  if (service === 'stipend') {
    return role === 'ADMIN'
      ? record.status === 'DRAFT'
        ? '核验资格与金额'
        : '查看核定／交接'
      : '查看核定结果';
  }
  if (role === 'STUDENT')
    return ['DRAFT', 'RETURNED'].includes(record.status)
      ? '继续填写申请'
      : '查看进度／结果';
  if (role === 'TEACHER')
    return record.status === 'WAIT_TEACHER' ? '填写导师意见' : '查看办理记录';
  if (['WAIT_UNIT', 'WAIT_SCHOOL'].includes(record.status)) return '评议／审定';
  if (['UNIT_PUBLICITY', 'SCHOOL_PUBLICITY'].includes(record.status))
    return '办理公示';
  if (record.status === 'WAIT_CONFIRM') return '确认来源结果';
  return record.status === 'CONFIRMED' ? '查看结果／交接' : '查看办理记录';
}

export function caseItem(service, record, students = [], role) {
  const module = caseModules.find((m) => m.id === service);
  const person = students.find((s) => s.studentId === record.studentId);
  return {
    key: `${service}:${record.id}`,
    service,
    record,
    moduleLabel: module.label,
    title:
      service === 'stipend'
        ? '国家助学金资格与金额核定'
        : projects[record.project],
    studentName: person?.studentName || record.studentId,
    statusLabel:
      service === 'stipend' && record.status === 'DRAFT'
        ? '待核定'
        : statuses[record.status],
    detail:
      service === 'stipend'
        ? `${eligible[record.eligibility]} · ${record.amount == null ? '金额待核实' : `¥${Number(record.amount).toFixed(2)}`} · 第 ${record.revision} 版`
        : record.ruleRef,
    stage: caseStage(service, record.status),
    actionLabel: caseAction(service, record, role),
  };
}

export function filterCases(
  items,
  { service = '', stage = '', period = '', search = '' } = {},
) {
  const query = search.trim().toLocaleLowerCase();
  return items.filter(
    (item) =>
      (!service || item.service === service) &&
      (!stage || item.stage === stage) &&
      (!period || item.record.period === period) &&
      (!query ||
        [
          item.moduleLabel,
          item.title,
          item.studentName,
          item.record.studentId,
          item.record.period,
          item.statusLabel,
        ]
          .join(' ')
          .toLocaleLowerCase()
          .includes(query)),
  );
}
