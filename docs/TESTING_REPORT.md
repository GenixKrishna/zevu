# ZEVU v1.1.0 Testing Report

**Date:** December 30, 2026  
**Package:** `com.krishna.zevu` · `versionName = 1.1.0` (`versionCode = 2`)  
**Target Device:** iQOO Z9 Lite, 6 GB RAM (Funtouch OS)

## Automated & Build Verification Executed in This Environment

| Check | Status | Details |
| :--- | :--- | :--- |
| Rust Cross-Compile (`arm64-v8a`, `armeabi-v7a`, `x86_64`) | PASSED | Zero-dep `libzevu_core.so`, NDK r27, 16 KB ELF alignment (`0x4000`) |
| Android JUnit Unit Tests (`testDebugUnitTest`) | PASSED | `6/6` passed (`0` failures, `0` errors) |
| Android Lint Vital (`lintVitalRelease`) | PASSED | Zero blocking lint errors |
| Release APK Build (`assembleRelease`) | PASSED | Signed with release keystore (`zevu-release.jks`), verified via `apksigner` |
| 16 KB Zip Alignment (`zipalign -c -P 16 4`) | PASSED | `exit=0` |
| Package Metadata (`aapt2 dump badging`) | PASSED | Confirmed `com.krishna.zevu`, `v1.1.0`, `minSdk 29`, `targetSdk 35`, no `INTERNET` permission |
| SHA-256 Checksum (`SHA256SUMS.txt`) | GENERATED | Included alongside `ZEVU.apk` |

## Hardware / OS Matrix Requiring Physical Device Verification

No physical Android device or emulator was attached in this build environment (`adb devices` and `android emulator list` both returned empty). The following checks **have NOT been physically executed** and should be verified on device after installing `ZEVU.apk`:

- Android 10, 12, 14, 15, 16 runtime overlay & foreground service behavior
- Portrait & landscape orientation morphing on device display
- Real 60Hz / 90Hz / 120Hz frame pacing and thermal throttling on iQOO Z9 Lite
- Live Spotify / YouTube Music session detection via `MediaSessionManager` and `EXTRA_MEDIA_SESSION` fallback (check **Features → Open Media Diagnostics & Rescan**)
- Charging connect/disconnect, notifications, quick reply (`RemoteInput`), and authorized call actions
- External UPI app QR scanning for `9389091301@fam`
- Permission revocation recovery, process recreation, and device reboot restoration

## Host Toolchain Note

- Rust host unit tests (`cargo test --lib`) could not link on this Windows host due to missing Windows 10/11 SDK `.lib` files. They run automatically in GitHub Actions on `ubuntu-latest` inside `.github/workflows/ci-dev-build.yml` and `.github/workflows/release.yml`.
