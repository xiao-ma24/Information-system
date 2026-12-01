import { request } from '../../api/request.js';
import { moduleApiPath } from '../../api/deployment.js';

export const statuses = { DRAFT: '草稿', WAIT_TEACHER: '待导师审核', TEACHER_RETURNED: '导师退回', WAIT_ADMIN: '待考核登记', ADMIN_RETURNED: '管理端退回', PASSED: '考核通过', FAILED: '考核未通过' };
export const materialKinds = { REPORT: '实践报告', PROOF: '实践证明' };
export const actions = { SUBMIT: '学生提交', WAIT_ADMIN: '导师审核通过', TEACHER_RETURNED: '导师退回', ADMIN_RETURNED: '管理端退回', PASSED: '考核通过', FAILED: '考核未通过' };
export const editable = record => ['DRAFT', 'TEACHER_RETURNED', 'ADMIN_RETURNED'].includes(record.status);
const base = '/api/m1/practice-submissions';
export const practiceStudents = signal => request(`${base}/students`, { signal });
export const listPractices = (studentId = '', signal) => request(`${base}${studentId ? `?studentId=${encodeURIComponent(studentId)}` : ''}`, { signal });
export const getPractice = id => request(`${base}/${encodeURIComponent(id)}`);
export const savePractice = (id, json) => request(id ? `${base}/${encodeURIComponent(id)}` : base, { method: id ? 'PUT' : 'POST', json });
export const deletePractice = id => request(`${base}/${encodeURIComponent(id)}`, { method: 'DELETE' });
export const submitPractice = id => request(`${base}/${encodeURIComponent(id)}/submit`, { method: 'POST' });
export const reviewPractice = (id, json, admin) => request(`${base}/${encodeURIComponent(id)}/${admin ? 'confirm' : 'review'}`, { method: 'POST', json });
export const uploadPracticeMaterial = (id, kind, file) => {
  const body = new FormData(); body.append('file', file); body.append('kind', kind);
  return request(`${base}/${encodeURIComponent(id)}/materials`, { method: 'POST', body });
};
export const removePracticeMaterial = (id, materialId) => request(`${base}/${encodeURIComponent(id)}/materials/${encodeURIComponent(materialId)}`, { method: 'DELETE' });
export async function downloadPracticeMaterial(material) {
  const path = `${base}/${encodeURIComponent(material.submissionId)}/materials/${encodeURIComponent(material.materialId)}`;
  const response = await fetch(moduleApiPath(path), { credentials: 'same-origin', redirect: 'error' });
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || '材料下载失败，请刷新后重试');
  }
  const url = URL.createObjectURL(await response.blob());
  const link = document.createElement('a'); link.href = url; link.download = material.fileName; link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
