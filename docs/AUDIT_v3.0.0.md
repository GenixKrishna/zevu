# ZEVU v3.0.0 — Complete System Audit & Repair Plan

**Audited Baseline:** `com.krishna.zevu` v2.0.0 (`versionCode 4`, commit `873688a`)

## Root Causes Discovered Independently

### 1. CRITICAL — Notification Message Previews Redacted by Default
- **File:** `Models.kt:184` & `ZevuNotificationListener.kt:185`
- **Root Cause:** `hideSensitiveContent` defaulted to `true`. Android messaging apps (WhatsApp, Instagram, Snapchat, Telegram, SMS) mark notifications `Notification.VISIBILITY_PRIVATE`, causing ZEVU to replace real exposed message previews with `"Hidden by ZEVU Privacy Mode"` even when unlocked and explicitly authorized.
- **Repair:** Change default `hideSensitiveContent` to `false` (explicit user opt-in), add granular `NotificationPreviewPolicy` (`FULL`, `HIDE_PREVIEWS`, `HIDE_SENDERS`, `HIDE_SENSITIVE`, `UNLOCKED_ONLY`), extract `InboxStyle` (`EXTRA_TEXT_LINES`) + multiple `MessagingStyle` messages (`EXTRA_MESSAGES`), and never redact authorized content unless user-enabled or restricted on the lockscreen.

### 2. CRITICAL — Overlay Hidden Behind Keyguard on Lockscreen
- **File:** `IslandOverlayService.kt:238`
- **Root Cause:** Standard `TYPE_APPLICATION_OVERLAY` windows are suppressed behind the Keyguard by Android's `WindowManagerService` on Android 10–16 (including iQOO / Funtouch OS).
- **Repair:** Add a minimal, zero-content-reading, opt-in **`ZevuAccessibilityOverlayService`** using `TYPE_ACCESSIBILITY_OVERLAY` strictly for displaying ZEVU on supported lockscreen states when the user enables it (`canRetrieveWindowContent="false"`, zero screen scraping or gesture interception). Coordinate with `IslandOverlayService` so only ONE overlay surface is visible at any instant (zero duplicates!).

### 3. CRITICAL — Manual Media Scan Emphasis & Missing Non-Session Audio Fallback
- **File:** `MediaDiagnosticsScreen.kt`, `MediaSessionMonitor.kt`
- **Root Cause:** UI offered a manual "Rescan" button and lacked `AudioManager.AudioPlaybackCallback` fallback for apps playing audio without exposing a controllable `MediaSession`.
- **Repair:** Make media detection 100% event-driven (remove manual rescan UX emphasis), add `AudioPlaybackCallback` for limited honest `"Audio Playing"` indicators when no `MediaSession` metadata exists (never fabricating track info!).

### 4. Call Integration Gap
- **Root Cause:** No official `InCallService` or `RoleManager.ROLE_DIALER` status UI existed.
- **Repair:** Add `ZevuInCallService` (strictly opt-in via Android Default Dialer role; zero silent takeover, zero auto-answer!) + real call-state chronometer + Call Settings screen in ZEVU Studio.

### 5. Logo Optical Safe-Zone & GitHub Release Title Bug
- **File:** `ic_zevu_brand_mark.xml`, `.github/workflows/release.yml`
- **Root Cause:** `ic_zevu_brand_mark.xml` bars reached close to the viewport edges (`7..41` of `48`), risking optical tightness/clipping at small collapsed pill sizes. Additionally, `release.yml` used shell `${GITHUB_REF_NAME}` instead of GitHub Actions `${{ github.ref_name }}` in the release title.
- **Repair:** Add generous safe-zone padding inside `ic_zevu_brand_mark.xml` and `ic_launcher_foreground.xml`, and fix `release.yml` to use `${{ github.ref_name }}`.
