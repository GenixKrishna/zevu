## ZEVU v1.1.0 — Liquid Glass Redesign & Live Music Fix

**Your Screen. Your Island. Your Experience.**
**Made by Krishna**

### What's New
- **Liquid Glass Overlay Redesign**: Layered translucent AMOLED surfaces (#050608 / #11141B / #171D29 / #202738), top specular glass highlight sheen, gradient Violet-to-Cyan edge illumination, restrained breathing glow halo, radial liquid ripple touch feedback, and API 31+ RenderEffect blur-to-sharp transitions.
- **Content-Aware Expanded Layout**: Replaced fixed oversized empty box with tight MeasureSpec.AT_MOST wrapping (up to ~35% screen height ceiling).
- **Live Music Detection Fixed**: Direct Notification.EXTRA_MEDIA_SESSION token extraction alongside MediaSessionManager, notification large-icon artwork fallback, real animated 4-bar hardware EqualizerView, Shuffle/Repeat custom action support, automatic reconnect in MainActivity.onResume(), and new **Media Diagnostics** screen.
- **Device-Aware Clock**: Respects Android system 12-hour / 24-hour clock preference via ClockFormatter.
- **Crisp Vector Iconography**: Replaced Unicode glyphs with dedicated native vector icons throughout the overlay.
- **GitHub Actions CI/CD**: Automated dev artifact workflow (ci-dev-build.yml) and tagged release workflow (elease.yml).
- **Buy Me a Coffee**: Preserved local offline UPI QR support for 9389091301@fam (₹25, ₹50, ₹75, ₹100, and validated Custom Amount).

### APK Details & Verification
- **Package:** com.krishna.zevu
- **Version:** 1.1.0 (ersionCode 2)
- **Min / Target SDK:** Android 10 (API 29) / Android 15 (API 35)
- **ABIs:** rm64-v8a (iQOO Z9 Lite), rmeabi-v7a, x86_64 — **16 KB ELF page-aligned** (zipalign -c -P 16 4 passed)
- **Signing:** Release-signed via APK Signature Scheme v3 (CN=Krishna, OU=ZEVU, O=ZEVU, C=IN, cert SHA-256 14217561bee70825c27ff2d96e24ca207eec7889fe1567efdc0093433175b1e9)
- **SHA-256 (ZEVU.apk):** e075562f58d3b0bb024ec7d341a43ecce7be67a7952bf1f4f9cbf1e5be76a5b9
- **Permissions:** Zero INTERNET, SMS, Contacts, Call Log, or Location permissions.

> Note: Physical device verification was not executed in the build host (no connected ADB device/emulator). Please test live MediaSession playback, motion tuning, and UPI QR scanning on your iQOO Z9 Lite and check **Features → Open Media Diagnostics & Rescan** if needed.
