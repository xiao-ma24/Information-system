import { request } from '../../api/request.js';

const base = '/api/m1/academic-activities';
export const activityStudents = (signal) => request(`${base}/students`, { signal });
export const listActivities = (studentId = '', signal) => request(
  `${base}${studentId ? `?studentId=${encodeURIComponent(studentId)}` : ''}`, { signal });
export const createActivity = (json) => request(base, { method: 'POST', json });
export const updateActivity = (id, json) => request(`${base}/${encodeURIComponent(id)}`, { method: 'PUT', json });
export const deleteActivity = (id) => request(`${base}/${encodeURIComponent(id)}`, { method: 'DELETE' });
