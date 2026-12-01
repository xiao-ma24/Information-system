import { request } from '../../api/request.js';
import { moduleApiPath } from '../../api/deployment.js';
export const categories = { ACTIVITY: '学术活动', JOURNAL_PAPER: '期刊论文', CONFERENCE_PAPER: '会议论文' };
export const statuses = { DRAFT: '草稿', WAIT_TEACHER: '待导师审核', TEACHER_RETURNED: '导师退回', WAIT_ADMIN: '待管理端确认', ADMIN_RETURNED: '管理端退回', CONFIRMED: '已确认' };
export const types = { LECTURE: '学术讲座', CONFERENCE: '学术会议', SEMINAR: '专题研讨', COMPETITION: '学科竞赛', OTHER: '其他活动' };
export const roles = { ATTENDEE: '听众', PRESENTER: '报告人', ORGANIZER: '组织者' };
export const languages = { ZH: '中文', EN: '英文', OTHER: '其他外语', UNKNOWN: '不确定' };
export const publications = { ACCEPTED: '已录用', PUBLISHED: '已发表' };
export const editable = r => r.status === 'DRAFT' || r.status.endsWith('RETURNED');
const base = '/api/m1/academic-submissions';
export const listSubmissions = (studentId = '', signal) => request(`${base}${studentId ? `?studentId=${encodeURIComponent(studentId)}` : ''}`, { signal });
export const getSubmission = id => request(`${base}/${encodeURIComponent(id)}`);
export const saveSubmission = (id, json) => request(id ? `${base}/${encodeURIComponent(id)}` : base, { method: id ? 'PUT' : 'POST', json });
export const deleteSubmission = id => request(`${base}/${encodeURIComponent(id)}`, { method: 'DELETE' });
export const submitSubmission = id => request(`${base}/${encodeURIComponent(id)}/submit`, { method: 'POST' });
export const reviewSubmission = (id, json, admin) => request(`${base}/${encodeURIComponent(id)}/${admin ? 'confirm' : 'review'}`, { method: 'POST', json });
export const uploadMaterial = (id, file) => {
  const body = new FormData(); body.append('file', file);
  return request(`${base}/${encodeURIComponent(id)}/materials`, { method: 'POST', body });
};
export const removeMaterial = (id, materialId) => request(`${base}/${encodeURIComponent(id)}/materials/${encodeURIComponent(materialId)}`, { method: 'DELETE' });
export async function downloadMaterial(material) {
  const path = `${base}/${encodeURIComponent(material.submissionId)}/materials/${encodeURIComponent(material.materialId)}`;
  const response = await fetch(moduleApiPath(path), { credentials: 'same-origin', redirect: 'error' });
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || '下载失败，请刷新后重试');
  }
  const url = URL.createObjectURL(await response.blob());
  const a = document.createElement('a'); a.href = url; a.download = material.fileName; a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
