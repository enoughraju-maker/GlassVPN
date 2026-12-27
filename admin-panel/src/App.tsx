import { useEffect, useMemo, useRef, useState } from 'react';
import { onAuthStateChanged, User } from 'firebase/auth';
import {
  addDoc,
  collection,
  deleteDoc,
  doc,
  onSnapshot,
  setDoc,
  updateDoc
} from 'firebase/firestore';
import {
  Check,
  Copy,
  Download,
  Globe,
  LayoutDashboard,
  LogOut,
  Megaphone,
  Plus,
  RefreshCw,
  Search,
  Settings,
  Shield,
  Trash2,
  Upload
} from 'lucide-react';
import {
  ADMIN_EMAIL,
  auth,
  completeRedirectSignIn,
  db,
  handleFirestoreError,
  OperationType,
  signInWithGoogle,
  signOutAdmin
} from './firebase';
import { countryCodeToFlag, downloadOvpnFile, parseOvpnMeta } from './ovpn';

interface AppConfig {
  adsEnabled: boolean;
  bannerEnabled: boolean;
  interstitialEnabled: boolean;
  rewardedEnabled: boolean;
  admobAppId: string;
  admobBannerId: string;
  admobInterstitialId: string;
  admobRewardedId: string;
  rewardBoostMinutes: number;
  interstitialCooldownSec: number;
  privacyPolicyUrl: string;
  supportEmail: string;
  appNotice: string;
  maintenanceMode: boolean;
  maintenanceMessage: string;
  minVersionCode: number;
  updatedBy: string;
  updatedAt: string;
}

interface VpnServer {
  id: string;
  name: string;
  countryLong: string;
  countryShort: string;
  host: string;
  ipAddress?: string;
  port: number;
  protocol: 'UDP' | 'TCP';
  cipher?: string;
  authDigest?: string;
  pingMs?: number;
  speedBps?: number;
  source: 'VPNGATE' | 'CUSTOM';
  enabled: boolean;
  ovpnConfig: string;
  ownerId: string;
  createdAt: string;
}

interface VpnGateCandidate {
  key: string;
  name: string;
  countryLong: string;
  countryShort: string;
  host: string;
  ipAddress: string;
  port: number;
  protocol: 'UDP' | 'TCP';
  cipher: string;
  authDigest: string;
  pingMs: number;
  speedBps: number;
  sessions: number;
  score: number;
  source: 'VPNGATE';
  ovpnConfig: string;
}

const TEST_ADMOB = {
  admobAppId: 'ca-app-pub-3940256099942544~3347511713',
  admobBannerId: 'ca-app-pub-3940256099942544/6300978111',
  admobInterstitialId: 'ca-app-pub-3940256099942544/1033173712',
  admobRewardedId: 'ca-app-pub-3940256099942544/5224354917'
};

const EMPTY_CONFIG: AppConfig = {
  adsEnabled: true,
  bannerEnabled: true,
  interstitialEnabled: true,
  rewardedEnabled: true,
  ...TEST_ADMOB,
  rewardBoostMinutes: 30,
  interstitialCooldownSec: 60,
  privacyPolicyUrl: 'https://enoughraju-maker.github.io/GlassVPN/privacy-policy.html',
  supportEmail: 'enoughraju@gmail.com',
  appNotice: '',
  maintenanceMode: false,
  maintenanceMessage: 'GlassVPN is undergoing quick maintenance. Please try again soon.',
  minVersionCode: 1,
  updatedBy: '',
  updatedAt: ''
};

type Tab = 'overview' | 'ads' | 'servers' | 'settings';

