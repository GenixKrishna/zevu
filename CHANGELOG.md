# Changelog

All notable changes to **ZEVU** will be documented in this file.

## [1.1.0] — Unreleased

### Added
- Automated GitHub Actions CI/CD workflows for dev artifacts and tagged release APKs with SHA-256 checksums.
- Liquid Glass visual redesign with layered translucent glass surfaces, gradient edge illumination, subtle inner highlights, ripple touch feedback, and adaptive blur fallbacks.
- Intelligent content-aware Dynamic Island expanded layout eliminating excess empty space.
- Full `MediaSessionManager` + `NotificationListenerService` live music detection improvements, shuffle/repeat/seek actions, and a dedicated **Media Diagnostics** screen.
- Device-aware 12-hour / 24-hour clock formatting (`DateFormat.is24HourFormat`).
- Dedicated event-specific expanded layouts for Default, Music, Charging, Notifications, Calls, Messages, Timer, Stopwatch, and Downloads.

### Fixed
- Fixed live music playback not appearing when active media is visible in the Android notification shade.
- Fixed oversized empty space inside the expanded Dynamic Island panel.
- Fixed displayed clock ignoring the user's Android 12h/24h time format setting.

## [1.0.0] — 2026-12-30

### Added
- Initial ZEVU release with Kotlin + Jetpack Compose UI, native Android overlay engine, and zero-dependency Rust core (`libzevu_core.so`) with 16 KB ELF page-size alignment.
- 6-tier event priority engine, damped spring physics solver, adaptive FPS diagnostics, and strict UPI URI builder/validator in Rust.
- Buy Me a Coffee creator support sheet with offline ZXing QR code generation (`9389091301@fam`).
- Permissions Centre with iQOO / Funtouch OS background guidance.
