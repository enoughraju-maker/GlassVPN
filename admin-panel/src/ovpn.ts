export interface ParsedOvpnMeta {
  host: string;
  port: number;
  protocol: 'UDP' | 'TCP';
  cipher: string;
  authDigest: string;
}

export function parseOvpnMeta(raw: string): ParsedOvpnMeta | null {
  let host = '';
  let port = 1194;
  let protocol: 'UDP' | 'TCP' = 'UDP';
  let cipher = 'AES-256-GCM';
  let authDigest = 'SHA256';

  for (const rawLine of raw.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith('#') || line.startsWith(';')) continue;
    const parts = line.split(/\s+/);
    const key = parts[0].toLowerCase();
    if (key === 'remote' && parts.length >= 2 && !host) {
      host = parts[1];
      if (parts[2] && !Number.isNaN(Number(parts[2]))) port = Number(parts[2]);
      if (parts[3]) protocol = parts[3].toUpperCase().startsWith('TCP') ? 'TCP' : 'UDP';
    } else if (key === 'port' && parts[1] && !Number.isNaN(Number(parts[1]))) {
      port = Number(parts[1]);
    } else if (key === 'proto' && parts[1]) {
      protocol = parts[1].toUpperCase().startsWith('TCP') ? 'TCP' : 'UDP';
    } else if (key === 'cipher' && parts[1]) {
      cipher = parts[1].toUpperCase();
    } else if (key === 'data-ciphers' && parts[1]) {
      cipher = parts[1].split(':')[0].toUpperCase();
    } else if (key === 'auth' && parts[1]) {
      authDigest = parts[1].toUpperCase();
    }
  }
  if (!host) return null;
  return { host, port, protocol, cipher, authDigest };
}

export function countryCodeToFlag(code: string): string {
  const clean = code.trim().toUpperCase();
  if (clean.length !== 2 || !/^[A-Z]{2}$/.test(clean)) return '🌐';
  return String.fromCodePoint(
    0x1f1e6 + (clean.charCodeAt(0) - 65),
    0x1f1e6 + (clean.charCodeAt(1) - 65)
  );
}

export function downloadOvpnFile(name: string, content: string) {
  const safeName = name.replace(/[^a-zA-Z0-9._-]+/g, '_').slice(0, 50) || 'server';
  const blob = new Blob([content], { type: 'application/x-openvpn-profile' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = safeName.endsWith('.ovpn') ? safeName : `${safeName}.ovpn`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}
