import { request } from '../../api/request.js';
import { moduleApiPath } from '../../api/deployment.js';

const root = '/api/m3';
export const get = (path, signal) => request(root + path, { signal });
export const post = (path, json) =>
  request(root + path, { method: 'POST', json });
export const put = (path, json) =>
  request(root + path, { method: 'PUT', json });
export const remove = (path) => request(root + path, { method: 'DELETE' });
export const upload = (id, file) => {
  const body = new FormData();
  body.append('file', file);
  return request(`${root}/applications/${encodeURIComponent(id)}/materials`, {
    method: 'POST',
    body,
  });
};
export const materialUrl = (id, material) =>
  moduleApiPath(`${root}/applications/${encodeURIComponent(id)}/materials/${encodeURIComponent(material)}`);
export const projects = {
  NATIONAL: '国家奖学金',
  EXCELLENT: '优秀三好研究生',
  MERIT: '三好研究生',
  CADRE: '优秀研究生干部',
};
export const kinds = { TEACHING: '助教', ADMIN: '助管', RESEARCH: '助研' };
export const statuses = {
  DRAFT: '草稿',
  RETURNED: '退回修改',
  WAIT_TEACHER: '待导师意见',
  WAIT_UNIT: '待单位评议',
  UNIT_PUBLICITY: '单位公示',
  WAIT_SCHOOL: '待学校／授权主体审定',
  SCHOOL_PUBLICITY: '学校公示',
  WAIT_CONFIRM: '待结果确认',
  CONFIRMED: '已确认',
  REJECTED: '未通过',
  HANDED: '已交接',
  APPLIED: '待选聘',
  HIRED: '已聘任',
  WITHDRAWN: '已撤销',
};
export const caseStatuses = Object.fromEntries(
  Object.entries(statuses).filter(
    ([key]) => !['APPLIED', 'HIRED', 'WITHDRAWN', 'HANDED'].includes(key),
  ),
);
export const eligible = {
  ELIGIBLE: '符合资格',
  INELIGIBLE: '不符合资格',
  SUSPENDED: '暂停',
  PENDING: '待核实',
};
export const options = (values) =>
  Object.entries(values).map(([value, label]) => ({ value, label }));
export function hasActiveJobApplication(appointments, jobId) {
  return appointments.some(
    (a) =>
      a.record.jobId === jobId &&
      !['REJECTED', 'WITHDRAWN'].includes(a.record.status),
  );
}
export function jobApplicationLabel(appointments, jobId) {
  const records = appointments.filter((a) => a.record.jobId === jobId);
  if (records.some((a) => a.record.status === 'HIRED')) return '已聘任';
  if (hasActiveJobApplication(records, jobId)) return '申请待审批';
  return records.length ? '再次申请' : '申请岗位';
}
export const text = (name, label, max = 300, extra = {}) => ({
  name,
  label,
  max,
  ...extra,
});
export const date = (name, label) => ({ name, label, type: 'date' });
export const money = {
  name: 'amount',
  label: '核定金额（元）',
  type: 'number',
  min: 0,
  max: 9999999999.99,
  step: '0.01',
};
export const decisionFields = [
  text('opinion', '办理意见', 2000, { type: 'textarea' }),
  text('evidenceRef', '资格、评议或实际结论的依据文号／链接'),
];
export function scopeFields(context) {
  const scopes = context?.scopes || [];
  return [
    {
      name: 'unitId',
      label: '适用学院／单位',
      options: [...new Set(scopes.map((s) => s.unitId))].map((value) => ({
        value,
        label: value === 'SEM' ? '经济管理学院（SEM）' : value,
      })),
    },
    {
      name: 'batchId',
      label: '适用入学批次',
      options: [...new Set(scopes.map((s) => s.batchId))].map((value) => ({
        value,
        label: value,
      })),
    },
  ];
}
export function editable(record) {
  return ['DRAFT', 'RETURNED'].includes(record?.status);
}
export function canDecide(record, role) {
  return (
    (role === 'TEACHER' &&
      record?.category === 'SCHOLARSHIP' &&
      record.status === 'WAIT_TEACHER') ||
    (role === 'ADMIN' && ['WAIT_UNIT', 'WAIT_SCHOOL'].includes(record?.status))
  );
}
export function parseDates(value = '') {
  const values = value.trim() ? value.trim().split(/[\s,，]+/) : [];
  if (
    values.some(
      (x) =>
        !/^\d{4}-\d{2}-\d{2}$/.test(x) ||
        !Number.isFinite(Date.parse(x)) ||
        new Date(x).toISOString().slice(0, 10) !== x,
    )
  ) {
    throw new Error('休假与补班日期须使用 YYYY-MM-DD，以空格或逗号分隔。');
  }
  return [...new Set(values)];
}
