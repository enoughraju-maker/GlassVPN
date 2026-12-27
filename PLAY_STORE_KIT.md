# GlassVPN — Google Play Store Listing & Compliance Kit

Use this copy-paste kit directly inside **Google Play Console** when creating your GlassVPN release.

---

## 1. Store Listing Details
- **App Name:** `GlassVPN: Fast & Private VPN` (28 / 30 chars)
- **Package ID (`applicationId`):** `com.glassvpn.app` (verified clean, no `ovpn` suffix)
- **16 KB Page Size Alignment (64-bit):** **VERIFIED PASS** — `arm64-v8a` & `x86_64` (`libopenvpn.so`, `libovpnexec.so`, `libovpnutil.so`) are all `16384` byte (16 KB) aligned.
- **Short Description:** `One-tap encrypted VPN with global servers, DNS protection & sleek glass design.` (79 / 80 chars)
- **Category:** Tools (or Communication)
- **Privacy Policy URL (live via GitHub Pages):**  
  `https://enoughraju-maker.github.io/GlassVPN/privacy-policy.html`
- **Support Email:** `enoughraju@gmail.com`
- **Website / Source Code (GPLv3 compliance):**  
  `https://github.com/enoughraju-maker/GlassVPN`

### Full Description
> **GlassVPN** combines modern frosted-glass design with fast, one-tap encrypted VPN protection for Android.
>
> **Key Features**
> - **One-Tap Encrypted Connection:** Connect directly inside the app with no extra companion apps required.
> - **Multi-Country Server Locations:** Choose from live, balanced global locations or tap **Fastest Server** for instant auto-selection.
> - **Live Speed & Session Monitor:** Track real-time download/upload throughput and connection duration.
> - **DNS & IPv6 Controls:** Switch between Cloudflare (`1.1.1.1`), Quad9 (`9.9.9.9`), or automatic DNS, plus IPv6 leak protection and Android Always-On VPN shortcut.
> - **Light & Dark Glass Themes:** Switch seamlessly between dark midnight glass and daylight frosted glass.
> - **Optional Ad-Free Boost:** Watch a short rewarded video to enjoy 30 minutes without banner or interstitial ads.
> - **No Account Required:** Open the app, pick a location, and protect your connection immediately.
>
> **Privacy & Transparency**
> GlassVPN uses Android's `VpnService` API solely to route and encrypt your traffic through your selected server. No account or browsing history logs are kept inside the app. Public volunteer locations are sourced from the VPN Gate Academic Experiment Project (University of Tsukuba).

---

## 2. Google Play Console — Data Safety Form Answers
- **Does your app collect or share any of the required user data types?** → **Yes** (due to Google AdMob SDK)
- **Is all user data collected by your app encrypted in transit?** → **Yes** (HTTPS / TLS)
- **Do you provide a way for users to request that their data is deleted?** → **No account / no server-side personal user data stored** (users can reset Advertising ID in Android Settings or update consent in Settings → Ad Privacy Preferences)
- **Data types collected by third-party SDK (Google AdMob):**
  1. **Device or other IDs** (Advertising ID) — Collected & Shared · Purpose: Advertising / Marketing, Analytics, Fraud Prevention
  2. **Approximate location** (derived from IP by AdMob) — Collected & Shared · Purpose: Advertising / Marketing, Fraud Prevention
  3. **App info and performance** (Crash/diagnostics by AdMob) — Collected · Purpose: Analytics, App functionality
  4. **App interactions** (Ad impressions/clicks) — Collected & Shared · Purpose: Advertising / Marketing, Analytics

---

## 3. Google Play Console — VPNService Declaration Form
- **Does your app use `VpnService`?** → **Yes**
- **Core functionality justification:**  
  *"GlassVPN is a consumer VPN utility. Its core user-facing purpose is to establish an encrypted, user-initiated device-level VPN tunnel using Android's `VpnService` API to protect network traffic on public Wi-Fi and mobile networks. GlassVPN does not inspect, modify, or redirect traffic for ad monetization or tracking."*
- **Do you collect or transmit sensitive data from the VPN tunnel?** → **No**
- **Does your app encrypt data from device to VPN tunnel endpoint?** → **Yes**

---

## 4. `app-ads.txt` Setup (AdMob Verification)
1. After AdMob approves your account, open `docs/app-ads.txt` in this repo.
2. Replace `pub-XXXXXXXXXXXXXXXX` with your real AdMob Publisher ID.
3. Commit to `main` — it will automatically publish at `https://enoughraju-maker.github.io/GlassVPN/app-ads.txt` (and add `https://enoughraju-maker.github.io/GlassVPN/` as your developer website inside Play Console!).

---

## 5. Final Release Signing & API 36 (in Android Studio)
1. Open `/GlassVPN` in Android Studio and accept upgrading Gradle to `8.11.1+` & AGP to `8.9.1+`.
2. Update `compileSdk = 36` and `targetSdk = 36` in `app/build.gradle.kts` (`compileSdk 36` in `vpnLib/build.gradle`).
3. Put your real AdMob IDs into `local.properties` (and inside the live Admin Panel → Ads Control).
4. **Build → Generate Signed App Bundle / APK → Android App Bundle (`.aab`)** using your private upload keystore (keep that `.jks` backed up safely — never commit it to GitHub!).
5. Upload the `.aab` to **Play Console → Testing → Internal testing** first, verify real ads + VPN connect, then roll out to **Production**.
