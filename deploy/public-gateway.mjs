import http from 'node:http';
import zlib from 'node:zlib';

const PORT = Number(process.env.PORT || 8090);

const AUTH = { host: '127.0.0.1', port: 18080 };
const ROUTES = [
  { prefix: '/m11', target: { host: '127.0.0.1', port: Number(process.env.M11_PORT || 18011) }, indexForPages: true },
  { prefix: '/m02', target: { host: '127.0.0.1', port: Number(process.env.M02_PORT || 18002) }, spa: true },
  { prefix: '/m03', target: { host: '127.0.0.1', port: 18003 }, spa: true },
  { prefix: '/m04', target: { host: '127.0.0.1', port: 18004 }, spa: false },
  { prefix: '/m05', target: { host: '127.0.0.1', port: Number(process.env.M05_PORT || 18005) }, indexForPages: true },
  { prefix: '/m08', target: { host: '127.0.0.1', port: 5182 }, spa: false },
  { prefix: '/m12', target: { host: '127.0.0.1', port: Number(process.env.M12_PORT || 18012) }, indexForPages: true },
  { prefix: '/m13', target: { host: '127.0.0.1', port: Number(process.env.M13_PORT || 18013) }, indexForPages: true },
  { prefix: '/m14', target: { host: '127.0.0.1', port: Number(process.env.M14_PORT || 18014) }, indexForPages: true }
];

function json(res, status, body) {
  res.writeHead(status, { 'Content-Type': 'application/json;charset=UTF-8' });
  res.end(JSON.stringify(body));
}

function proxy(req, res, target, upstreamPath, retrySpa = false) {
  const headers = { ...req.headers, host: `${target.host}:${target.port}` };
  const upstream = http.request({
    hostname: target.host,
    port: target.port,
    path: upstreamPath,
    method: req.method,
    headers
  }, (response) => {
    if (response.statusCode === 404 && retrySpa && !upstreamPath.includes('.')) {
      response.resume();
      proxy(req, res, target, '/index.html', false);
      return;
    }
    const type = String(response.headers['content-type'] || '');
    const accepts = String(req.headers['accept-encoding'] || '').includes('gzip');
    const eventStream = type.startsWith('text/event-stream');
    if (eventStream) res.once('close', () => upstream.destroy());
    if (!accepts || eventStream || !/text|javascript|json|css|html|svg/.test(type) || response.statusCode >= 300) {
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
  upstream.on('error', () => {
    if (!res.headersSent) json(res, 502, { error: 'bad_gateway' });
  });
  req.pipe(upstream);
}

http.createServer((req, res) => {
  const url = req.url || '/';
  const pathname = url.split('?')[0];
  for (const route of ROUTES) {
    if (pathname === route.prefix || pathname.startsWith(route.prefix + '/')) {
      const routePath = pathname.slice(route.prefix.length) || '/';
      if (route.indexForPages && (req.method === 'GET' || req.method === 'HEAD')
          && !/^\/(api|assets|uploads|files)(\/|$)/.test(routePath) && !routePath.includes('.')) {
        return proxy(req, res, route.target, '/index.html');
      }
      const rest = routePath + url.slice(pathname.length);
      return proxy(req, res, route.target, rest, route.spa);
    }
  }
  return proxy(req, res, AUTH, url);
}).listen(PORT, '127.0.0.1', () => {
  console.log(`public gateway http://127.0.0.1:${PORT}`);
});
