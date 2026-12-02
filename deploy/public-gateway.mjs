import http from 'node:http';
import zlib from 'node:zlib';
import { createReadStream } from 'node:fs';
import { stat } from 'node:fs/promises';
import path from 'node:path';
import { selectTabSession, writeTabCookies } from './tab-session.mjs';

const PORT = Number(process.env.PORT || 8090);
const publicOrigin = process.env.CAMPUS_PUBLIC_ORIGIN && new URL(process.env.CAMPUS_PUBLIC_ORIGIN).origin;
const safeMethods = new Set(['GET', 'HEAD']);

const AUTH = { host: '127.0.0.1', port: 18080 };
const LAB = { host: '127.0.0.1', port: 18009 };
const M15 = { host: '127.0.0.1', port: Number(process.env.M15_PORT || 18015) };
const labSite = process.env.MODULE09_SITE && path.resolve(process.env.MODULE09_SITE);
const m15Site = process.env.MODULE15_SITE && path.resolve(process.env.MODULE15_SITE);
const labTypes = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css',
  '.svg': 'image/svg+xml', '.png': 'image/png', '.ico': 'image/x-icon' };
const m15Types = { ...labTypes, '.json': 'application/json', '.webp': 'image/webp',
  '.woff': 'font/woff', '.woff2': 'font/woff2' };
const ROUTES = [
  { prefix: '/m02', target: { host: '127.0.0.1', port: Number(process.env.M02_PORT || 18002) }, spa: true },
  { prefix: '/m01', target: { host: '127.0.0.1', port: 18001 }, spa: false },
  { prefix: '/m03', target: { host: '127.0.0.1', port: 18003 }, spa: true },
  { prefix: '/m04', target: { host: '127.0.0.1', port: 18004 }, spa: false },
  { prefix: '/m05', target: { host: '127.0.0.1', port: Number(process.env.M05_PORT || 18005) }, spa: false },
  { prefix: '/m06', target: { host: '127.0.0.1', port: 18006 }, spa: false },
  { prefix: '/m08', target: { host: '127.0.0.1', port: 5182 }, spa: false },
  { prefix: '/m10', target: { host: '127.0.0.1', port: Number(process.env.M10_PORT || 18010) }, spa: false },
  { prefix: '/m11', target: { host: '127.0.0.1', port: Number(process.env.M11_PORT || 18011) }, spa: false },
  { prefix: '/m12', target: { host: '127.0.0.1', port: Number(process.env.M12_PORT || 18012) }, spa: false },
  { prefix: '/m13', target: { host: '127.0.0.1', port: Number(process.env.M13_PORT || 18013) }, spa: false },
  { prefix: '/m14', target: { host: '127.0.0.1', port: Number(process.env.M14_PORT || 18014) }, spa: false }
];

if (process.env.ENABLE_MODULE07 === 'true') {
  ROUTES.push({ prefix: '/m07', target: { host: '127.0.0.1', port: 18007 }, spa: true });
}

function json(res, status, body) {
  res.writeHead(status, { 'Content-Type': 'application/json;charset=UTF-8' });
  res.end(JSON.stringify(body));
}

function proxy(req, res, target, upstreamPath, retrySpa = false) {
  const headers = { ...req.headers, host: `${target.host}:${target.port}` };
  const tab = selectTabSession(headers, req.url.split('?')[0], req.method);
  // The edge already validated this public origin. Internal HTTP hosts differ from HTTPS.
  if (publicOrigin && headers.origin === publicOrigin && req.method !== 'OPTIONS') delete headers.origin;
  const upstream = http.request({
    hostname: target.host,
    port: target.port,
    path: upstreamPath,
    method: req.method,
    headers
  }, (response) => {
    writeTabCookies(response.headers, tab);
    if (response.statusCode === 404 && retrySpa && !upstreamPath.includes('.')) {
      response.resume();
      proxy(req, res, target, '/index.html', false);
      return;
    }
    const type = String(response.headers['content-type'] || '');
    const accepts = String(req.headers['accept-encoding'] || '').includes('gzip');
    if (!accepts || type.startsWith('text/event-stream') || response.headers['content-encoding']
        || !/text|javascript|json|css|html|svg/.test(type) || response.statusCode >= 300) {
      res.writeHead(response.statusCode, response.headers);
      response.pipe(res);
      return;
    }
    const chunks = [];
    response.on('data', (c) => chunks.push(c));
    response.on('end', () => {
      const body = Buffer.concat(chunks);
      zlib.gzip(body, (err, gz) => {
        if (err) {
          res.writeHead(response.statusCode, response.headers);
          res.end(body);
          return;
        }
        const headers = { ...response.headers, 'content-encoding': 'gzip', 'content-length': gz.length };
        delete headers['transfer-encoding'];
        res.writeHead(response.statusCode, headers);
        res.end(gz);
      });
    });
  });
  res.on('close', () => upstream.destroy());
  upstream.on('error', () => {
    if (!res.headersSent) json(res, 502, { error: 'bad_gateway' });
  });
  req.pipe(upstream);
}

async function serveLab(req, res, pathname) {
  if (req.method !== 'GET' && req.method !== 'HEAD') return json(res, 405, { error: 'method_not_allowed' });
  try {
    const relative = decodeURIComponent(pathname.slice('/m09/'.length));
    const filename = path.resolve(labSite, relative.startsWith('assets/') ? relative : 'index.html');
    if (!filename.startsWith(labSite + path.sep)) return json(res, 404, { error: 'not_found' });
    const info = await stat(filename);
    if (!info.isFile()) return json(res, 404, { error: 'not_found' });
    res.writeHead(200, { 'Content-Type': labTypes[path.extname(filename)] || 'application/octet-stream',
      'Content-Length': info.size });
    if (req.method === 'HEAD') return res.end();
    createReadStream(filename).on('error', () => res.destroy()).pipe(res);
  } catch {
    return json(res, 404, { error: 'not_found' });
  }
}

