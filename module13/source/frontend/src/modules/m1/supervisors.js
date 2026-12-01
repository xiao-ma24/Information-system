import { request } from '../../api/request.js';
import { moduleApiPath } from '../../api/deployment.js';

const base = '/api/m1/supervisors';
export const supervisorFilters = (signal) => request(`${base}/filters`, { signal });
export const searchSupervisors = (query, signal) => request(`${base}?${new URLSearchParams(query)}`, { signal });
export const supervisorDetail = (teacherId, signal) => request(`${base}/${encodeURIComponent(teacherId)}`, { signal });
export const mySupervisor = (signal) => request(`${base}/mine`, { signal });
export const supervisorApplications = (signal) => request(`${base}/applications`, { signal });
export const mySupervisedStudents = (signal) => request(`${base}/students`, { signal });
export function validateSupervisorResume(file) {
  if (!file || !file.size) throw new Error('请上传个人简历');
  if (file.size > 5 * 1024 * 1024) throw new Error('简历不能超过5MB');
  if (!/\.(pdf|docx)$/i.test(file.name)) throw new Error('请上传PDF或Word（.docx）简历');
}
export function applyForSupervisor(teacherId, resume) {
  validateSupervisorResume(resume);
  const body = new FormData();
  body.append('teacherId', teacherId);
  body.append('resume', resume);
  return request(`${base}/applications`, { method: 'POST', body });
}
export const supervisorResumeUrl = (id) => moduleApiPath(`${base}/applications/${encodeURIComponent(id)}/resume`);
export const reviewSupervisorApplication = (id, json) => request(`${base}/applications/${encodeURIComponent(id)}/review`, { method: 'POST', json });
export const supervisorStudents = (teacherId, signal) => request(`${base}/${encodeURIComponent(teacherId)}/students`, { signal });
export const applicationStatuses = { PENDING: '待导师处理', ACCEPTED: '已同意', REJECTED: '已拒绝' };
