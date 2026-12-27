# GlassVPN v1.2.0 — Publish Checklist

What is **already built & verified** in this repo:
- **Built-in VPN engine (`:vpnLib`)** based on `ics-openvpn` v0.7.69 (`hoang-rio/vpnLib`, GPLv3) — **no external companion app required**. All 4 ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) are bundled with `useLegacyPackaging = true`.
- **Multi-country VPN Gate integration**: 46 real live servers across **9 countries** (`JP`, `KR`, `TH`, `US`, `MM`, `RO`, `SA`, `IT`, `VN`) preloaded in `app/src/main/assets/vpngate_seed.csv`, plus live dual-feed sync (`vpngate.net/api/iphone/` + HTTPS mirror) with round-robin country balancing.
- **Clean, Play-Store-ready UI**: Minimal/zero `.ovpn` or `OpenVPN` text clutter, clean Settings screen (no dev/test demo buttons), real live speed/MB telemetry from the embedded tunnel engine, Google UMP consent SDK, and live Admin Panel remote config.
- **Verified builds**: `gradle testDebugUnitTest assembleDebug --no-daemon` AND `gradle assembleRelease --no-daemon` (with R8 minification, resource shrinking, and `lintVitalRelease`) both passed.

---

## Final 4 Steps Before Uploading to Google Play Store

### 1. Enable Live Privacy Policy URL
1. Go to GitHub repo **Settings → Pages**.
2. Set **Branch: `main`**, **Folder: `/docs`**, and Save.
3. Verify your URL works: `https://enoughraju-maker.github.io/GlassVPN/privacy-policy.html`.
4. Save that URL in your live **Admin Panel → App Settings**.

### 2. Switch to Real AdMob IDs (when approved)
1. Update **Admin Panel → Ads Control** with your real Banner, Interstitial, and Rewarded ad unit IDs.
2. Add your real `ADMOB_APP_ID` (and fallback IDs) to `local.properties` (never commit secrets):
   ```properties
   ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
   ADMOB_BANNER_ID=ca-app-pub-XXXXXXXXXXXXXXXX/1111111111
   ADMOB_INTERSTITIAL_ID=ca-app-pub-XXXXXXXXXXXXXXXX/2222222222
   ADMOB_REWARDED_ID=ca-app-pub-XXXXXXXXXXXXXXXX/3333333333
   ```
3. Update `docs/app-ads.txt` with your real AdMob publisher ID.

### 3. Bump to Target API 36 & Build Signed `.aab` in Android Studio
Current VM toolchain builds cleanly on **API 35** (`Gradle 8.8`, `AGP 8.6.1`). For Google Play uploads:
1. Open `/GlassVPN` in Android Studio and upgrade Gradle wrapper to `8.11.1+` and AGP to `8.9.1+`.
2. Change `compileSdk = 36` and `targetSdk = 36` in `app/build.gradle.kts` (and `compileSdk 36` in `vpnLib/build.gradle`).
3. Add your private upload keystore to `local.properties`:
   ```properties
   RELEASE_STORE_FILE=/absolute/path/to/upload.jks
   RELEASE_STORE_PASSWORD=...
   RELEASE_KEY_ALIAS=...
   RELEASE_KEY_PASSWORD=...
   ```
4. Build via **Build → Generate Signed App Bundle / APK → Android App Bundle (`.aab`)**.

### 4. Google Play Console Declarations & Open-Source Notice
1. Fill out the **VPNService declaration** (explain GlassVPN provides encrypted user-initiated VPN tunneling).
2. Complete the **Data Safety** form (disclose AdMob advertising ID / diagnostics and note VPN traffic is routed through selected servers without logging by the app).
3. Keep this repository public (or ship a source-offer notice) to comply with the **GPLv3 license** of the embedded `:vpnLib` module (`vpnLib/LICENSE` and `vpnLib/doc/ICS-OPENVPN-LICENSE.txt`).
