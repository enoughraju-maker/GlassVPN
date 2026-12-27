# GlassVPN — Zero-Coding Beginner Guide (Build, Publish & Earn)

You do **not** need coding experience to launch this app and earn money with Google AdMob on the Play Store. Follow Steps 1–6 in order!

---

## Step 1: Install Free Tools (~20 min)
1. **Android Studio** (free): Download from `developer.android.com/studio` → click *Next → Next → Finish*.
2. **Unzip `GlassVPN`** onto your Desktop or Documents (don't leave it zipped).
3. Create free accounts on:
   - **Google AdMob** (`admob.google.com`) — puts ads in your app and pays you
   - **Firebase** (`console.firebase.google.com`) — powers your live Admin Panel
   - **Google Play Console** (`play.google.com/console`) — $25 one-time fee to publish apps

---

## Step 2: Open & Test on Your Phone (~10 min)
1. Open **Android Studio** → **Open** → pick the unzipped `GlassVPN` folder.
2. Wait 3–8 minutes for the bottom bar (*Gradle Sync*) to finish with a green checkmark.
3. On your Android phone: *Settings → About Phone → tap Build Number 7 times → Settings → Developer Options → turn ON USB Debugging*.
4. Plug phone in via USB, tap **Allow**, and press the **green Play button ▶** in Android Studio.

---

## Step 3: Change Name, Logo & Colors (~10 min)
- **App Name:** Open `app/src/main/res/values/strings.xml` and replace `GlassVPN` with your name. Then press `Ctrl+Shift+R` (`Cmd+Shift+R` on Mac) and replace `"GlassVPN"` in `HomeScreen.kt`, `SplashScreen.kt`, and `SettingsScreen.kt`.
- **Unique Play Store ID:** Open `app/build.gradle.kts`, change `applicationId = "com.yourname.yourvpn"`, `versionCode = 1`, `versionName = "1.0.0"`, then click **Sync Now**.
- **Logo / Icon:** Prepare a 512×512 PNG logo. Right-click `app/src/main/res` → *New → Image Asset* → pick your PNG → *Next → Finish*.
- **Colors (Optional):** Edit hex colors in `app/src/main/java/com/glassvpn/ovpn/ui/theme/GlassTheme.kt`.
- **Email & Privacy URL:** Replace default email in `GlassVpnViewModel.kt`, `MainActivity.kt`, and `docs/privacy-policy.html`.

---

## Step 4: Connect AdMob & Earn Money (~15 min)
1. In **AdMob → Apps → Add App**, add an Android app and copy its **App ID** (has `~`).
2. Create **3 Ad Units**: **Banner**, **Interstitial**, and **Rewarded** (each ID has `/`).
3. Open `local.properties` in the root folder and add (never share publicly):
   ```properties
   ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
   ADMOB_BANNER_ID=ca-app-pub-XXXXXXXXXXXXXXXX/1111111111
   ADMOB_INTERSTITIAL_ID=ca-app-pub-XXXXXXXXXXXXXXXX/2222222222
   ADMOB_REWARDED_ID=ca-app-pub-XXXXXXXXXXXXXXXX/3333333333
   PRIVACY_POLICY_URL=https://yourdomain.com/privacy-policy.html
   ADMIN_API_BASE_URL=https://your-admin-panel-url.run.app
   ```
4. Update `docs/app-ads.txt` with your publisher ID (`pub-XXXXXXXXXXXXXXXX`).
5. Create a GDPR consent message in AdMob → *Privacy & Messaging*.
6. **Warning:** Never click your own real ads while testing — Google can ban your account!

---

## Step 5: Setup Live Admin Panel (~20 min, Optional)
Your app works even without this, but the Admin Panel lets you toggle ads, swap AdMob IDs, add servers, post notices, or turn on Maintenance Mode live in **< 1 second**:
1. Create a free Firebase project → enable **Google Sign-In** Auth.
2. Create a **Firestore Database** named `glassvpn-admin-db`.
3. Paste `admin-panel/firestore.rules` into Firestore **Rules**, change the email to yours, and click **Publish**.
4. Change `ADMIN_EMAIL` in `admin-panel/server.js` and `admin-panel/src/firebase.ts`.
5. Put your Firebase Web App config into `admin-panel/firebase-applet-config.json`.
6. Build & deploy (`npm install && npm run build && npm start`) on Cloud Run or any Node 22 host, add your domain to Firebase **Authorized Domains**, and paste the URL into `ADMIN_API_BASE_URL`.

---

## Step 6: Publish on Google Play Store (~25 min)
1. **Host Privacy Policy free:** Upload `docs/` (`privacy-policy.html` + `app-ads.txt`) to Netlify Drop or GitHub Pages.
2. **Bump to Target API 36:** Run *Tools → AGP Upgrade Assistant* in Android Studio, then set `compileSdk = 36` and `targetSdk = 36` in `app/build.gradle.kts` (`compileSdk 36` in `vpnLib/build.gradle`).
3. **Create Signed `.aab`:** Click *Build → Generate Signed App Bundle / APK* → *Android App Bundle* → create a new `.jks` keystore → build **release**.
   - **CRITICAL:** Back up your `.jks` file and password in Google Drive! Lose it = no future updates.
4. **Submit on Play Console:** Copy-paste Store Listing, **Data Safety**, and **VPNService Declaration** from `PLAY_STORE_KIT.md`. For new personal accounts, complete 12 testers × 14 days closed testing before Production.

---

## Earning Tips & Quick Rules
- Keep 2–3 fast servers active and Maintenance Mode **OFF** during Play review.
- Keep Interstitial cooldown at 60–120s so users enjoy the app and watch Rewarded Boost ads happily.
- Once AdMob reaches ~$10, verify your PIN; payouts start at $100 straight to your bank.

---

## GPLv3 Open-Source Notice
The embedded `:vpnLib` engine is derived from `ics-openvpn` v0.7.69 (**GPLv3**). You can legally publish, monetize, and sell apps using it as long as `vpnLib/LICENSE` and `vpnLib/doc/ICS-OPENVPN-LICENSE.txt` remain intact and corresponding source code is made available to recipients.
