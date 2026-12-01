const base = '/m10';
const roles = {
  TEACHER: { role: '科研教师', scope: '01', tone: 'blue' },
  COLLEGE_SECRETARY: { role: '学院科研处', scope: '02', tone: 'teal' },
  RESEARCH_ADMIN: { role: '科研院管理员', scope: '03', tone: 'indigo' },
  TRANSFER_REVIEWER: { role: '科转院管理员', scope: '04', tone: 'amber' },
};

function statusCard(message, offerRefresh = false) {
  let notice = document.querySelector('#m10-portal-status');
  if (!notice) {
    notice = document.createElement('aside');
    notice.id = 'm10-portal-status';
    notice.setAttribute('role', 'status');
    notice.className = 'm10-portal-status';
    document.body.prepend(notice);
  }
  const label = document.createElement('span');
  label.textContent = message;
  const portal = document.createElement('a');
  portal.href = '/portal.html';
  portal.textContent = '返回校园门户';
  notice.replaceChildren(label, portal);
  if (offerRefresh) {
    const refresh = document.createElement('button');
    refresh.type = 'button';
    refresh.textContent = '重新读取数据';
    refresh.addEventListener('click', () => window.location.reload());
    notice.append(refresh);
  }
}

async function start() {
  const user = await fetch(base + '/api/auth/me', { credentials: 'same-origin', cache: 'no-store' });
  if (user.status === 401) {
    window.location.replace('/');
    return;
  }
  if (user.status === 403) {
    statusCard('当前统一账号尚未开通科研管理');
    return;
  }
  if (!user.ok) throw new Error('identity unavailable');
  const identity = await user.json();
  const role = roles[identity.role];
  if (!role) {
    statusCard('当前统一账号尚未开通科研管理');
    return;
  }

  const snapshot = await fetch(base + '/api/bootstrap', { credentials: 'same-origin', cache: 'no-store' });
  if (snapshot.status === 401) {
    window.location.replace('/');
    return;
  }
  if (!snapshot.ok) throw new Error('snapshot unavailable');
  let version = snapshot.headers.get('ETag');
  if (!version) throw new Error('snapshot version missing');
  const state = await snapshot.json();

  let pending = Promise.resolve();
  let blocked = false;
  const name = identity.name || identity.userId;
  const profile = {
    ...role,
    id: identity.userId,
    loginName: identity.userId,
    empId: identity.businessId,
    name,
    initials: name.slice(-1),
    roleCode: identity.role,
    college: identity.college,
    department: identity.department,
  };

  globalThis.__M10_PORTAL__ = {
    hydrate(lists) {
      for (const [key, list] of Object.entries(lists)) {
        if (!Array.isArray(state[key])) throw new Error('incomplete snapshot');
        list.splice(0, list.length, ...state[key]);
      }
      return profile;
    },
    randomDigits(length) {
      const bytes = crypto.getRandomValues(new Uint8Array(length));
      return Array.from(bytes, (byte, index) => index === 0 ? 1 + byte % 9 : byte % 10).join('');
    },
    save(_path, options) {
      pending = pending.then(async () => {
        if (blocked) return;
        try {
          const headers = new Headers(options.headers);
          headers.set('If-Match', version);
          const response = await fetch(base + '/api/bootstrap', { ...options, headers, cache: 'no-store' });
          if (response.status === 401) {
            blocked = true;
            window.location.replace('/');
            return;
          }
          if (response.ok && response.headers.get('ETag')) {
            version = response.headers.get('ETag');
            return;
          }
          blocked = true;
          const message = response.status === 412 || response.status === 409
            ? '科研数据版本已变化，本次修改未保存。'
            : '本次科研数据修改未保存，请核对权限或内容。';
          statusCard(message, true);
        } catch {
          blocked = true;
          statusCard('保存请求中断，请重新读取并核对最新数据。', true);
        }
      });
      return pending;
    },
    async logout() {
      try {
        const response = await fetch('/api/auth/logout', { method: 'POST', credentials: 'same-origin' });
        if (!response.ok) throw new Error('logout interrupted');
        blocked = true;
        window.location.assign('/');
      } catch {
        statusCard('暂时无法退出校园会话，请稍后重试。');
      }
    },
  };
  await import('./index-CCVK1Dns.js');
}

start().catch(() => statusCard('暂时无法读取科研管理数据，请稍后重试。', true));
