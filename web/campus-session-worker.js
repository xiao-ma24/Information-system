const DB_NAME = 'campus-tab-sessions';
const STORE = 'clients';
const SLOT = /^[a-f0-9]{32}$/;
const SESSION_TTL = 24 * 60 * 60 * 1000;
const MODULE = /^\/(?:m(?:0[1-9]|1[0-5])|api\/m(?:0[1-9]|1[0-5])|modules\/m(?:0[1-9]|1[0-5]))(?:\/|$)/;
let database;

function openDatabase() {
  database ??= new Promise((resolve, reject) => {
    const request = indexedDB.open(DB_NAME, 1);
    request.onupgradeneeded = () => request.result.createObjectStore(STORE);
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
  return database;
}

async function transaction(mode, action) {
  const db = await openDatabase();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE, mode);
    const request = action(tx.objectStore(STORE));
    tx.oncomplete = () => resolve(request.result);
    tx.onabort = () => reject(tx.error);
  });
}

async function slotFor(id) {
  if (!id) return undefined;
  const record = await transaction('readonly', store => store.get(id));
  if (record && record.expires > Date.now()) return record.slot;
}

function saveSlot(id, slot) {
  return transaction('readwrite', store => store.put({ slot, expires: Date.now() + SESSION_TTL }, id));
}

async function cleanClients() {
  const clients = await self.clients.matchAll({ includeUncontrolled: true, type: 'window' });
  const live = new Set(clients.map(client => client.id));
  const now = Date.now();
  const db = await openDatabase();
  await new Promise((resolve, reject) => {
    const tx = db.transaction(STORE, 'readwrite');
    const scan = tx.objectStore(STORE).openCursor();
    scan.onsuccess = () => {
      const row = scan.result;
      if (!row) return;
      if (row.value.expires <= now && !live.has(row.key)) row.delete();
      row.continue();
    };
    tx.oncomplete = resolve;
    tx.onabort = () => reject(tx.error);
  });
}

self.addEventListener('install', event => event.waitUntil(self.skipWaiting()));
self.addEventListener('activate', event => event.waitUntil(self.clients.claim()));

self.addEventListener('message', event => {
  if (event.data?.type !== 'bind-campus-tab' || !event.source?.id || !event.ports[0]) return;
  const slot = event.data.slot;
  if (typeof slot !== 'string' || !SLOT.test(slot)) {
    event.ports[0].postMessage(false);
    return;
  }
  event.waitUntil(saveSlot(event.source.id, slot)
    .then(() => {
      event.ports[0].postMessage(true);
      return cleanClients();
    }, () => event.ports[0].postMessage(false)));
});

self.addEventListener('fetch', event => {
  const url = new URL(event.request.url);
  if (url.origin !== self.location.origin) return;
  const navigation = event.request.mode === 'navigate';
  if (!navigation && !MODULE.test(url.pathname) && !url.pathname.startsWith('/api/auth/')) return;
  event.respondWith(forward(event, navigation));
});

async function forward(event, navigation) {
  const request = event.request;
  let slot = await slotFor(navigation ? (event.replacesClientId || event.clientId) : event.clientId);
  const explicit = request.headers.get('X-Campus-Tab');
  if (explicit && SLOT.test(explicit)) slot = explicit;
  if (navigation && event.resultingClientId && slot) await saveSlot(event.resultingClientId, slot);
  if (!slot) return fetch(request);
  const headers = new Headers(request.headers);
  headers.set('X-Campus-Tab', slot);
  return fetch(new Request(request, {
    headers,
    mode: request.mode === 'navigate' || request.mode === 'no-cors' ? 'same-origin' : request.mode,
    cache: 'no-store',
  }));
}