export default function App() {
  const [user, setUser] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);
  const [tab, setTab] = useState<Tab>('overview');
  const [toast, setToast] = useState<string | null>(null);
  const [toastIsError, setToastIsError] = useState(false);

  const [config, setConfig] = useState<AppConfig>(EMPTY_CONFIG);
  const [savingConfig, setSavingConfig] = useState(false);
  const [servers, setServers] = useState<VpnServer[]>([]);
  const [copiedKey, setCopiedKey] = useState<string | null>(null);

  // Upload / Paste modal
  const [uploadName, setUploadName] = useState('');
  const [uploadCountry, setUploadCountry] = useState('Global');
  const [uploadCode, setUploadCode] = useState('GL');
  const [uploadRaw, setUploadRaw] = useState('');
  const [showUpload, setShowUpload] = useState(false);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  // VPN Gate live directory
  const [vgServers, setVgServers] = useState<VpnGateCandidate[]>([]);
  const [vgSource, setVgSource] = useState('');
  const [vgLoading, setVgLoading] = useState(false);
  const [vgSearch, setVgSearch] = useState('');
  const [publishingAll, setPublishingAll] = useState(false);

  const standaloneUrl = useMemo(() => window.location.href, []);
  const isEmbedded = useMemo(() => window.self !== window.top, []);
  const isAdminUser = user?.email === ADMIN_EMAIL && user?.emailVerified;

  const notify = (msg: string, isError = false) => {
    setToastIsError(isError);
    setToast(msg);
    setTimeout(() => setToast((prev) => (prev === msg ? null : prev)), isError ? 5200 : 3200);
  };

  useEffect(() => {
    completeRedirectSignIn().catch((err) => {
      setAuthError(err?.message || 'Sign-in redirect failed.');
    });
    const unsub = onAuthStateChanged(auth, (u) => {
      setUser(u);
      setAuthReady(true);
    });
    return () => unsub();
  }, []);

  // Gate all Firestore listeners inside authenticated admin session
  useEffect(() => {
    if (!user || user.email !== ADMIN_EMAIL || !user.emailVerified) {
      setServers([]);
      return;
    }
    const unsubConfig = onSnapshot(
      doc(db, 'app_config', 'default'),
      (snap) => {
        if (snap.exists()) {
          const data = snap.data() as Partial<AppConfig>;
          setConfig({ ...EMPTY_CONFIG, ...data });
        }
      },
      (err) => notify(`Config sync error: ${err.message}`, true)
    );

    const unsubServers = onSnapshot(
      collection(db, 'vpn_servers'),
      (snap) => {
        const list = snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<VpnServer, 'id'>) }));
        list.sort((a, b) => (b.createdAt || '').localeCompare(a.createdAt || ''));
        setServers(list);
      },
      (err) => notify(`Servers sync error: ${err.message}`, true)
    );

    return () => {
      unsubConfig();
      unsubServers();
    };
  }, [user]);

  const handleLogin = async () => {
    setAuthError(null);
    try {
      await signInWithGoogle();
    } catch (err: any) {
      const code = err?.code || '';
      if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
        setAuthError('Sign-in popup was closed. Please try again.');
      } else if (code === 'auth/unauthorized-domain') {
        setAuthError('Domain is still propagating in Firebase Auth. Wait ~60s and retry.');
      } else {
        setAuthError(err?.message || 'Sign-in failed.');
      }
    }
  };

  const handleSaveConfig = async (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!user || !isAdminUser) {
      await handleLogin();
      return;
    }
    const policy = config.privacyPolicyUrl.trim();
    if (policy && !/^https?:\/\//i.test(policy)) {
      notify('Privacy Policy URL must start with https:// or http://', true);
      return;
    }
    const email = config.supportEmail.trim();
    if (email && !/^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/.test(email)) {
      notify('Please enter a valid Support Email address.', true);
      return;
    }
    setSavingConfig(true);
    try {
      const payload: AppConfig = {
        ...config,
        privacyPolicyUrl: policy,
        supportEmail: email,
        admobAppId: config.admobAppId.trim(),
        admobBannerId: config.admobBannerId.trim(),
        admobInterstitialId: config.admobInterstitialId.trim(),
        admobRewardedId: config.admobRewardedId.trim(),
        rewardBoostMinutes: Math.max(1, Math.min(240, Number(config.rewardBoostMinutes) || 30)),
        interstitialCooldownSec: Math.max(0, Math.min(3600, Number(config.interstitialCooldownSec) || 60)),
        minVersionCode: Math.max(1, Math.min(10000, Number(config.minVersionCode) || 1)),
        updatedBy: user.uid,
        updatedAt: new Date().toISOString()
      };
      await setDoc(doc(db, 'app_config', 'default'), payload);
      notify('Saved & live! App updates instantly on next open or resume.');
    } catch (err) {
      try {
        handleFirestoreError(err, OperationType.WRITE, 'app_config/default');
      } catch (wrapped: any) {
        notify(`Save failed: ${wrapped?.message || 'Check permissions'}`, true);
      }
    } finally {
      setSavingConfig(false);
    }
  };

  const handleFilePick = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      const text = String(reader.result || '');
      setUploadRaw(text);
      setUploadName(file.name.replace(/\.ovpn$/i, ''));
      setShowUpload(true);
    };
    reader.readAsText(file);
    e.target.value = '';
  };

  const handleSaveCustomServer = async () => {
    if (!user || !isAdminUser) return;
    const meta = parseOvpnMeta(uploadRaw);
    if (!meta) {
      notify("Invalid .ovpn file: missing 'remote <host> <port>' line.");
      return;
    }
    if (uploadRaw.length > 120000) {
      notify('.ovpn file exceeds 120 KB limit.');
      return;
    }
    try {
      await addDoc(collection(db, 'vpn_servers'), {
        name: (uploadName.trim() || meta.host).slice(0, 160),
        countryLong: (uploadCountry.trim() || 'Global').slice(0, 80),
        countryShort: (uploadCode.trim().toUpperCase() || 'GL').slice(0, 8),
        host: meta.host.slice(0, 255),
        ipAddress: '',
        port: meta.port,
        protocol: meta.protocol,
        cipher: meta.cipher.slice(0, 64),
        authDigest: meta.authDigest.slice(0, 32),
        pingMs: 0,
        speedBps: 0,
        source: 'CUSTOM',
        enabled: true,
        ovpnConfig: uploadRaw.trim(),
        ownerId: user.uid,
        createdAt: new Date().toISOString()
      });
      setUploadName('');
      setUploadRaw('');
      setShowUpload(false);
      notify('Custom .ovpn server published to app!');
    } catch (err) {
      try {
        handleFirestoreError(err, OperationType.CREATE, 'vpn_servers');
      } catch {
        notify('Could not save server.');
      }
    }
  };

  const handleFetchVpnGate = async () => {
    if (!user) return;
    setVgLoading(true);
    try {
      const token = await user.getIdToken();
      const res = await fetch('/api/admin/vpngate', {
        headers: { Authorization: `Bearer ${token}` }
      });
      const data = await res.json();
      if (!res.ok) {
        notify(data.error || 'Could not fetch VPN Gate list.');
        return;
      }
      setVgServers(data.servers || []);
      setVgSource(data.source || 'VPN Gate');
      notify(`Loaded ${data.count} servers across ${data.countries || '?'} countries!`);
    } catch (err) {
      notify('Network error fetching VPN Gate list.', true);
    } finally {
      setVgLoading(false);
    }
  };

  const handlePublishBestPerCountry = async () => {
    if (!user || !isAdminUser || vgServers.length === 0) return;
    setPublishingAll(true);
    try {
      const existingIps = new Set(servers.map((s) => s.ipAddress || s.host));
      const seenCountries = new Set<string>();
      const picks: VpnGateCandidate[] = [];
      for (const s of vgServers) {
        if (existingIps.has(s.ipAddress || s.host)) continue;
        if (seenCountries.has(s.countryShort)) continue;
        if (s.ovpnConfig.length > 120000) continue;
        seenCountries.add(s.countryShort);
        picks.push(s);
      }
      if (picks.length === 0) {
        notify('Top server from every loaded country is already published!');
        return;
      }
      for (const s of picks) {
        await addDoc(collection(db, 'vpn_servers'), {
          name: s.name.slice(0, 160),
          countryLong: s.countryLong.slice(0, 80),
          countryShort: s.countryShort.slice(0, 8),
          host: s.host.slice(0, 255),
          ipAddress: s.ipAddress.slice(0, 64),
          port: s.port,
          protocol: s.protocol,
          cipher: s.cipher.slice(0, 64),
          authDigest: s.authDigest.slice(0, 32),
          pingMs: s.pingMs,
          speedBps: s.speedBps,
          source: 'VPNGATE',
          enabled: true,
          ovpnConfig: s.ovpnConfig,
          ownerId: user.uid,
          createdAt: new Date().toISOString()
        });
      }
      notify(`Published ${picks.length} best servers (1 per country)!`);
    } catch (err: any) {
      notify(`Bulk publish failed: ${err?.message || 'Error'}`, true);
    } finally {
      setPublishingAll(false);
    }
  };

  const handlePublishVpnGateServer = async (s: VpnGateCandidate) => {
    if (!user || !isAdminUser) return;
    if (s.ovpnConfig.length > 120000) {
      notify('Config too large to store.');
      return;
    }
    try {
      await addDoc(collection(db, 'vpn_servers'), {
        name: s.name.slice(0, 160),
        countryLong: s.countryLong.slice(0, 80),
        countryShort: s.countryShort.slice(0, 8),
        host: s.host.slice(0, 255),
        ipAddress: s.ipAddress.slice(0, 64),
        port: s.port,
        protocol: s.protocol,
        cipher: s.cipher.slice(0, 64),
        authDigest: s.authDigest.slice(0, 32),
        pingMs: s.pingMs,
        speedBps: s.speedBps,
        source: 'VPNGATE',
        enabled: true,
        ovpnConfig: s.ovpnConfig,
        ownerId: user.uid,
        createdAt: new Date().toISOString()
      });
      notify(`Published ${s.name} to GlassVPN app!`);
    } catch (err) {
      try {
        handleFirestoreError(err, OperationType.CREATE, 'vpn_servers');
      } catch {
        notify('Failed to publish server.');
      }
    }
  };

  const handleToggleServer = async (s: VpnServer) => {
    try {
      await updateDoc(doc(db, 'vpn_servers', s.id), { enabled: !s.enabled });
    } catch (err) {
      try {
        handleFirestoreError(err, OperationType.UPDATE, `vpn_servers/${s.id}`);
      } catch {
        notify('Failed to update server.');
      }
    }
  };

  const handleDeleteServer = async (s: VpnServer) => {
    try {
      await deleteDoc(doc(db, 'vpn_servers', s.id));
      notify(`Deleted ${s.name}`);
    } catch (err) {
      try {
        handleFirestoreError(err, OperationType.DELETE, `vpn_servers/${s.id}`);
      } catch {
        notify('Failed to delete server.');
      }
    }
  };

  const copyText = (key: string, value: string) => {
    navigator.clipboard?.writeText(value);
    setCopiedKey(key);
    setTimeout(() => setCopiedKey(null), 1600);
  };

  const origin = window.location.origin;
  const filteredVg = vgServers.filter((s) => {
    const q = vgSearch.trim().toLowerCase();
    if (!q) return true;
    return (
      s.name.toLowerCase().includes(q) ||
      s.countryLong.toLowerCase().includes(q) ||
      s.ipAddress.includes(q)
    );
  });

  if (!authReady) {
    return (
      <div className="min-h-screen flex items-center justify-center relative">
        <div className="aurora-bg"><div className="aurora-orb orb-1" /><div className="aurora-orb orb-2" /></div>
        <div className="relative z-10 text-sm text-slate-300">Loading GlassVPN Admin…</div>
      </div>
    );
  }

  return (
    <div className="min-h-screen relative text-slate-100">
      <div className="aurora-bg">
        <div className="aurora-orb orb-1" />
        <div className="aurora-orb orb-2" />
        <div className="aurora-orb orb-3" />
      </div>

      {/* Toast */}
      {toast && (
        <div className={`fixed top-5 right-5 z-50 glass-panel rounded-2xl px-4 py-2.5 text-sm font-medium ${toastIsError ? 'text-rose-300 border border-rose-400/40' : 'text-emerald-300'}`}>
          {toast}
        </div>
      )}

      {/* Main Layout */}
      <div className="relative z-10 max-w-6xl mx-auto px-4 sm:px-6 py-6 space-y-6">
        {isAdminUser && config.maintenanceMode && (
          <div className="glass-panel rounded-2xl px-4 py-3 border border-amber-400/40 bg-amber-500/10 flex flex-wrap items-center justify-between gap-2 text-xs text-amber-200">
            <span><strong>Maintenance Mode is ON</strong> — app users will see the maintenance screen until you turn it off in App Settings.</span>
            <button onClick={() => setTab('settings')} className="glass-btn px-3 py-1 rounded-lg text-amber-100 font-semibold">Open Settings</button>
          </div>
        )}
        {/* Header */}
        <header className="glass-panel rounded-3xl p-4 sm:px-6 flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-2xl bg-sky-500/20 border border-sky-400/35 flex items-center justify-center">
              <Shield className="w-6 h-6 text-sky-300" />
            </div>
            <div>
              <h1 className="text-lg font-bold tracking-tight">GlassVPN Admin Console</h1>
              <p className="text-xs text-slate-300/70">Ads · .ovpn Servers · VPN Gate · Privacy Settings</p>
            </div>
          </div>

          <div className="flex items-center gap-3">
            {user ? (
              <>
                <span className="hidden sm:inline text-xs text-slate-300/80">{user.email}</span>
                <button onClick={signOutAdmin} className="glass-btn px-3.5 py-2 rounded-xl text-xs font-medium flex items-center gap-1.5">
                  <LogOut className="w-3.5 h-3.5" /> Sign out
                </button>
              </>
            ) : (
              <button
                onClick={handleLogin}
                className="px-4 py-2 rounded-xl text-xs font-semibold bg-sky-500 hover:bg-sky-400 text-white transition"
              >
                Sign in with Google
              </button>
            )}
          </div>
        </header>

        {/* Sign-in gate */}
        {!user || !isAdminUser ? (
          <div className="glass-panel rounded-3xl p-8 max-w-lg mx-auto text-center space-y-4 mt-10">
            <div className="w-14 h-14 mx-auto rounded-2xl bg-sky-500/15 border border-sky-400/30 flex items-center justify-center">
              <Shield className="w-7 h-7 text-sky-300" />
            </div>
            <h2 className="text-xl font-bold">
              {user && !isAdminUser ? 'Admin Access Required' : 'Sign in to Manage GlassVPN'}
            </h2>
            <p className="text-sm text-slate-300/75 leading-relaxed">
              {user && !isAdminUser
                ? `Signed in as ${user.email}, which is not authorized. Please sign in with ${ADMIN_EMAIL}.`
                : 'Manage AdMob ad units, upload or pull live VPN Gate .ovpn configs, and update your Privacy Policy URL instantly.'}
            </p>
            {authError && (
              <div className="text-xs text-amber-300 bg-amber-500/10 border border-amber-400/25 rounded-xl p-3">
                {authError}
              </div>
            )}
            <div className="flex flex-col sm:flex-row gap-2 justify-center pt-1">
              <button
                onClick={handleLogin}
                className="px-5 py-2.5 rounded-2xl text-sm font-semibold bg-sky-500 hover:bg-sky-400 text-white transition"
              >
                Sign in with Google
              </button>
              {(isEmbedded || authError) && (
                <a
                  href={standaloneUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="glass-btn px-5 py-2.5 rounded-2xl text-sm font-medium text-sky-300"
                >
                  Open in Browser to Sign In
                </a>
              )}
            </div>
          </div>
        ) : (
          <>
            {/* Navigation Tabs */}
            <nav className="glass-panel rounded-2xl p-1.5 flex flex-wrap gap-1 w-fit">
              {(
                [
                  { id: 'overview', label: 'Overview', icon: LayoutDashboard },
                  { id: 'ads', label: 'Ads Control', icon: Megaphone },
                  { id: 'servers', label: '.ovpn & VPN Gate', icon: Globe },
                  { id: 'settings', label: 'App Settings', icon: Settings }
                ] as const
              ).map(({ id, label, icon: Icon }) => (
                <button
                  key={id}
                  onClick={() => setTab(id)}
                  className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-semibold transition ${
                    tab === id
                      ? 'bg-white/15 text-white shadow-sm'
                      : 'text-slate-300/70 hover:text-white'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                  {label}
                </button>
              ))}
            </nav>

            {/* OVERVIEW TAB */}
            {tab === 'overview' && (
              <div className="space-y-5">
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                  <div className="glass-panel rounded-3xl p-5">
                    <div className="text-xs text-slate-300/70">Published .ovpn Servers</div>
                    <div className="text-3xl font-bold mt-1">{servers.length}</div>
                    <div className="text-xs text-emerald-300 mt-1">
                      {servers.filter((s) => s.enabled).length} active in app
                    </div>
                  </div>
                  <div className="glass-panel rounded-3xl p-5">
                    <div className="text-xs text-slate-300/70">Ads Status</div>
                    <div className="text-3xl font-bold mt-1">
                      {config.adsEnabled ? 'ON' : 'OFF'}
                    </div>
                    <div className="text-xs text-sky-300 mt-1">
                      Reward Boost: +{config.rewardBoostMinutes} min
                    </div>
                  </div>
                  <div className="glass-panel rounded-3xl p-5">
                    <div className="text-xs text-slate-300/70">Maintenance Mode</div>
                    <div className="text-3xl font-bold mt-1">
                      {config.maintenanceMode ? 'ACTIVE' : 'LIVE'}
                    </div>
                    <div className="text-xs text-slate-300/70 mt-1">
                      Min App Version Code: {config.minVersionCode}
                    </div>
                  </div>
                </div>

                <div className="glass-panel rounded-3xl p-5 space-y-3">
                  <h2 className="text-sm font-semibold">Live Endpoints for GlassVPN Android App</h2>
                  <p className="text-xs text-slate-300/70">
                    Your Android app reads these URLs automatically to update AdMob IDs, Privacy Policy URL, and published `.ovpn` servers without needing a Play Store release.
                  </p>
                  {[
                    { key: 'cfg', label: 'Remote Config URL', url: `${origin}/api/public/config` },
                    { key: 'srv', label: 'Published Servers URL', url: `${origin}/api/public/servers` }
                  ].map((item) => (
                    <div key={item.key} className="glass-input rounded-2xl px-4 py-3 flex items-center justify-between gap-3">
                      <div className="min-w-0">
                        <div className="text-[11px] text-slate-400">{item.label}</div>
                        <div className="text-xs font-mono truncate text-sky-300">{item.url}</div>
                      </div>
                      <button
                        onClick={() => copyText(item.key, item.url)}
                        className="glass-btn px-3 py-1.5 rounded-xl text-xs flex items-center gap-1.5 shrink-0"
                      >
                        {copiedKey === item.key ? <Check className="w-3.5 h-3.5 text-emerald-300" /> : <Copy className="w-3.5 h-3.5" />}
                        {copiedKey === item.key ? 'Copied' : 'Copy'}
                      </button>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {/* ADS CONTROL TAB */}
            {tab === 'ads' && (
              <form onSubmit={handleSaveConfig} className="glass-panel rounded-3xl p-6 space-y-5">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h2 className="text-lg font-bold">AdMob Ads Control</h2>
                    <p className="text-xs text-slate-300/70">Switch ads on/off or swap Test IDs with your live AdMob IDs.</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => setConfig((c) => ({ ...c, ...TEST_ADMOB }))}
                    className="glass-btn px-3 py-1.5 rounded-xl text-xs font-medium"
                  >
                    Use Google Test IDs
                  </button>
                </div>

                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                  {(
                    [
                      ['adsEnabled', 'All Ads'],
                      ['bannerEnabled', 'Banner'],
                      ['interstitialEnabled', 'Interstitial'],
                      ['rewardedEnabled', 'Rewarded']
                    ] as const
                  ).map(([field, label]) => (
                    <label key={field} className="glass-input rounded-2xl p-3 flex items-center justify-between cursor-pointer text-xs font-medium">
                      <span>{label}</span>
                      <input
                        type="checkbox"
                        checked={config[field]}
                        onChange={(e) => setConfig((c) => ({ ...c, [field]: e.target.checked }))}
                        className="accent-emerald-400 w-4 h-4"
                      />
                    </label>
                  ))}
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                  <Field label="AdMob App ID" value={config.admobAppId} onChange={(v) => setConfig((c) => ({ ...c, admobAppId: v }))} />
                  <Field label="Banner Ad Unit ID" value={config.admobBannerId} onChange={(v) => setConfig((c) => ({ ...c, admobBannerId: v }))} />
                  <Field label="Interstitial Ad Unit ID" value={config.admobInterstitialId} onChange={(v) => setConfig((c) => ({ ...c, admobInterstitialId: v }))} />
                  <Field label="Rewarded Ad Unit ID" value={config.admobRewardedId} onChange={(v) => setConfig((c) => ({ ...c, admobRewardedId: v }))} />
                  <Field
                    label="Rewarded Boost (minutes)"
                    type="number"
                    value={String(config.rewardBoostMinutes)}
                    onChange={(v) => setConfig((c) => ({ ...c, rewardBoostMinutes: Number(v) }))}
                  />
                  <Field
                    label="Interstitial Cooldown (seconds)"
                    type="number"
                    value={String(config.interstitialCooldownSec)}
                    onChange={(v) => setConfig((c) => ({ ...c, interstitialCooldownSec: Number(v) }))}
                  />
                </div>

                <button
                  type="submit"
                  disabled={savingConfig}
                  className="px-6 py-2.5 rounded-2xl text-sm font-semibold bg-emerald-500 hover:bg-emerald-400 text-slate-950 transition"
                >
                  {savingConfig ? 'Saving…' : 'Save & Publish Ad Settings'}
                </button>
              </form>
            )}

            {/* SERVERS & VPN GATE TAB */}
            {tab === 'servers' && (
              <div className="space-y-5">
                {/* Action Bar */}
                <div className="glass-panel rounded-3xl p-5 flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h2 className="text-lg font-bold">.ovpn Server Manager</h2>
                    <p className="text-xs text-slate-300/70">Upload custom .ovpn files or download/publish directly from VPN Gate.</p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <input ref={fileInputRef} type="file" accept=".ovpn,.conf,.txt" className="hidden" onChange={handleFilePick} />
                    <button onClick={() => fileInputRef.current?.click()} className="glass-btn px-3.5 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5">
                      <Upload className="w-4 h-4" /> Upload .ovpn
                    </button>
                    <button onClick={() => setShowUpload((s) => !s)} className="glass-btn px-3.5 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5">
                      <Plus className="w-4 h-4" /> Paste Config
                    </button>
                    <button
                      onClick={handleFetchVpnGate}
                      disabled={vgLoading}
                      className="px-4 py-2 rounded-xl text-xs font-semibold bg-sky-500 hover:bg-sky-400 text-white flex items-center gap-1.5"
                    >
                      <RefreshCw className={`w-4 h-4 ${vgLoading ? 'animate-spin' : ''}`} />
                      Fetch VPN Gate
                    </button>
                  </div>
                </div>

                {/* Upload / Paste Drawer */}
                {showUpload && (
                  <div className="glass-panel rounded-3xl p-5 space-y-3">
                    <h3 className="text-sm font-semibold">Add Custom .ovpn Server</h3>
                    <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
                      <Field label="Display Name" value={uploadName} onChange={setUploadName} />
                      <Field label="Country Name" value={uploadCountry} onChange={setUploadCountry} />
                      <Field label="Country Code (e.g. IN, JP)" value={uploadCode} onChange={setUploadCode} />
                    </div>
                    <textarea
                      rows={6}
                      value={uploadRaw}
                      onChange={(e) => setUploadRaw(e.target.value)}
                      placeholder="Paste full .ovpn file content (remote, proto, <ca>, <cert>, <key>)..."
                      className="glass-input w-full rounded-2xl p-3 text-xs font-mono"
                    />
                    <div className="flex gap-2">
                      <button onClick={handleSaveCustomServer} className="px-5 py-2 rounded-xl text-xs font-semibold bg-emerald-500 text-slate-950">
                        Publish to App
                      </button>
                      <button onClick={() => setShowUpload(false)} className="glass-btn px-4 py-2 rounded-xl text-xs">
                        Cancel
                      </button>
                    </div>
                  </div>
                )}

                {/* Published Servers */}
                <div className="glass-panel rounded-3xl p-5 space-y-3">
                  <h3 className="text-sm font-semibold">Published Servers ({servers.length})</h3>
                  {servers.length === 0 ? (
                    <div className="text-xs text-slate-400 py-4">No servers published yet. Upload a `.ovpn` file or click <strong>Fetch VPN Gate</strong> above.</div>
                  ) : (
                    <div className="space-y-2.5">
                      {servers.map((s) => (
                        <div key={s.id} className="glass-input rounded-2xl p-3.5 flex flex-wrap items-center justify-between gap-3">
                          <div className="flex items-center gap-3 min-w-0">
                            <span className="text-2xl">{countryCodeToFlag(s.countryShort)}</span>
                            <div className="min-w-0">
                              <div className="text-sm font-semibold truncate">{s.name}</div>
                              <div className="text-xs text-slate-400 font-mono truncate">
                                {s.ipAddress || s.host}:{s.port} · {s.protocol} · {s.source}
                              </div>
                            </div>
                          </div>
                          <div className="flex items-center gap-2">
                            <button
                              onClick={() => downloadOvpnFile(s.name, s.ovpnConfig)}
                              className="glass-btn px-2.5 py-1.5 rounded-xl text-xs flex items-center gap-1"
                              title="Download .ovpn"
                            >
                              <Download className="w-3.5 h-3.5" /> .ovpn
                            </button>
                            <button
                              onClick={() => handleToggleServer(s)}
                              className={`px-3 py-1.5 rounded-xl text-xs font-semibold ${
                                s.enabled ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-400/30' : 'bg-slate-600/30 text-slate-300'
                              }`}
                            >
                              {s.enabled ? 'Active' : 'Hidden'}
                            </button>
                            <button
                              onClick={() => handleDeleteServer(s)}
                              className="glass-btn p-1.5 rounded-xl text-rose-300"
                              title="Delete server"
                            >
                              <Trash2 className="w-4 h-4" />
                            </button>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                {/* Live VPN Gate Feed */}
                {vgServers.length > 0 && (
                  <div className="glass-panel rounded-3xl p-5 space-y-3">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <h3 className="text-sm font-semibold">Live {vgSource} ({filteredVg.length})</h3>
                      <div className="flex flex-wrap items-center gap-2 w-full sm:w-auto">
                        <button
                          onClick={handlePublishBestPerCountry}
                          disabled={publishingAll}
                          className="px-3 py-1.5 rounded-xl text-xs font-semibold bg-emerald-500 hover:bg-emerald-400 text-slate-950 transition shrink-0"
                        >
                          {publishingAll ? 'Publishing…' : 'Publish Best / Country'}
                        </button>
                        <div className="relative flex-1 sm:w-56">
                          <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
                          <input
                            value={vgSearch}
                            onChange={(e) => setVgSearch(e.target.value)}
                            placeholder="Filter country or IP…"
                            className="glass-input rounded-xl pl-8 pr-3 py-1.5 text-xs w-full"
                          />
                        </div>
                      </div>
                    </div>
                    <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5 max-h-[460px] overflow-y-auto pr-1">
                      {filteredVg.map((s) => (
                        <div key={s.key} className="glass-input rounded-2xl p-3 flex items-center justify-between gap-2">
                          <div className="flex items-center gap-2.5 min-w-0">
                            <span className="text-xl">{countryCodeToFlag(s.countryShort)}</span>
                            <div className="min-w-0">
                              <div className="text-xs font-semibold truncate">{s.name}</div>
                              <div className="text-[11px] text-slate-400 truncate">
                                {s.pingMs} ms · {(s.speedBps / 1_000_000).toFixed(1)} Mbps · {s.protocol}:{s.port}
                              </div>
                            </div>
                          </div>
                          <div className="flex gap-1.5 shrink-0">
                            <button
                              onClick={() => downloadOvpnFile(s.name, s.ovpnConfig)}
                              className="glass-btn p-1.5 rounded-lg"
                              title="Download .ovpn file"
                            >
                              <Download className="w-3.5 h-3.5" />
                            </button>
                            <button
                              onClick={() => handlePublishVpnGateServer(s)}
                              className="px-2.5 py-1.5 rounded-lg text-[11px] font-semibold bg-sky-500 hover:bg-sky-400 text-white"
                            >
                              Publish
                            </button>
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            )}

            {/* APP SETTINGS TAB */}
            {tab === 'settings' && (
              <form onSubmit={handleSaveConfig} className="glass-panel rounded-3xl p-6 space-y-4">
                <div>
                  <h2 className="text-lg font-bold">App Settings &amp; Privacy Policy</h2>
                  <p className="text-xs text-slate-300/70">Changes reflect immediately inside GlassVPN.</p>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                  <Field label="Privacy Policy URL" value={config.privacyPolicyUrl} onChange={(v) => setConfig((c) => ({ ...c, privacyPolicyUrl: v }))} />
                  <Field label="Support Email" value={config.supportEmail} onChange={(v) => setConfig((c) => ({ ...c, supportEmail: v }))} />
                  <Field
                    label="Minimum App Version Code"
                    type="number"
                    value={String(config.minVersionCode)}
                    onChange={(v) => setConfig((c) => ({ ...c, minVersionCode: Number(v) }))}
                  />
                  <label className="glass-input rounded-2xl p-3 flex items-center justify-between cursor-pointer text-xs font-medium self-end">
                    <span>Maintenance Mode</span>
                    <input
                      type="checkbox"
                      checked={config.maintenanceMode}
                      onChange={(e) => setConfig((c) => ({ ...c, maintenanceMode: e.target.checked }))}
                      className="accent-amber-400 w-4 h-4"
                    />
                  </label>
                </div>

                <div className="space-y-1">
                  <label className="text-xs text-slate-300/80">App Notice Banner (optional)</label>
                  <input
                    value={config.appNotice}
                    onChange={(e) => setConfig((c) => ({ ...c, appNotice: e.target.value }))}
                    placeholder="e.g. New Japan & Korea high-speed servers added!"
                    className="glass-input w-full rounded-2xl px-3.5 py-2.5 text-xs"
                  />
                </div>

                <div className="space-y-1">
                  <label className="text-xs text-slate-300/80">Maintenance Message</label>
                  <textarea
                    rows={3}
                    value={config.maintenanceMessage}
                    onChange={(e) => setConfig((c) => ({ ...c, maintenanceMessage: e.target.value }))}
                    className="glass-input w-full rounded-2xl px-3.5 py-2.5 text-xs"
                  />
                </div>

                <button
                  type="submit"
                  disabled={savingConfig}
                  className="px-6 py-2.5 rounded-2xl text-sm font-semibold bg-emerald-500 hover:bg-emerald-400 text-slate-950 transition"
                >
                  {savingConfig ? 'Saving…' : 'Save App Settings'}
                </button>
              </form>
            )}
          </>
        )}
      </div>
    </div>
  );
}

function Field({
  label,
  value,
  onChange,
  type = 'text'
}: {
  label: string;
  value: string;
  onChange: (v: string) => void;
  type?: string;
}) {
  return (
    <div className="space-y-1">
      <label className="text-xs text-slate-300/80">{label}</label>
      <input
        type={type}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className="glass-input w-full rounded-2xl px-3.5 py-2.5 text-xs"
      />
    </div>
  );
}
