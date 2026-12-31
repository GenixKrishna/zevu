## ZEVU v2.0.0 — Complete Dynamic Island UI Redesign

**Your Screen. Your Island. Your Experience.**
**Made by Krishna**

### What's New
- **Independent Modular Island Architecture** (\overlay/islands/\):
  - \CollapsedIsland\: Ultra-minimal floating pill with ZEVU mark + live seconds clock or compact active event micro-indicator.
  - \MusicIsland\: Deep violet \#050508 → #321B75\ hero player with large \72dp\ rounded album artwork + real music app badge, animated waveform/equalizer, electric purple glowing perimeter border, SeekBar, and spacious Prev / Play-Pause / Next (+ real Shuffle/Repeat) controls.
  - \EventCapsules\: Distinctly proportioned floating capsules for Timer (blue), Stopwatch (emerald), Incoming/Ongoing Call (green/red), Charging (emerald), Screen Recording (red waveform), File Transfer/Download (cyan), Notifications/Messages (real app icon + sender + attachment preview), System Status/Torch, and compact Contextual Info (Date / Weather / Special Days only when tapped).
  - \MultiEventIsland\: Split dual-pill switcher bar when 2+ live events run simultaneously.
- **Stable WindowManager Bounds**: Resizes host overlay window once on expand and once after collapse settles (no per-frame \updateViewLayout()\ thrashing).
- **Animated Gradient Perimeter Sweep**: Rotating \SweepGradient\ border illumination synced with Adaptive FPS (stops cleanly when idle/screen-off/Battery Saver).
- **Live Preview Triggers**: Added 1-tap Timer, Charging, Transfer, and Recording preview buttons in Home Dashboard.
- **Removed Generic Quick-Settings Dashboard** as the default expanded interface.

### APK Details & Verification
- **Package:** \com.krishna.zevu\
- **Version:** \2.0.0\ (\ersionCode 4\)
- **Min / Target SDK:** Android 10 (API 29) / Android 15 (API 35)
- **ABIs:** \rm64-v8a\ (iQOO Z9 Lite), \rmeabi-v7a\, \x86_64\ — **16 KB ELF page-aligned** (\zipalign -c -P 16 4\ passed)
- **Signing:** Same release keystore as v1.0.0–v1.2.0 (APK Signature Scheme v3, \CN=Krishna, OU=ZEVU, O=ZEVU, C=IN\, cert SHA-256 \14217561bee70825c27ff2d96e24ca207eec7889fe1567efdc0093433175b1e9\)
- **SHA-256 (\ZEVU.apk\):** \$hash\

> Visual Screenshot Note: No reference image files were attached to the redesign request and no physical Android device or emulator was attached in this host environment (\db devices\ empty), so layouts were engineered directly from the written specifications and require on-device screenshot verification on your iQOO Z9 Lite.
