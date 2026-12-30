# ZEVU v1.0.0 Release Notes

**Release Date:** December 30, 2026  
**Package:** `com.krishna.zevu`  
**Creator:** Made by Krishna

## What's New in 1.0.0

- Initial production release of **ZEVU — Dynamic Island for Android**.
- Native **Rust core engine** (`libzevu_core.so`) integrated via JNI for:
  - 6-tier event priority queuing with deduplication, pinning, expiration & automatic restoration.
  - Analytical damped spring motion solver with sub-stepping stability across 60/72/90/120/144 Hz.
  - Real-time FPS & thermal/battery-saver effect tier advisor.
  - Strict RFC-3986 UPI URI builder and amount validator.
  - Tabular timer/stopwatch formatting.
- Compiled for `arm64-v8a`, `armeabi-v7a`, and `x86_64` with **16 KB page alignment**.
- Hardware-accelerated native overlay with capsule-to-rounded-rectangle morphing, subtle neon border, ambient glow, API 31+ `RenderEffect` blur-to-sharp reveal, and touch gestures.
- Full Material 3 AMOLED Jetpack Compose suite: Home Dashboard, Customization Studio, Feature Manager, Permissions Centre (with iQOO / Funtouch OS guidance), Performance Centre, Privacy Centre, and About.
- **Buy Me a Coffee** creator support sheet with ₹25, ₹50, ₹75, ₹100, and validated Custom Amounts, generating high-resolution offline UPI QR codes for `9389091301@fam`.
- Subtle `"Made by Krishna"` corner credit inside every expanded Dynamic Island window.
