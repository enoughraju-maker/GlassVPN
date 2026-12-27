import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import express from 'express';
import admin from 'firebase-admin';
import { getFirestore } from 'firebase-admin/firestore';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const configPath = path.join(__dirname, 'firebase-applet-config.json');
const firebaseConfig = JSON.parse(fs.readFileSync(configPath, 'utf8'));
const ADMIN_EMAIL = 'enoughraju@gmail.com';

if (!admin.apps.length) {
  admin.initializeApp({
    projectId: firebaseConfig.projectId
  });
}

const db = getFirestore(admin.app(), firebaseConfig.firestoreDatabaseId);
const app = express();
app.use(express.json({ limit: '1mb' }));

// CORS for public Android/preview read endpoints
app.use('/api/public', (_req, res, next) => {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'GET,OPTIONS');
  res.setHeader('Cache-Control', 'public, max-age=60');
  next();
});

const DEFAULT_CONFIG = {
  adsEnabled: true,
  bannerEnabled: true,
  interstitialEnabled: true,
  rewardedEnabled: true,
  admobAppId: 'ca-app-pub-3940256099942544~3347511713',
  admobBannerId: 'ca-app-pub-3940256099942544/6300978111',
  admobInterstitialId: 'ca-app-pub-3940256099942544/1033173712',
  admobRewardedId: 'ca-app-pub-3940256099942544/5224354917',
  rewardBoostMinutes: 30,
  interstitialCooldownSec: 60,
  privacyPolicyUrl: 'https://enoughraju-maker.github.io/GlassVPN/privacy-policy.html',
  supportEmail: 'enoughraju@gmail.com',
  appNotice: '',
  maintenanceMode: false,
  maintenanceMessage: 'GlassVPN is undergoing quick maintenance. Please try again soon.',
  minVersionCode: 1
};

async function requireAdmin(req, res, next) {
  const authHeader = req.headers.authorization || '';
  if (!authHeader.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Missing Authorization bearer token.' });
  }
  const token = authHeader.slice(7).trim();
  try {
    const decoded = await admin.auth().verifyIdToken(token);
    if (decoded.email !== ADMIN_EMAIL || decoded.email_verified !== true) {
      return res.status(403).json({ error: 'Access denied: admin account required.' });
    }
    req.user = decoded;
    return next();
  } catch (err) {
    return res.status(401).json({ error: 'Invalid or expired sign-in token.' });
  }
}

// Public config consumed by the GlassVPN Android app
app.get('/api/public/config', async (_req, res) => {
  try {
    const snap = await db.collection('app_config').doc('default').get();
    const data = snap.exists ? snap.data() : {};
    res.json(serializePublicConfig(data));
  } catch (err) {
    console.error('Failed to read public config:', err);
    res.json({ ...DEFAULT_CONFIG, fallback: true });
  }
});

function serializePublicConfig(data = {}) {
  return {
    adsEnabled: data.adsEnabled ?? DEFAULT_CONFIG.adsEnabled,
    bannerEnabled: data.bannerEnabled ?? DEFAULT_CONFIG.bannerEnabled,
    interstitialEnabled: data.interstitialEnabled ?? DEFAULT_CONFIG.interstitialEnabled,
    rewardedEnabled: data.rewardedEnabled ?? DEFAULT_CONFIG.rewardedEnabled,
    admobAppId: data.admobAppId || DEFAULT_CONFIG.admobAppId,
    admobBannerId: data.admobBannerId || DEFAULT_CONFIG.admobBannerId,
    admobInterstitialId: data.admobInterstitialId || DEFAULT_CONFIG.admobInterstitialId,
    admobRewardedId: data.admobRewardedId || DEFAULT_CONFIG.admobRewardedId,
    rewardBoostMinutes: Number(data.rewardBoostMinutes ?? DEFAULT_CONFIG.rewardBoostMinutes),
    interstitialCooldownSec: Number(data.interstitialCooldownSec ?? DEFAULT_CONFIG.interstitialCooldownSec),
    privacyPolicyUrl: data.privacyPolicyUrl || DEFAULT_CONFIG.privacyPolicyUrl,
    supportEmail: data.supportEmail || DEFAULT_CONFIG.supportEmail,
    appNotice: data.appNotice || '',
    maintenanceMode: Boolean(data.maintenanceMode),
    maintenanceMessage: data.maintenanceMessage || DEFAULT_CONFIG.maintenanceMessage,
    minVersionCode: Number(data.minVersionCode ?? 1),
    updatedAt: data.updatedAt || null
  };
}

