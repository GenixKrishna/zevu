# Changelog

All notable changes to **ZEVU** are documented in this file.

## [3.0.0] — 2026-12-31

### Fixed
- **Notification Message Previews Unblocked**: Changed `hideSensitiveContent` default from `true` to `false` so WhatsApp, Instagram, Snapchat, Telegram, and SMS previews (which Android flags `VISIBILITY_PRIVATE`) are no longer redacted to `"Hidden by ZEVU Privacy Mode"` when unlocked and explicitly authorized. Added multi-message `MessagingStyle` (`EXTRA_MESSAGES`) and `InboxStyle` (`EXTRA_TEXT_LINES`) extraction plus opt-in `hideSenders` toggle.
- **Lockscreen Overlay Visibility**: Added optional, zero-content-reading `ZevuAccessibilityOverlayService` (`TYPE_ACCESSIBILITY_OVERLAY`, `canRetrieveWindowContent="false"`, `canPerformGestures="false"`) so ZEVU floats cleanly above supported lockscreens on Android 10–16 (including iQOO / Funtouch OS) without duplicating the unlocked overlay or interfering with PIN/biometrics.
- **Automatic Media Detection**: Added `AudioManager.AudioPlaybackCallback` as an honest, zero-polling fallback for apps playing audio without exposing a controllable `MediaSession` (never fabricating track metadata), and removed manual rescan UX emphasis.
- **Optical Logo Safe-Zone**: Added balanced safe-zone padding inside `ic_zevu_brand_mark.xml` so the ZEVU geometric mark never clips inside the collapsed pill or launcher.
- **GitHub Release Title Expansion Bug**: Fixed `.github/workflows/release.yml` to use `${{ github.ref_name }}` instead of shell `${GITHUB_REF_NAME}`.

### Added
- **Official Opt-In Call Integration (`ZevuInCallService`)**: Implements Android `InCallService` (active only if the user explicitly grants `RoleManager.ROLE_DIALER`; never silently hijacks dialer or auto-answers) with live call duration chronometer and fallback to authorized call notification actions.
- **Lockscreen & Call Role Cards** inside Permissions Centre.
- **Full Audit Report**: `docs/AUDIT_v3.0.0.md`.

## [2.0.0] — 2026-12-31

### Changed
- **Complete Reference-Driven Dynamic Island UI Redesign**: Replaced the single generic dashboard-style expanded panel with modular, independent UI components under `overlay/islands/`:
  - `IslandDesignTokens` — Shared `#050508` / `#321B75` / `#9164FF` / `#B7A0FF` / `#46DFFF` / `#40E5A0` system.
  - `CollapsedIsland` — Minimal floating pill (ZEVU mark + live seconds clock or micro event indicator; zero dashboard clutter).
  - `MusicIsland` — Priority hero player with deep violet ambient glow, glowing electric purple perimeter border, large `72dp` rounded album artwork with real app badge, animated waveform, SeekBar, and spacious Prev / Play-Pause / Next (+ real Shuffle/Repeat) controls.
  - `EventCapsules` — Uniquely proportioned floating capsules for Timer (blue), Stopwatch (emerald), Incoming/Ongoing Call (green/red), Charging (emerald), Screen Recording (red waveform), File Transfer/Download (cyan), Notifications/Messages (real app icon + sender + attachment preview), System Status/Torch, and compact Contextual Info (Date / Weather / Special Days only when tapped).
  - `MultiEventIsland` — Split dual-pill switcher bar when 2+ events are active simultaneously.
- **Stable WindowManager Bounds**: Eliminated per-frame `updateViewLayout()` resizing during animations; bounds update once on expand and once after collapse settles.
- **Animated Gradient Perimeter Sweep**: Hardware-accelerated rotating `SweepGradient` border illumination (stops cleanly when idle, screen-off, or Battery Saver).
- **Live Capsule Preview Triggers**: Added 1-tap Timer, Charging, Transfer, and Recording live preview buttons inside Home Dashboard.

## [1.2.0] — 2026-12-31

### Added
- **Lockscreen Dynamic Island (`LockscreenMonitor`)**: Detects screen on/off, keyguard lock, and unlock transitions; hides overlay when screen is off, restores cleanly on unlock, and applies 4 Lockscreen Privacy Modes (`Full Preview`, `Sender Only`, `Icon Only`, `Hide Sensitive`).
- **Smart Notification System**: Searchable **All Apps** vs **Selected Apps** mode with real `PackageManager` icons (`AppIconCache`), `MessagingStyle` sender/username detection, safe rounded `EXTRA_PICTURE` attachment previews, notification ranking/grouping, timestamp display, and active-notification scanning on `onListenerConnected()`.
- **Permanent Live Clock with Seconds**: `HH:MM:SS` / `h:mm:ss` respecting Android 12h/24h preference, updating only the clock TextView once per second and pausing completely when screen is off, reacting to timezone/date/time changes.
- **Smart Information Dashboard**: Full weekday/date/month/year card, optional opt-in **Weather** card (Open-Meteo HTTPS with manual city or optional coarse location, cached locally, never invents temperatures), and offline **Indian Festivals & Special Days** card (`SpecialDaysEngine`, 2025–2028 verified dates, hidden on ordinary days).
- **Redesigned Music Player Aesthetics**: Preserved working `MediaSessionMonitor` playback & controls while adding artwork-extracted dominant color glow (`PaletteExtractor`), real music app icon badge, larger rounded artwork, and glass surface layering.
- **Redesigned Brand Identity & Launch Animations**: New geometric **Z-symbol** launcher icon, monochrome status bar icon, brand mark, **First-Launch Onboarding Animation** (~2.5s one-time install intro), and **App Opening Logo Reveal** (~650ms, respects reduced motion).
- **GitHub & Release History** links added inside About screen.

### Fixed
- Fixed initial active media notifications not being scanned when `NotificationListenerService` connects.
- Scoped media fallback metadata per package (`HashMap<String, SessionFallback>`) and cleaned stale events on disconnect/stop/removal.
- Connected `blurIntensity` and `shadowIntensity` preferences directly to overlay rendering.
- Eliminated redundant `WindowManager.updateViewLayout()` relayout calls when bounds are unchanged.
- Connected real Adaptive FPS frame-interval gating inside `Choreographer` and separated Display Hz, Target FPS, and Rendered FPS in Performance Centre.

## [1.1.0] — 2026-12-31

### Added
- Liquid Glass visual redesign, content-aware `AT_MOST` height wrapping, animated 4-bar hardware `EqualizerView`, crisp vector icons.
- `EXTRA_MEDIA_SESSION` token fallback and **Media Diagnostics** screen.
- Device-aware 12h/24h clock format and GitHub Actions CI/CD release automation.

## [1.0.0] — 2026-12-30

### Added
- Initial ZEVU release with Kotlin + Jetpack Compose UI, native Android overlay engine, zero-dependency Rust core (`libzevu_core.so`, 16 KB ELF aligned), Buy Me a Coffee (`9389091301@fam`), and Permissions Centre.
