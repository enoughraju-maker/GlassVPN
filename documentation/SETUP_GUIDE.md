# GlassVPN v1.2.4 — Complete Buyer Setup Guide

Thank you for purchasing **GlassVPN** — a modern Liquid Glass Android VPN client with a built-in encrypted tunnel engine (`:vpnLib`), Private Incognito Browser, Google AdMob + Rewarded Boost + UMP consent, and a live Web Admin Panel with real-time Server-Sent Events (SSE) sync.

---

## 1. What's Included
- `app/` — Kotlin + Jetpack Compose Android client (`minSdk 26`, `compileSdk/targetSdk 35`, 16 KB aligned 64-bit native libs)
- `vpnLib/` — Embedded GPLv3 OpenVPN engine module (`ics-openvpn` v0.7.69 derivative, prebuilt `.so` for all 4 ABIs)
- `admin-panel/` — React + Vite + Express + Firebase Admin web console with real-time SSE (`/api/public/stream`)
- `docs/` — Ready-to-host Privacy Policy template & `app-ads.txt`
- `PLAY_STORE_KIT.md` — Copy-paste Store Listing, Data Safety & VPNService declaration answers
- `documentation/index.html` — Offline interactive HTML documentation

---

## 2. Requirements
- **Android Studio** Ladybug (2024.2+) or newer
- **JDK 17** (bundled with Android Studio)
- **Node.js 22+** (for Admin Panel)
- **Firebase project** with Google Sign-In Auth + Firestore Database
- **Google AdMob account** (optional; test IDs work out of the box)

---

## 3. Run the Android App
1. Open `GlassVPN/` in Android Studio and wait for Gradle Sync.
2. Run on any Android 8.0+ device/emulator (or build via `./gradlew testDebugUnitTest assembleDebug`).

---

## 4. Reskin & Branding
- **App Name & Notification Title:** Edit `app/src/main/res/values/strings.xml`, plus brand labels in `HomeScreen.kt`, `SplashScreen.kt`, and `SettingsScreen.kt`.
- **Package ID:** Update `applicationId` in `app/build.gradle.kts` (`com.yourcompany.yourvpn`).
- **Launcher Icon:** Android Studio → right-click `app/src/main/res` → *New → Image Asset*.
- **Glass Colors:** Edit `DarkGlassPalette` & `LightGlassPalette` in `app/src/main/java/com/glassvpn/ovpn/ui/theme/GlassTheme.kt`.
- **Support Email & Privacy URL:** Update defaults in `app/build.gradle.kts`, `GlassVpnViewModel.kt`, `MainActivity.kt`, and `docs/privacy-policy.html`.
- **Private Browser Shortcuts:** Edit `QUICK_SITES` in `app/src/main/java/com/glassvpn/ovpn/ui/screens/PrivateBrowserScreen.kt`.

---

## 5. AdMob & UMP Consent
Create/update `local.properties` (never commit secrets):
```properties
ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
ADMOB_BANNER_ID=ca-app-pub-XXXXXXXXXXXXXXXX/1111111111
ADMOB_INTERSTITIAL_ID=ca-app-pub-XXXXXXXXXXXXXXXX/2222222222
ADMOB_REWARDED_ID=ca-app-pub-XXXXXXXXXXXXXXXX/3333333333
PRIVACY_POLICY_URL=https://yourdomain.com/privacy-policy.html
ADMIN_API_BASE_URL=https://your-admin-panel-url.run.app
```
Also update `docs/app-ads.txt` with your publisher ID (`pub-XXXXXXXXXXXXXXXX`).

---

## 6. Deploy the Live Admin Panel
1. Create a Firebase project, enable **Google Sign-In**, and create a Firestore database (`glassvpn-admin-db`).
2. Replace `ADMIN_EMAIL` in:
   - `admin-panel/server.js`
   - `admin-panel/src/firebase.ts`
   - `admin-panel/firestore.rules`
3. Deploy `admin-panel/firestore.rules`.
4. Add your Firebase Web App config to `admin-panel/firebase-applet-config.json`.
5. Run:
   ```bash
   cd admin-panel
   npm install
   npm run build
   npm start
   ```
6. Deploy to Cloud Run (or any Node 22 host with Firestore permissions), add the deployed domain to Firebase **Authorized Domains**, and set `ADMIN_API_BASE_URL` in `local.properties`.

---

## 7. Build Signed Release `.aab` (Google Play)
1. In Android Studio, upgrade Gradle Wrapper to `8.11.1+`, AGP to `8.9.1+`, and bump `compileSdk = 36`, `targetSdk = 36` in `app/build.gradle.kts` (`compileSdk 36` in `vpnLib/build.gradle`).
2. Configure your private upload keystore in `local.properties` (never commit `.jks` files):
   ```properties
   RELEASE_STORE_FILE=/absolute/path/to/upload.jks
   RELEASE_STORE_PASSWORD=YOUR_PASSWORD
   RELEASE_KEY_ALIAS=YOUR_ALIAS
   RELEASE_KEY_PASSWORD=YOUR_PASSWORD
   ```
3. Run `./gradlew bundleRelease` (or use *Build → Generate Signed App Bundle / APK*).
4. Follow `PLAY_STORE_KIT.md` for Store Listing, Data Safety, and VPNService declarations.

---

## 8. Real-Time API Reference
- `GET /api/public/config` — Public app configuration
- `GET /api/public/servers` — Published enabled servers
- `GET /api/public/stream` — Live Server-Sent Events stream (`config` & `servers`)
- `GET /api/admin/vpngate` — Admin-only live VPN Gate feed merger (round-robin country balanced)
- `GET /api/health` — Health check

---

## 9. GPLv3 Open-Source Notice
The embedded `:vpnLib` module is derived from `ics-openvpn` v0.7.69 and licensed under **GPLv3**. Preserve `vpnLib/LICENSE` and `vpnLib/doc/ICS-OPENVPN-LICENSE.txt`, and make the corresponding source available to recipients of compiled builds as required by GPLv3.
