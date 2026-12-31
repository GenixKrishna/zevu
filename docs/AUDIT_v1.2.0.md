# ZEVU v1.2.0 — Phase 1 Baseline Audit Report

**Audited Baseline:** `com.krishna.zevu` v1.1.0 (`versionCode 2`, commit `08a5628`)

## 1. Existing Working Functionality (Preserved)
- Native Rust core (`libzevu_core.so`, 16 KB ELF aligned for `arm64-v8a`, `armeabi-v7a`, `x86_64`) via zero-dependency JNI bridge (`RustBridge.kt`).
- Floating `WindowManager` overlay (`IslandOverlayService.kt` + `IslandWindowView.kt`).
- **Music Player (`MediaSessionMonitor.kt`)**: Real `MediaSessionManager` + `EXTRA_MEDIA_SESSION` token detection, metadata, artwork, Play/Pause/Prev/Next/Seek, Shuffle/Repeat custom actions, and Media Diagnostics screen. **Preserved intact — only lifecycle cleanup, initial active-notification scan, session-scoped fallback, and visual redesign added.**
- Charging & battery monitoring, Torch/Wi-Fi/BT/Timer/Stopwatch/Settings quick actions.
- Customization Studio, Permissions Centre (iQOO/Funtouch OS helpers), Performance Centre, Privacy Centre.
- Buy Me a Coffee (`9389091301@fam`, ₹25/₹50/₹75/₹100/Custom, offline ZXing QR).
- GitHub Actions CI (`ci-dev-build.yml`) and Release (`release.yml`) workflows.

## 2. Broken / Incomplete Issues Found & Addressed in v1.2.0
1. **No initial active notification/media scan on listener connect:** `ZevuNotificationListener.onListenerConnected()` didn't scan `activeNotifications`, so music or notifications already present before enabling/reconnecting ZEVU were missed. → **Fixed via `scanActiveNotifications()`.**
2. **Global media fallback metadata:** `fallbackTitle`, `fallbackArtist`, `fallbackArtwork` were single global fields rather than keyed by session/package, risking stale text/art when switching players. → **Fixed via `HashMap<String, SessionFallback>`.**
3. **Stale media cleanup on stop/remove:** Removing a media notification or losing a session could leave stale state in `EventHub`. → **Fixed with package-tracked cleanup on removal/stop/disconnect.**
4. **Unused customization preferences:** `blurIntensity` wasn't applied independently to glass alpha/blur transition strength, and `shadowIntensity` was never drawn! → **Connected `shadowIntensity`, `blurIntensity`, `transparency`, `borderThicknessDp`, `glowIntensity`, `animationSpeed`, `springIntensity`, `cornerRadiusDp`, and `expandedHeightRatio` directly in `IslandWindowView`.**
5. **Unnecessary `WindowManager.updateViewLayout()` calls:** Every spring tick called `onBoundsChanged()` even when integer dimensions hadn't changed or during pure alpha/ripple animation. → **Gated strictly to actual size/position delta.**
6. **Adaptive FPS not pacing frames:** `AdaptiveFpsEngine` calculated `targetRefreshRateHz()` but `IslandWindowView.frameCallback` ran on every vsync regardless of Balanced/Battery Saver/Custom FPS cap. → **Added actual frame-interval gating and separated Display Hz, Target FPS, and Actual Rendered FPS diagnostics.**
7. **No Lockscreen mode or lockscreen privacy controls:** Overlay didn't track `ACTION_SCREEN_ON/OFF/USER_PRESENT` or `KeyguardManager`. → **Added `LockscreenMonitor` + 4 privacy levels (`Full`, `Sender Only`, `Icon Only`, `Hide Sensitive`).**
8. **Clock lacked live seconds & screen-off pause:** Collapsed pill showed `HH:mm` without seconds and didn't tick live. → **Added lifecycle-aware 1-second clock ticker paused while screen is off, honoring 12h/24h, timezone, and date changes.**
9. **Missing app icons, sender extraction & attachment previews on notification cards:** Notifications didn't extract real `PackageManager` icons, `MessagingStyle` sender identities, `EXTRA_PICTURE` image thumbnails, or support searchable All-Apps / Selected-Apps picker with icons. → **Implemented `AppIconCache`, rich notification extraction, and upgraded Notification Manager UI.**
10. **Missing Weather, Special Days/Indian Festivals, Brand Logo redesign, First-Launch Onboarding Animation, and App Opening Logo Reveal:** → **All implemented in v1.2.0.**

## 3. Privacy Note on Optional Weather Feature
Previously `AndroidManifest.xml` declared no `INTERNET` permission. In v1.2.0, `INTERNET` is added **solely for opt-in Open-Meteo weather fetching** (disabled until user enables Weather or selects a city). Zero analytics, tracking, or personal uploads exist.
