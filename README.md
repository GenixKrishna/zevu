# ZEVU — Premium Android Dynamic Island Application

**Your Screen. Your Island. Your Experience.**  
**Made by Krishna**

ZEVU is a production-quality, privacy-first, offline-capable Android Dynamic Island application built with **Kotlin**, **Jetpack Compose**, a **native Android floating overlay engine**, and a **lightweight Rust core library (`libzevu_core.so`) connected via JNI**.

---

## Highlights

- **AMOLED-First Design System** — `#050608` deep black, `#11141B` / `#1D2330` glass surfaces, restrained Electric Violet (`#A78BFA`) and Ice Cyan (`#36D9FF`) neon accents, tabular numerals, smooth typography.
- **Native Overlay & Motion Engine** — Hardware-accelerated capsule-to-rounded-rectangle morphing, Choreographer-synchronized spring physics powered by Rust, liquid velocity stretch, API 31+ `RenderEffect` blur-to-sharp transitions, subtle ambient glow, and interruptible retargeting.
- **Adaptive FPS Engine** — Detects active display refresh rates (60/72/90/120/144 Hz), monitors thermal & power-saver status, and records real frame timing (never fabricated FPS) across 4 profiles: **Ultra Smooth**, **Balanced**, **Battery Saver**, **Custom**.
- **Rust Core Library (`rust-core/`)** — Priority event queuing (6 tiers, deduplication, pinning, expiration, restore), analytical damped spring solver, FPS pacing advisor, duration formatting, and strict UPI URI builder/validator compiled with 16 KB ELF page-size alignment for Android 15/16.
- **Complete Event Integrations**
  - Music Player (real `MediaSessionManager` metadata, LRU-cached artwork, seek, play/pause, prev/next, launch app)
  - Charging Island (charger events, %, temperature, reliable charge ETA when reported by Android)
  - Notifications & Messages (app icon, title/body, grouping, inline Quick Reply via `RemoteInput`, actions, privacy masking, local history)
  - Incoming / Ongoing / Missed Calls (authorized call notification actions & return-to-call)
  - Timers, Stopwatch, Downloads, Alarms, Clipboard & Live Counters
  - System Status (volume, Wi-Fi, Bluetooth, DND, battery saver, flashlight toggle)
- **Full Customization Studio** — Position, size, expanded ratio (25–35%), corner radius, transparency, blur, glow, border, 6 built-in themes + custom accent picker, spring physics sliders, gesture toggles, and boot persistence.
- **Buy Me a Coffee (UPI QR)** — Local, offline ZXing QR code generator supporting ₹25, ₹50, ₹75, ₹100, and validated Custom Amounts for `9389091301@fam`. Zero internet permission, zero fake payment success.
- **Creator Credit** — Displays `"Made by Krishna"` subtly in the bottom-right corner of every expanded Dynamic Island window and inside the About screen.

## Requirements

- **Android 10 (API 29)** or newer (targetSdk 35, Android 16 compatible).
- **No root required**.
- **No Internet permission** — 100% offline, local-first.
- Tuned for 6 GB RAM mid-range hardware including **iQOO Z9 Lite (Funtouch OS)**.

## Project Structure

- `rust-core/` — Native Rust core crate (`libzevu_core.so`) + unit tests + Android build script.
- `app/src/main/java/com/krishna/zevu/core/` — JNI `RustBridge`, models, `ZevuPreferences`, `EventHub`.
- `app/src/main/java/com/krishna/zevu/motion/` — `AdaptiveFpsEngine`, `SpringValue`.
- `app/src/main/java/com/krishna/zevu/overlay/` — `IslandOverlayService`, `IslandWindowView`, `IslandPanelBuilders`.
- `app/src/main/java/com/krishna/zevu/integrations/` — MediaSession, NotificationListener, SystemEventMonitor, TimerEngine, BootReceiver.
- `app/src/main/java/com/krishna/zevu/payments/` — `UpiPayment`, local `QrCodeGenerator`.
- `app/src/main/java/com/krishna/zevu/permissions/` — `PermissionManager` (with iQOO / Funtouch OS helpers).
- `app/src/main/java/com/krishna/zevu/ui/` — Material 3 Jetpack Compose screens & theme.

See [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md), [PERMISSIONS_GUIDE.md](PERMISSIONS_GUIDE.md), [FEATURE_COMPATIBILITY_MATRIX.md](FEATURE_COMPATIBILITY_MATRIX.md), and [RELEASE_NOTES.md](RELEASE_NOTES.md) for details.
