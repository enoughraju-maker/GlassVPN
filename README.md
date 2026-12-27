# GlassVPN (Android · v1.2.0)

Modern **Liquid Glass** VPN app for Android with a **built-in native VPN engine** (`:vpnLib`, based on `ics-openvpn` v0.7.69 — **no external companion app required**), multi-country live VPN Gate server sync, Google AdMob + Rewarded Boost, UMP Consent, and live Cloud Run Admin Panel control.

## Highlights in v1.2.0
- **Built-in Encrypted Tunnel (`:vpnLib`)**: Connects directly inside GlassVPN with real handshake status, real download/upload Mbps, and real byte counters (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
- **Multi-Country Server Coverage**: 46 live servers across **9 countries** preloaded (`assets/vpngate_seed.csv`) plus dual-feed live sync (`vpngate.net/api/iphone/` + HTTPS mirror) with round-robin country balancing so smaller countries are always visible alongside JP/KR.
- **Clean Consumer UI**: Frosted glass theme (Dark & Light Glass), animated splash screen, clean Settings screen (Auto-Reconnect, IPv6 Leak Protection, DNS `1.1.1.1` / `9.9.9.9` / `Auto`, Always-On VPN shortcut, Privacy Policy, Ad Privacy Preferences).
- **Live Admin Panel**: Cloud Run + Firestore backend (`admin-panel/`) manages ads toggles/IDs, app notices, Privacy Policy URL, and featured servers remotely.
- **Verified Release Build**: Both `testDebugUnitTest assembleDebug` and R8-minified `assembleRelease` pass cleanly.

## Downloads
- **Latest Installable APK (`v1.2.0`):** `releases/GlassVPN-v1.2.0-debug.apk`
- **Publish Guide:** [PUBLISH_CHECKLIST.md](PUBLISH_CHECKLIST.md)
- **Privacy Policy Template:** [docs/privacy-policy.html](docs/privacy-policy.html)

## Admin Panel Note
`admin-panel/` contains the source code for the Cloud Run Admin Panel. `firebase-applet-config.json` is intentionally excluded from this public repository.

## License
The embedded `:vpnLib` module (`vpnLib/`) is licensed under **GPLv3** (derived from `ics-openvpn` v0.7.69, preserving `vpnLib/LICENSE` and `vpnLib/doc/ICS-OPENVPN-LICENSE.txt`).
