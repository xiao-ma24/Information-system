import { request } from '../../api/request.js';
import { moduleApiPath } from '../../api/deployment.js';

export const stages = {
  proposal: { name: '开题考核', summaryLabel: '研究内容与关键问题', planLabel: '研究计划', materials: { REPORT: '开题报告', LITERATURE: '文献总结', SUPPORTING: '补充材料' } },
  midterm: { name: '中期考核', summaryLabel: '研究进展与阶段成果', planLabel: '后续研究计划', materials: { REPORT: '中期报告', SUPPORTING: '补充材料' } },
};
export const statuses = { DRAFT: '草稿', WAIT_TEACHER: '待导师审阅', TEACHER_RETURNED: '导师退回', WAIT_ADMIN: '待考核登记', ADMIN_RETURNED: '管理端退回', PASSED: '考核通过', FAILED: '考核未通过' };
export const actions = { SUBMIT: '学生提交', WAIT_ADMIN: '导师审阅通过', TEACHER_RETURNED: '导师退回', ADMIN_RETURNED: '管理端退回', PASSED: '考核通过', FAILED: '考核未通过' };
export const reviewResults = { MEETS: '符合要求', NEEDS_WORK: '待完善', NOT_APPLICABLE: '不涉及' };
export const editable = record => ['DRAFT', 'TEACHER_RETURNED', 'ADMIN_RETURNED'].includes(record.status);
export const todayInShanghai = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());

export function assessmentApi(stage) {
  const base = `/api/m1/assessments/${stage}`;
  return {
    criteria: signal => request(`${base}/review-criteria`, { signal }),
    students: signal => request(`${base}/students`, { signal }),
    list: (studentId = '', signal) => request(`${base}${studentId ? `?studentId=${encodeURIComponent(studentId)}` : ''}`, { signal }),
    get: id => request(`${base}/${encodeURIComponent(id)}`),
    save: (id, json) => request(id ? `${base}/${encodeURIComponent(id)}` : base, { method: id ? 'PUT' : 'POST', json }),
    remove: id => request(`${base}/${encodeURIComponent(id)}`, { method: 'DELETE' }),
    submit: id => request(`${base}/${encodeURIComponent(id)}/submit`, { method: 'POST' }),
    review: (id, json, admin) => request(`${base}/${encodeURIComponent(id)}/${admin ? 'confirm' : 'review'}`, { method: 'POST', json }),
    upload: (id, kind, file) => {
      const body = new FormData(); body.append('file', file); body.append('kind', kind);
      return request(`${base}/${encodeURIComponent(id)}/materials`, { method: 'POST', body });
    },
    removeMaterial: (id, materialId) => request(`${base}/${encodeURIComponent(id)}/materials/${encodeURIComponent(materialId)}`, { method: 'DELETE' }),
  };
}
export async function downloadAssessmentMaterial(stage, material) {
  const path = `/api/m1/assessments/${stage}/${encodeURIComponent(material.submissionId)}/materials/${encodeURIComponent(material.materialId)}`;
  const response = await fetch(moduleApiPath(path), { credentials: 'same-origin', redirect: 'error' });
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || '材料下载失败，请刷新后重试');
  }
  const url = URL.createObjectURL(await response.blob());
  const link = document.createElement('a'); link.href = url; link.download = material.fileName; link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
