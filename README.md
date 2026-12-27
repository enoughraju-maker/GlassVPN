# GlassVPN (Android · v1.2.4)

Modern **Liquid Glass** VPN app for Android (`com.glassvpn.app`) with a **built-in native VPN engine** (`:vpnLib`, based on `ics-openvpn` v0.7.69 — **no external companion app required**), **Private Incognito Browser**, multi-country live VPN Gate server sync, **real-time Admin Panel push updates** (Server-Sent Events), Google AdMob + Rewarded Boost, and Google UMP Consent.

## Highlights in v1.2.4
- **Private Browser Tab**: Replaced technical Logs tab with a real, privacy-first in-app browser (DuckDuckGo search, no cookies/cache/saved form data, HTTPS enforcement, Safe Browsing, `Check My IP` shortcut, and 1-tap **Clear** session wipe).
- **Minimal Home Screen**: Removed the top small subtitle and the **Live Traffic** graph, and swapped the Home refresh button for a quick **Light / Dark Glass** toggle (server refresh lives in the **Servers** tab).
- **Play Store Ready Package ID & 16 KB Alignment**: Clean `applicationId = "com.glassvpn.app"` (no `ovpn` suffix) and verified **16 KB ELF alignment** on all 64-bit native binaries (`arm64-v8a` & `x86_64`).
- **Real-Time Live Admin Sync (SSE)**: Saving any change in the live Admin Panel (Ad toggles, AdMob IDs, Maintenance Mode, App Notice, Privacy Policy URL, Support Email, Min Version Code, or published servers) pushes instantly to running apps via `/api/public/stream` (< 1 second, no app restart needed!).
- **Live Maintenance Mode & Update Prompt**: Maintenance Mode shows a frosted glass maintenance overlay with retry; Min Version Code shows a live update banner.
- **Built-in Encrypted Tunnel (`:vpnLib`)**: Connects directly inside GlassVPN with real handshake status, real download/upload Mbps, and real byte counters (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
- **Multi-Country Server Coverage**: 46 live servers across **9 countries** preloaded (`assets/vpngate_seed.csv`) plus dual-feed live sync (`vpngate.net/api/iphone/` + HTTPS mirror) with round-robin country balancing.
- **Clean Consumer UI & Settings**: Dark & Light Glass themes, animated splash screen, clean Settings screen with **Contact Support** (live email from Admin Panel), **Privacy Policy**, **Ad Privacy**, **DNS (`1.1.1.1` / `9.9.9.9` / `Auto`)**, **IPv6 Leak Protection**, and **Always-On VPN**.

## Downloads & Live Links
- **Latest Installable APK (`v1.2.4`):** [releases/GlassVPN-v1.2.4-debug.apk](releases/GlassVPN-v1.2.4-debug.apk)
- **Live Privacy Policy (GitHub Pages):** https://enoughraju-maker.github.io/GlassVPN/privacy-policy.html
- **Play Store Copy-Paste Kit (Data Safety, VPNService, Listing):** [PLAY_STORE_KIT.md](PLAY_STORE_KIT.md)
- **Publish Checklist:** [PUBLISH_CHECKLIST.md](PUBLISH_CHECKLIST.md)

## Admin Panel Note
`admin-panel/` contains the source code for the Cloud Run Admin Panel (with real-time SSE + multi-country VPN Gate fetch + 1-click *Publish Best / Country* + mobile Google Sign-In fallback). `firebase-applet-config.json` is intentionally excluded from this public repository.

## License
The embedded `:vpnLib` module (`vpnLib/`) is licensed under **GPLv3** (derived from `ics-openvpn` v0.7.69, preserving `vpnLib/LICENSE` and `vpnLib/doc/ICS-OPENVPN-LICENSE.txt`).
