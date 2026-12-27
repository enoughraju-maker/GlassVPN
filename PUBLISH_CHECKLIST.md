# Google Play Store Publish Checklist — GlassVPN

Everything below turns this repo from a working debug build into a live **Google Play Store** release.

## 1. AdMob Setup (Live Monetization)
- [ ] Create your app in [Google AdMob](https://admob.google.com/) and get real IDs:
  - App ID (`ca-app-pub-...~...`)
  - Banner Unit ID
  - Interstitial Unit ID
  - Rewarded Unit ID
- [ ] Replace test IDs in `app/build.gradle.kts` (or `local.properties` via `BuildConfig` / `manifestPlaceholders`):
  - `ADMOB_APP_ID`
  - `ADMOB_BANNER_ID`
  - `ADMOB_INTERSTITIAL_ID`
  - `ADMOB_REWARDED_ID`
- [ ] Upload `docs/app-ads.txt` with your real `pub-XXXXXXXXXXXXXXXX` to your developer website root.
- [ ] In AdMob **Privacy & messaging**, create a GDPR/UMP consent message for EEA/UK/Switzerland users (`ConsentManager.kt` already invokes Google UMP SDK automatically on startup).

## 2. Privacy Policy URL (Required)
- [ ] Edit the contact email in `docs/privacy-policy.html`.
- [ ] Enable **GitHub Pages** on `main` -> `/docs` (or host on your own domain) and copy the HTTPS URL into Play Console.

## 3. Target API 36 (Required by Google Play)
Since August 31, 2026, Google Play requires **new apps and updates to target API 36 (Android 16)**.
When opening this project in **Android Studio** (with Build-Tools 36 & Gradle 8.11.1+):
- [ ] Bump `gradle/wrapper/gradle-wrapper.properties` to `gradle-8.11.1-all.zip` (or newer).
- [ ] Bump AGP in `build.gradle.kts` to `8.9.1+`.
- [ ] Bump `compileSdk = 36` and `targetSdk = 36` in `app/build.gradle.kts`.

## 4. OpenVPN Tunnel Engine Choice
- **Current build (zero-bloat, Play-safe):** Fetches live **VPN Gate** `.ovpn` files + supports manual `.ovpn` import, and opens/shares configs in 1 tap with the audited open-source **OpenVPN for Android** (`de.blinkt.openvpn`) app via `FileProvider` (with one-tap Play Store link if not installed).
- **Optional single-APK standalone engine:** If you want tunnels to run *inside* GlassVPN with zero companion app, clone `schwabe/ics-openvpn` (GPLv2) or compile `openvpn3` with Android NDK (16 KB page-size aligned for Android 15+/16) and wire it into `IcsOpenVpnBridge.kt`. Note: GPLv2 requires publishing your modified source code.

## 5. Release Signing & `.aab` Build
```bash
keytool -genkey -v -keystore glassvpn-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias glassvpn
```
Add your keystore path/passwords to `local.properties` (never commit `.jks` or passwords to Git!):
```properties
RELEASE_STORE_FILE=/path/to/glassvpn-release.jks
RELEASE_STORE_PASSWORD=your_store_password
RELEASE_KEY_ALIAS=glassvpn
RELEASE_KEY_PASSWORD=your_key_password
```
Then build the Play Store bundle:
```bash
./gradlew bundleRelease
```
Upload `app/build/outputs/bundle/release/app-release.aab` to Play Console.

## 6. Play Console Declarations
- [ ] **VPNService Declaration**: Explain clearly that GlassVPN is a user-initiated OpenVPN client using VPN Gate volunteer servers & user-imported `.ovpn` files.
- [ ] **Data Safety Form**: Declare Google AdMob Advertising ID / diagnostics collection (no account data, no browsing history collected by GlassVPN).
- [ ] **Content Rating & Store Listing**: Upload icon (`512x512`), feature graphic (`1024x500`), and 4+ phone screenshots.
