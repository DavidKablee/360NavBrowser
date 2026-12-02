// Registers 360Nav Browser installs for announcements. The only place the LW Notifications key is used;
// the app never sees it. No dependencies: run with Node 18+.
//
//   LWN_API_KEY=... APP_KEY=... node server.mjs
//
// Env: LWN_API_KEY (required), APP_KEY (required: the app sends it as X-App-Key),
//      LWN_API_BASE (default https://api.lwnotifications.com), PORT (default 8790), HOST (default 127.0.0.1)
import http from 'node:http';
import { timingSafeEqual } from 'node:crypto';

const { LWN_API_KEY, APP_KEY } = process.env;
const LWN_API_BASE = (process.env.LWN_API_BASE || 'https://api.lwnotifications.com').replace(/\/$/, '');
const PORT = Number(process.env.PORT || 8790);
const HOST = process.env.HOST || '127.0.0.1';
if (!LWN_API_KEY || !APP_KEY) {
  console.error('LWN_API_KEY and APP_KEY must both be set');
  process.exit(1);
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const TOKEN = /^[A-Za-z0-9_:\-.]{100,4096}$/;

const sameKey = (given) => {
  const a = Buffer.from(String(given || ''));
  const b = Buffer.from(APP_KEY);
  return a.length === b.length && timingSafeEqual(a, b);
};

// Small per-address limit so the open route cannot be used to flood the provider.
const hits = new Map();
const limited = (ip) => {
  const now = Date.now();
  const recent = (hits.get(ip) || []).filter((t) => now - t < 3_600_000);
  recent.push(now);
  hits.set(ip, recent);
  if (hits.size > 10_000) hits.clear();
  return recent.length > 30;
};

const send = (res, status, body) => {
  res.writeHead(status, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify(body));
};

const readJson = (req) =>
  new Promise((resolve, reject) => {
    let raw = '';
    req.on('data', (c) => {
      raw += c;
      if (raw.length > 8192) { reject(new Error('too large')); req.destroy(); }
    });
    req.on('end', () => { try { resolve(JSON.parse(raw)); } catch { reject(new Error('bad json')); } });
    req.on('error', reject);
  });

http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://x');
  if (req.method === 'GET' && url.pathname === '/health') return send(res, 200, { ok: true });
  if (req.method !== 'POST' || url.pathname !== '/push/subscribe') return send(res, 404, { error: 'not found' });

  // Behind a reverse proxy the first X-Forwarded-For entry is the caller.
  const ip = String(req.headers['x-forwarded-for'] || req.socket.remoteAddress || '').split(',')[0].trim();
  if (!sameKey(req.headers['x-app-key'])) return send(res, 401, { error: 'unauthorised' });
  if (limited(ip)) return send(res, 429, { error: 'slow down' });

  let body;
  try { body = await readJson(req); } catch { return send(res, 400, { error: 'bad request' }); }
  if (!UUID.test(body?.installId || '') || !TOKEN.test(body?.fcmToken || '')) return send(res, 400, { error: 'bad request' });

  try {
    // The install id is random and unrelated to any person; LW always adds the "default" topic that broadcasts go to.
    const r = await fetch(`${LWN_API_BASE}/developers/v1/subscribe`, {
      method: 'POST',
      headers: { 'X-Api-Key': LWN_API_KEY, 'Content-Type': 'application/json' },
      body: JSON.stringify({ target: 'ANDROID', identifier: body.installId, android: { fcm_token: body.fcmToken } }),
      signal: AbortSignal.timeout(10_000),
    });
    if (!r.ok) {
      console.error('LW subscribe failed', r.status, (await r.text()).slice(0, 200));
      return send(res, 502, { error: 'upstream' });
    }
    return send(res, 200, { ok: true });
  } catch (e) {
    console.error('LW subscribe error', e.message);
    return send(res, 502, { error: 'upstream' });
  }
}).listen(PORT, HOST, () => console.log(`push gateway on ${HOST}:${PORT}`));
