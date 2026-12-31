## ZEVU v3.0.0 — Complete System Audit, Repair & Expansion

**Your Screen. Your Island. Your Experience.**  
**Made by Krishna**

### Critical Root-Cause Bugs Fixed
- **Notification Previews Restored:** Changed `hideSensitiveContent` default from `true` to `false` so WhatsApp, Instagram, Snapchat, Telegram, and SMS notifications (flagged `VISIBILITY_PRIVATE` by Android) display full previews when unlocked and authorized. Added multi-message `MessagingStyle` (`EXTRA_MESSAGES`) & `InboxStyle` (`EXTRA_TEXT_LINES`) extraction plus opt-in **Hide Sender Names**.
- **Lockscreen Dynamic Island Fixed:** Added optional zero-content-reading `ZevuAccessibilityOverlayService` (`TYPE_ACCESSIBILITY_OVERLAY`, `canRetrieveWindowContent="false"`, `canPerformGestures="false"`) so ZEVU renders cleanly above supported lockscreens on Android 10–16 without duplicating the unlocked overlay or interfering with PIN/biometrics.
- **Automatic Media Detection Upgraded:** Added `AudioManager.AudioPlaybackCallback` fallback for apps playing audio without exposing a controllable `MediaSession` (zero polling, never fabricates metadata) and removed manual rescan button emphasis.
- **Official Opt-In Call Integration:** Added `ZevuInCallService` (active ONLY when user explicitly grants `RoleManager.ROLE_DIALER`) with live call chronometer and fallback to authorized call notification actions.
- **Logo Safe-Zone & Release Title Fix:** Added optical safe-zone padding to `ic_zevu_brand_mark.xml` and fixed `.github/workflows/release.yml` to use `${{ github.ref_name }}`.

### Installation & Upgrade
Download `ZEVU.apk` below (same signing certificate as v1.0.0–v2.0.0 for seamless in-place upgrade).  
To show ZEVU on your lockscreen, open **Permissions Centre → Lockscreen Overlay (Optional)**.

### Verification Note
- Unit tests (`7/7` passed), `lintVitalRelease`, `aapt2`, `apksigner` (APK Signature Scheme v3), and `zipalign -c -P 16 4` all passed.
- Physical iQOO Z9 Lite testing & screenshot captures were **not** executed on this build host (no ADB device/emulator attached).
