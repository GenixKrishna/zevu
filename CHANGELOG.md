# Changelog

All notable changes to **ZEVU** are documented in this file.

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