function serializePublicServer(doc) {
  const d = doc.data();
  return {
    id: doc.id,
    name: d.name,
    countryLong: d.countryLong,
    countryShort: d.countryShort,
    host: d.host,
    ipAddress: d.ipAddress || '',
    port: d.port,
    protocol: d.protocol,
    cipher: d.cipher || 'AES-128-CBC',
    authDigest: d.authDigest || 'SHA1',
    pingMs: d.pingMs || 0,
    speedBps: d.speedBps || 0,
    source: d.source || 'CUSTOM',
    ovpnConfig: d.ovpnConfig
  };
}

// Public active server list consumed by the GlassVPN Android app
app.get('/api/public/servers', async (_req, res) => {
  try {
    const snap = await db.collection('vpn_servers').where('enabled', '==', true).limit(100).get();
    const servers = snap.docs.map(serializePublicServer);
    res.json({ count: servers.length, servers });
  } catch (err) {
    console.error('Failed to read public servers:', err);
    res.status(500).json({ error: 'Unable to load published servers.' });
  }
});

// Shared Firestore live hub for Server-Sent Events (instant push to Android app)
const sseClients = new Set();
let latestConfigPayload = serializePublicConfig({});
let latestServersPayload = { count: 0, servers: [] };
let liveListenersStarted = false;

function broadcastSse(eventName, payload) {
  const frame = `event: ${eventName}\ndata: ${JSON.stringify(payload)}\n\n`;
  for (const client of sseClients) {
    try {
      client.write(frame);
    } catch {
      sseClients.delete(client);
    }
  }
}

function ensureLiveListeners() {
  if (liveListenersStarted) return;
  liveListenersStarted = true;
  db.collection('app_config').doc('default').onSnapshot(
    (snap) => {
      latestConfigPayload = serializePublicConfig(snap.exists ? snap.data() : {});
      broadcastSse('config', latestConfigPayload);
    },
    (err) => console.error('Live config snapshot error:', err)
  );
  db.collection('vpn_servers').where('enabled', '==', true).limit(100).onSnapshot(
    (snap) => {
      latestServersPayload = { count: snap.size, servers: snap.docs.map(serializePublicServer) };
      broadcastSse('servers', latestServersPayload);
    },
    (err) => console.error('Live servers snapshot error:', err)
  );
}

app.get('/api/public/stream', (req, res) => {
  ensureLiveListeners();
  res.setHeader('Content-Type', 'text/event-stream; charset=utf-8');
  res.setHeader('Cache-Control', 'no-cache, no-transform');
  res.setHeader('Connection', 'keep-alive');
  res.setHeader('X-Accel-Buffering', 'no');
  res.flushHeaders?.();

  res.write(`event: config\ndata: ${JSON.stringify(latestConfigPayload)}\n\n`);
  res.write(`event: servers\ndata: ${JSON.stringify(latestServersPayload)}\n\n`);
  sseClients.add(res);

  const keepAlive = setInterval(() => {
    try {
      res.write(': ping\n\n');
    } catch {
      clearInterval(keepAlive);
      sseClients.delete(res);
    }
  }, 25000);

  req.on('close', () => {
    clearInterval(keepAlive);
    sseClients.delete(res);
  });
});

// Parse VPN Gate CSV cleanly on server (bypasses browser CORS)
function parseOvpnMeta(raw) {
  let host = '';
  let port = 443;
  let protocol = 'TCP';
  let cipher = 'AES-128-CBC';
  let authDigest = 'SHA1';

  for (const rawLine of raw.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith('#') || line.startsWith(';')) continue;
    const parts = line.split(/\s+/);
    const key = parts[0].toLowerCase();
    if (key === 'remote' && parts.length >= 2 && !host) {
      host = parts[1];
      if (parts[2] && !Number.isNaN(Number(parts[2]))) port = Number(parts[2]);
      if (parts[3]) protocol = parts[3].toUpperCase().startsWith('UDP') ? 'UDP' : 'TCP';
    } else if (key === 'port' && parts[1] && !Number.isNaN(Number(parts[1]))) {
      port = Number(parts[1]);
    } else if (key === 'proto' && parts[1]) {
      protocol = parts[1].toUpperCase().startsWith('UDP') ? 'UDP' : 'TCP';
    } else if (key === 'cipher' && parts[1]) {
      cipher = parts[1].toUpperCase();
    } else if (key === 'data-ciphers' && parts[1]) {
      cipher = parts[1].split(':')[0].toUpperCase();
    } else if (key === 'auth' && parts[1]) {
      authDigest = parts[1].toUpperCase();
    }
  }
  return { host, port, protocol, cipher, authDigest };
}

