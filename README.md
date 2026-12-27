# GlassVPN — iPhone Liquid Glass OpenVPN (.ovpn) App

Modern Android VPN client built with **Kotlin + Jetpack Compose (Material 3)** featuring an **iPhone Liquid Glass** UI theme, **premium animated splash screen**, full **`.ovpn` config parser & importer**, and **Google AdMob test ad slots + Rewarded Ad Boost system**.

## Features

- **Cinematic Liquid Glass Splash Screen** (`SplashScreen.kt`)
  - Dual expanding sonar pulse rings
  - Elastic frosted glass shield badge with diagonal specular sheen sweep
  - Animated vector stroke draw (`PathMeasure`) for shield outline & checkmark
  - Letter-spacing reveal & gradient progress bar (plus **Replay Splash** in Settings)
- **iPhone Liquid Glass UI** (`GlassTheme.kt`, `GlassComponents.kt`)
  - Animated multi-orb aurora mesh backdrop shifting smoothly on `Idle` / `Connecting` / `Connected`
  - Frosted translucent glass cards with specular hairline borders & sweeping card sheen
  - Tactile spring-animated connect orb with rotating iridescent gradient ring
  - Floating glass bottom navigation pill with spring-sliding active indicator
  - Dark & Light Glass wallpaper toggle
- **`.ovpn` File Support** (`OvpnParser.kt`, `OvpnProfileStore.kt`)
  - Android SAF file picker (`.ovpn`) + Paste `.ovpn` modal + direct `ACTION_VIEW` support
  - Extracts `remote`, `port`, `proto`, `dev`, `cipher` / `data-ciphers`, `auth`, `auth-user-pass`, `redirect-gateway`
  - Detects embedded `<ca>`, `<cert>`, `<key>`, `<tls-auth>`, `<tls-crypt>` blocks
  - Built-in Config Inspector dialog & private `filesDir` persistence
- **AdMob Test Ads & Rewarded Boost System** (`AdMobManager.kt`, `AdSlots.kt`)
  - Official Google AdMob **Test IDs** pre-configured:
    - App ID: `ca-app-pub-3940256099942544~3347511713`
    - Banner: `ca-app-pub-3940256099942544/6300978111`
    - Interstitial: `ca-app-pub-3940256099942544/1033173712`
    - Rewarded: `ca-app-pub-3940256099942544/5224354917`
  - **Rewarded Boost**: watching a test rewarded ad grants **+30 min Ad-Free Boost** (persisted via `SharedPreferences`) and automatically hides banner ads & disconnect interstitials while active.
  - **Interstitial**: preloaded with 60s cooldown, shown on disconnect (when Boost isn't active) or manually via Settings -> **Test Interstitial**.

## Real OpenVPN Tunnel Integration

This project includes `GlassVpnService` (foreground `VpnService` with `specialUse` FGS type, Android 13+ notification permission, and Disconnect action) and `IcsOpenVpnBridge` (connects via external intent to the open-source **OpenVPN for Android** `de.blinkt.openvpn` app when installed).

> Note: When OpenVPN for Android is not installed or when using sample placeholder profiles, GlassVPN runs in **UI Preview Simulator** mode so you can test the UI, splash, animations, `.ovpn` parser, and AdMob test ads safely.

To embed an OpenVPN engine directly inside a single APK, integrate **OpenVPN3 / ics-openvpn** (GPLv2) or replace `IcsOpenVpnBridge` with your own audited engine.

## Before Publishing to Google Play

1. Replace test AdMob App ID in `app/src/main/AndroidManifest.xml` and test ad unit IDs in `app/src/main/java/com/glassvpn/ovpn/ads/AdMobManager.kt`.
2. Bump Gradle/AGP to `Gradle 8.11.1+` / `AGP 8.9.1+` and set `compileSdk = 36`, `targetSdk = 36` (required by Google Play since August 31, 2026).
3. Add your release signing keystore, privacy policy URL, and complete the Play Console **VPNService declaration** and **AdMob Data Safety** form.

## Build & Test

```bash
gradle testDebugUnitTest assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`