async function serveM15(req, res, pathname) {
  if (req.method !== 'GET' && req.method !== 'HEAD') return json(res, 405, { error: 'method_not_allowed' });
  try {
    const relative = decodeURIComponent(pathname.slice('/modules/m15/'.length)) || 'index.html';
    let filename = path.resolve(m15Site, relative);
    if (!filename.startsWith(m15Site + path.sep)) return json(res, 404, { error: 'not_found' });
    let info;
    try {
      info = await stat(filename);
      if (!info.isFile()) throw new Error('not a file');
    } catch {
      if (path.extname(relative)) return json(res, 404, { error: 'not_found' });
      filename = path.resolve(m15Site, 'index.html');
      info = await stat(filename);
    }
    res.writeHead(200, { 'Content-Type': m15Types[path.extname(filename)] || 'application/octet-stream',
      'Content-Length': info.size });
    if (req.method === 'HEAD') return res.end();
    createReadStream(filename).on('error', () => res.destroy()).pipe(res);
  } catch {
    return json(res, 404, { error: 'not_found' });
  }
}

const server = http.createServer((req, res) => {
  const origin = req.headers.origin;
  if (publicOrigin && !safeMethods.has(req.method) &&
      ((origin !== undefined && origin !== publicOrigin) || req.headers['sec-fetch-site'] === 'cross-site')) {
    return json(res, 403, { error: 'origin_not_allowed', message: '请从校园统一入口提交请求' });
  }
  const url = req.url || '/';
  const pathname = url.split('?')[0];
  if (pathname.startsWith('/api/m15/')) {
    return proxy(req, res, M15, '/api' + url.slice('/api/m15'.length));
  }
  if (m15Site && pathname === '/modules/m15') {
    res.writeHead(308, { Location: '/modules/m15/' });
    return res.end();
  }
  if (m15Site && pathname.startsWith('/modules/m15/')) return serveM15(req, res, pathname);
  if (labSite && pathname === '/m09') {
    res.writeHead(308, { Location: '/m09/' });
    return res.end();
  }
  if (labSite && pathname.startsWith('/m09/')) {
    if (pathname.startsWith('/m09/api/')) return proxy(req, res, LAB, url.slice('/m09'.length));
    if (pathname.startsWith('/m09/uploads/')) return proxy(req, res, LAB, '/api' + url.slice('/m09'.length));
    return serveLab(req, res, pathname);
  }
  if (url.split('?')[0] === '/m07/api/auth/health' && process.env.ENABLE_MODULE07 !== 'true') {
    return json(res, 404, { error: 'module_not_enabled' });
  }
  for (const route of ROUTES) {
    if (pathname === route.prefix || pathname.startsWith(route.prefix + '/')) {
      const routePath = pathname.slice(route.prefix.length) || '/';
      const rest = routePath + url.slice(pathname.length);
      if (['/m03', '/m05', '/m06', '/m07', '/m10', '/m11', '/m12', '/m13', '/m14'].includes(route.prefix) && safeMethods.has(req.method)
          && !/^\/(api|assets|uploads|files)(\/|$)/.test(routePath) && !routePath.includes('.')) {
        return proxy(req, res, route.target, '/index.html');
      }
      return proxy(req, res, route.target, rest, route.spa && !rest.startsWith('/api/'));
    }
  }
  return proxy(req, res, AUTH, url);
});

server.on('upgrade', (req, socket, head) => {
  if (publicOrigin && req.headers.origin !== undefined && req.headers.origin !== publicOrigin) {
    return socket.end('HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n');
  }
  if (!labSite || req.url?.split('?')[0] !== '/m09/api/notifications/ws') {
    return socket.end('HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n');
  }
  const endpoint = new URL(req.url, 'http://localhost');
  const headers = { ...req.headers, host: `${LAB.host}:${LAB.port}` };
  if (endpoint.searchParams.has('campus_tab')) {
    headers['x-campus-tab'] = endpoint.searchParams.get('campus_tab');
    endpoint.searchParams.delete('campus_tab');
  }
  selectTabSession(headers, '/m09/api/notifications/ws', req.method);
  const upstreamPath = endpoint.pathname.slice('/m09'.length) + endpoint.search;
  const upstream = http.request({ hostname: LAB.host, port: LAB.port, path: upstreamPath, headers });
  upstream.on('response', (response) => {
    response.resume();
    socket.end(`HTTP/1.1 ${response.statusCode} ${response.statusMessage}\r\nConnection: close\r\n\r\n`);
  });
  upstream.on('upgrade', (response, peer, responseHead) => {
    socket.write('HTTP/1.1 101 Switching Protocols\r\n' +
      Object.entries(response.headers).map(([name, value]) => `${name}: ${value}\r\n`).join('') + '\r\n');
    if (head.length) peer.write(head);
    if (responseHead.length) socket.write(responseHead);
    socket.on('close', () => peer.destroy());
    peer.on('error', () => socket.destroy());
    peer.on('close', () => socket.destroy());
    peer.pipe(socket).pipe(peer);
  });
  socket.on('error', () => upstream.destroy());
  upstream.on('error', () => socket.destroy());
  upstream.end();
});

server.listen(PORT, '127.0.0.1', () => {
  console.log(`public gateway http://127.0.0.1:${PORT}`);
});
