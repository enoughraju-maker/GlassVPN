# GlassVPN — iPhone Liquid Glass OpenVPN (.ovpn) App + Live Admin Panel

Modern **Kotlin + Jetpack Compose (Material 3)** Android OpenVPN client powered by **live VPN Gate servers**, manual **`.ovpn` import**, **iPhone Liquid Glass UI + cinematic splash screen**, **Google AdMob + UMP Consent + Rewarded Ad-Free Boost**, and a **live FREE Admin Panel on Google Cloud Run**.

## Live Links
- **Live Admin Panel:** https://glassvpn-admin-214682752216.asia-east1.run.app *(Sign in with authorized admin Google account)*
- **Latest Debug APK (v1.1.0):** `releases/GlassVPN-v1.1.0-debug.apk`
- **Privacy Policy template (GitHub Pages ready):** `docs/privacy-policy.html`
- **AdMob verification template:** `docs/app-ads.txt`
- **Interactive UI Preview:** `preview/index.html`
- **Google Play Release Steps:** [PUBLISH_CHECKLIST.md](PUBLISH_CHECKLIST.md)

## What's New in v1.1.0
- **Live VPN Gate Integration** (`VpnGateParser.kt`, `VpnGateRepository.kt`)
  - Fetches live free OpenVPN (`.ovpn`) servers from `https://www.vpngate.net/api/iphone/`
  - Automatic fallback to hourly HTTPS snapshot mirror + offline local cache
  - Search by country/host/IP, filter chips (`All`, `Fastest`, `Low Ping`, `VPN Gate`, `My .ovpn`), dynamic country chips, and 1-tap **Fastest Server** auto-pick
- **1-Tap Real OpenVPN Handoff** (`IcsOpenVpnBridge.kt`)
  - Exports any VPN Gate or custom `.ovpn` file securely via `FileProvider` directly into **OpenVPN for Android (`de.blinkt.openvpn`)** (with Play Store install shortcut if not installed)
- **Live Admin Panel Sync** (`RemoteConfigClient.kt`)
  - Reads live config from `/api/public/config` (AdMob toggles, live unit IDs, Rewarded boost minutes, Privacy Policy URL, App Notice banner)
  - Reads admin-published `.ovpn` servers from `/api/public/servers`
- **Play Store Readiness**
  - Google **UMP Consent SDK** (`ConsentManager.kt`) for EEA/UK/Switzerland AdMob compliance
  - `local.properties` injection for production AdMob IDs & release keystore signing
  - `isMinifyEnabled = true` + `isShrinkResources = true` for release builds
  - `PUBLISH_CHECKLIST.md`, `docs/privacy-policy.html`, and `docs/app-ads.txt`

## Admin Panel Features (Cloud Run Starter Tier)
- Google Sign-In admin authentication (single verified admin email)
- **Ads Control**: Toggle Banner / Interstitial / Rewarded ON/OFF, swap Test/Live AdMob IDs, set Reward Boost minutes & cooldown
- **`.ovpn` Server Manager**: Upload `.ovpn` files, paste configs, or **fetch live VPN Gate servers** to **download `.ovpn` or publish straight to the Android app**
- **App Settings**: Edit Privacy Policy URL, Support Email, App Notice Banner, Maintenance Mode, and Minimum App Version Code

## Build Locally
```bash
gradle testDebugUnitTest assembleDebug
```
