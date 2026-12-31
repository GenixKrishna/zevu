## ZEVU v1.2.0 — Ultimate Professional Upgrade

**Your Screen. Your Island. Your Experience.**
**Made by Krishna**

### What's New
- **Lockscreen Dynamic Island**: Dedicated \LockscreenMonitor\ detecting screen on/off, keyguard lock, and unlock; hides when screen is off, restores seamlessly on unlock, with 4 Lockscreen Privacy Modes (\Full Preview\, \Sender Only\, \Icon Only\, \Hide Sensitive\).
- **Smart Notification System**: Searchable **All Apps** vs **Selected Apps** mode with real installed app icons (\AppIconCache\), \MessagingStyle\ sender/username extraction, safe rounded \EXTRA_PICTURE\ attachment previews, active-notification scanning on connect, and loop-free filtering.
- **Permanent Live Clock with Seconds**: \HH:MM:SS\ / \h:mm:ss\ honoring system 12h/24h preference, updating only the clock TextView once per second and pausing when screen is off.
- **Smart Information Dashboard**: Full weekday/date/month/year card, optional opt-in **Weather** (Open-Meteo HTTPS with manual city or optional coarse location, cached locally), and offline **Indian Festivals & Special Days** (\SpecialDaysEngine\, 2025–2028 verified dates, hidden on ordinary days).
- **Redesigned Music Player**: Preserved working \MediaSessionMonitor\ playback/controls, added artwork-extracted dominant color glow (\PaletteExtractor\), real app icon badge, and session-scoped fallback cleanup.
- **Redesigned ZEVU Brand Identity & Launch Animations**: New geometric Z-symbol launcher icon, monochrome status bar icon, one-time **First-Launch Onboarding Animation** (~2.5s), and fast **App Opening Logo Reveal** (~650ms, respects reduced motion).
- **Performance & Studio Fixes**: Connected \lurIntensity\ and \shadowIntensity\, suppressed redundant \WindowManager\ relayouts, implemented real Adaptive FPS frame-interval gating, and separated Display Hz / Target FPS / Rendered FPS.
- **Buy Me a Coffee & About**: Preserved \9389091301@fam\ UPI QR support plus GitHub repo, release history, and privacy notices.

### APK Details & Verification
- **Package:** \com.krishna.zevu\
- **Version:** \1.2.0\ (\ersionCode 3\)
- **Min / Target SDK:** Android 10 (API 29) / Android 15 (API 35)
- **ABIs:** \rm64-v8a\ (iQOO Z9 Lite), \rmeabi-v7a\, \x86_64\ — **16 KB ELF page-aligned** (\zipalign -c -P 16 4\ passed)
- **Signing:** Release-signed via APK Signature Scheme v3 (\CN=Krishna, OU=ZEVU, O=ZEVU, C=IN\, cert SHA-256 \14217561bee70825c27ff2d96e24ca207eec7889fe1567efdc0093433175b1e9\)
- **SHA-256 (\ZEVU.apk\):** \$hash\
- **Privacy Note:** \INTERNET\ and \ACCESS_COARSE_LOCATION\ are used solely for opt-in Weather when explicitly enabled by the user. Zero tracking, analytics, SMS, Contacts, or Call Log permissions.

> Physical device testing was not executed in this build environment (no connected ADB device/emulator). Please verify Lockscreen behavior, Weather, Festivals, live MediaSession, and UPI QR scanning on your iQOO Z9 Lite.
