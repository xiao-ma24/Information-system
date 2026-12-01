import { reactive } from 'vue';
import { ApiError, request } from '../api/request.js';
import { campusMode } from '../api/deployment.js';

export const session = reactive({ user: null, ready: false, notice: '' });
let restoring;
let version = 0;

export function clearSession() {
  version += 1;
  session.user = null;
  session.ready = false;
}

export async function restoreSession() {
  if (session.ready && !campusMode) return session.user;
  if (!restoring) {
    const current = version;
    restoring = request('/api/auth/me').then((user) => {
      if (version === current) { session.user = user; session.ready = true; }
      return session.user;
    }).catch((error) => {
      if (error.status !== 401) throw error;
      session.user = null;
      session.ready = true;
      return null;
    }).finally(() => { restoring = null; });
  }
  return restoring;
}

export async function login(username, password) {
  const user = await request('/api/auth/login', { method: 'POST', json: { username, password } });
  version += 1;
  session.user = user;
  session.ready = true;
  session.notice = '';
  return user;
}

export async function logout() {
  await request('/api/auth/logout', { method: 'POST' });
  if (campusMode) {
    let response;
    try {
      response = await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin', redirect: 'error' });
    } catch (cause) {
      throw new ApiError('无法退出校园会话，请稍后重试', { cause });
    }
    if (!response.ok) {
      throw new ApiError('无法退出校园会话，请稍后重试', { status: response.status });
    }
  }
  clearSession();
  session.ready = true;
  session.notice = '';
}
