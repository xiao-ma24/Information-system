const TAB_KEY = 'campus.tab-session';

export function newTabSession() {
  return crypto.randomUUID().replaceAll('-', '');
}

export function rememberTabSession(slot) {
  sessionStorage.setItem(TAB_KEY, slot);
}

export function tabSessionHeaders(slot = sessionStorage.getItem(TAB_KEY)) {
  return slot ? { 'X-Campus-Tab': slot } : {};
}

export function forgetTabSession() {
  sessionStorage.removeItem(TAB_KEY);
}

export async function bindTabSession(slot = sessionStorage.getItem(TAB_KEY)) {
  if (!slot) return;
  if (!navigator.serviceWorker) throw new Error('浏览器无法隔离标签页会话');
  await navigator.serviceWorker.register('/campus-session-worker.js', { scope: '/' });
  const worker = await navigator.serviceWorker.ready;
  await new Promise((resolve, reject) => {
    const channel = new MessageChannel();
    const timeout = setTimeout(() => {
      channel.port1.close();
      reject(new Error('标签页会话绑定超时'));
    }, 5000);
    channel.port1.onmessage = event => {
      clearTimeout(timeout);
      channel.port1.close();
      if (event.data === true) resolve();
      else reject(new Error('无法绑定标签页会话'));
    };
    worker.active.postMessage({ type: 'bind-campus-tab', slot }, [channel.port2]);
  });
}