function parseVpnGateCsv(csvTexts, limit = 100) {
  const byIp = new Map();
  for (const csvText of csvTexts) {
    for (const rawLine of csvText.split(/\r?\n/)) {
      const line = rawLine.trim();
      if (!line || line.startsWith('*') || line.startsWith('#')) continue;
      const cols = line.split(',');
      if (cols.length < 15) continue;
      const hostName = cols[0].trim();
      const ipAddress = cols[1].trim();
      const score = Number(cols[2].trim()) || 0;
      const pingMs = Math.max(1, Number(cols[3].trim()) || 999);
      const speedBps = Number(cols[4].trim()) || 0;
      const countryLong = (cols[5].trim() || 'Global').replace('Republic of', '').replace('Korea ', 'South Korea').trim() || 'Global';
      const countryShort = cols[6].trim().toUpperCase().slice(0, 8);
      const sessions = Number(cols[7].trim()) || 0;
      const b64 = cols[14].trim();
      if (!ipAddress || !b64) continue;

      const prev = byIp.get(ipAddress);
      if (prev && prev.score >= score) continue;

      let ovpnConfig = '';
      try {
        ovpnConfig = Buffer.from(b64, 'base64').toString('utf8');
      } catch {
        continue;
      }
      if (!ovpnConfig.includes('remote') || ovpnConfig.length > 120000) continue;
      const meta = parseOvpnMeta(ovpnConfig);
      if (!meta.host) continue;

      byIp.set(ipAddress, {
        key: `${ipAddress}-${meta.port}-${meta.protocol}`,
        name: `${countryLong} · ${hostName}`,
        countryLong,
        countryShort,
        host: meta.host,
        ipAddress,
        port: meta.port,
        protocol: meta.protocol,
        cipher: meta.cipher,
        authDigest: meta.authDigest,
        pingMs,
        speedBps,
        sessions,
        score,
        source: 'VPNGATE',
        ovpnConfig
      });
    }
  }

  const sorted = Array.from(byIp.values()).sort(
    (a, b) => b.score - a.score || b.speedBps - a.speedBps
  );

  // Round-robin balance across countries so every country appears near the top
  const buckets = new Map();
  for (const srv of sorted) {
    const cc = srv.countryShort || 'GL';
    if (!buckets.has(cc)) buckets.set(cc, []);
    buckets.get(cc).push(srv);
  }
  const balanced = [];
  const keys = Array.from(buckets.keys());
  while (balanced.length < limit && keys.length > 0) {
    for (let i = 0; i < keys.length && balanced.length < limit; i++) {
      const q = buckets.get(keys[i]);
      if (q && q.length > 0) balanced.push(q.shift());
    }
    for (let i = keys.length - 1; i >= 0; i--) {
      if (buckets.get(keys[i]).length === 0) keys.splice(i, 1);
    }
  }
  return balanced;
}

// Verified admin endpoint to pull live VPN Gate configs merged from primary + mirror feeds
app.get('/api/admin/vpngate', requireAdmin, async (_req, res) => {
  const sources = [
    { url: 'https://www.vpngate.net/api/iphone/', label: 'Live' },
    { url: 'https://raw.githubusercontent.com/GeorgeXie2333/vpngate-list-mirror/main/data/vpngate.csv', label: 'Mirror' }
  ];

  const csvTexts = [];
  const labels = [];
  let lastErr = '';
  for (const src of sources) {
    try {
      const controller = new AbortController();
      const timeout = setTimeout(() => controller.abort(), 14000);
      const response = await fetch(src.url, {
        signal: controller.signal,
        headers: { 'User-Agent': 'GlassVPN-Admin/1.2' }
      });
      clearTimeout(timeout);
      if (!response.ok) {
        lastErr = `HTTP ${response.status} from ${src.label}`;
        continue;
      }
      const csv = await response.text();
      if (csv && csv.includes(',')) {
        csvTexts.push(csv);
        labels.push(src.label);
      }
    } catch (err) {
      lastErr = err instanceof Error ? err.message : String(err);
    }
  }

  if (csvTexts.length > 0) {
    const servers = parseVpnGateCsv(csvTexts, 100);
    if (servers.length > 0) {
      const countries = new Set(servers.map((s) => s.countryShort)).size;
      return res.json({
        source: labels.length > 1 ? 'VPN Gate Live + Mirror' : `VPN Gate ${labels[0]}`,
        count: servers.length,
        countries,
        servers
      });
    }
  }
  return res.status(502).json({ error: `Unable to fetch VPN Gate list: ${lastErr || 'no data'}` });
});

app.get('/api/health', (_req, res) => res.json({ ok: true }));

const distDir = path.join(__dirname, 'dist');
app.use(express.static(distDir));
app.get('*', (_req, res) => {
  res.sendFile(path.join(distDir, 'index.html'));
});

const port = Number(process.env.PORT || 8080);
const host = process.env.K_SERVICE ? '0.0.0.0' : '127.0.0.1';
app.listen(port, host, () => {
  console.log(`GlassVPN Admin running at http://localhost:${port}`);
});
