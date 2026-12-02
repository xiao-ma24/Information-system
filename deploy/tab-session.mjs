const SESSION = 'CAMPUS_SESSION';
const TAB_HEADER = 'x-campus-tab';
const TAB_PREFIX = 'CAMPUS_TAB_';
const MODULE_PATH = /^\/(?:m(?:0[1-9]|1[0-5])|api\/m(?:0[1-9]|1[0-5])|modules\/m(?:0[1-9]|1[0-5]))(?:\/|$)/;
const MAX_AGE_ZERO = /(?:^|;)\s*Max-Age=0(?:;|$)/i;
const LIBRARY_SESSION = 'JSESSIONID';

function cookieValue(cookies, name) {
  const prefix = name + '=';
  return cookies.find(cookie => cookie.startsWith(prefix))?.slice(prefix.length);
}

function librarySetCookie(name, value = '', attributes = []) {
  return [`${name}=${value}`, ...attributes, ' Path=/m11/', ' Secure', ' HttpOnly', ' SameSite=Lax'].join(';');
}

export function selectTabSession(headers, pathname, method) {
  const slot = headers[TAB_HEADER];
  delete headers[TAB_HEADER];
  const cookies = (headers.cookie || '').split(';').map(cookie => cookie.trim()).filter(Boolean);
  const valid = typeof slot === 'string' && /^[0-9a-f]{32}$/.test(slot);
  const login = pathname === '/api/auth/login' && method === 'POST';
  const logout = pathname === '/api/auth/logout' && method === 'POST';
  const sessionRoute = logout || pathname === '/api/auth/me' || MODULE_PATH.test(pathname);
  const scoped = slot !== undefined && (login || sessionRoute);
  const tabCookie = valid ? TAB_PREFIX + slot : null;
  const token = tabCookie ? cookieValue(cookies, tabCookie) : null;
  // An unbound browser request must not fall back to a previous shared login.
  const useTab = sessionRoute && (scoped || cookies.some(cookie => cookie.startsWith(TAB_PREFIX)));
  const library = /^\/m11(?:\/|$)/.test(pathname);
  const libraryCookie = tabCookie && `${tabCookie}_M11`;
  const libraryToken = useTab && library && libraryCookie && cookieValue(cookies, libraryCookie);
  const forwarded = cookies.filter(cookie =>
    !cookie.startsWith(TAB_PREFIX) && !(useTab && (
      cookie.startsWith(SESSION + '=') || (library && cookie.startsWith(LIBRARY_SESSION + '=')))));

  if (useTab && token) forwarded.push(SESSION + '=' + token);
  // M11 validates the selected campus tab itself against the central auth service.
  // Forward only that tab's header and cookie; never expose other tab cookies.
  if (library && valid && token) {
    headers[TAB_HEADER] = slot;
    forwarded.push(tabCookie + '=' + token);
  }
  if (libraryToken) forwarded.push(LIBRARY_SESSION + '=' + libraryToken);
  if (forwarded.length) headers.cookie = forwarded.join('; ');
  else delete headers.cookie;

  return { tabCookie, login, logout, scoped, library, libraryCookie };
}

export function writeTabCookies(headers, tab) {
  if (!tab.scoped) return;
  headers['cache-control'] = 'private, no-store';
  if (!headers['set-cookie']) return;
  headers['set-cookie'] = headers['set-cookie'].flatMap(cookie => {
    if (tab.library && cookie.startsWith(LIBRARY_SESSION + '=')) {
      if (!tab.libraryCookie) return [];
      const [value, ...parts] = cookie.slice(LIBRARY_SESSION.length + 1).split(';');
      const attributes = parts.filter(part => !/^\s*(Path|Domain|Secure|HttpOnly|SameSite)(?:=|\s*$)/i.test(part));
      return [librarySetCookie(tab.libraryCookie, value, attributes)];
    }
    if (!cookie.startsWith(SESSION + '=')) return [cookie];
    const scoped = tab.tabCookie ? tab.tabCookie + cookie.slice(SESSION.length) : null;
    if (tab.login && scoped && !MAX_AGE_ZERO.test(cookie)) {
      return [scoped, SESSION + '=; Path=/; Max-Age=0; Secure; HttpOnly; SameSite=Lax'];
    }
    // Logout revokes the selected token. Leaving the shared cookie untouched avoids
    // clearing a different account that signed in while the logout was in flight.
    if (tab.logout) return scoped ? [scoped, librarySetCookie(tab.libraryCookie, '', [' Max-Age=0'])] : [];
    return [];
  });
}
