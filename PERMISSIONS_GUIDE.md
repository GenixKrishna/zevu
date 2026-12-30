# ZEVU Permissions Guide

ZEVU follows a strict **least-privilege, zero-tracking, offline-first** permission model. It does **not** request Internet, Contacts, SMS reading, Call Log, Location, or Microphone permissions.

| Permission / Access | Required? | Purpose |
| :--- | :--- | :--- |
| `SYSTEM_ALERT_WINDOW` (Display over other apps) | **Yes** | Draws the floating Dynamic Island overlay above other apps. |
| Notification Listener Access | Recommended | Reads live notifications, messages, calls, downloads, and unlocks Android `MediaSessionManager` playback controls. |
| `POST_NOTIFICATIONS` (Android 13+) | Recommended | Keeps the quiet foreground service status notification visible so Android keeps the overlay responsive. |
| `FOREGROUND_SERVICE` / `SPECIAL_USE` | Automatic | Declares the user-enabled floating overlay service per Android 14/15/16 rules. |
| `RECEIVE_BOOT_COMPLETED` | Automatic | Restores the island after reboot when enabled in Customization Studio. |
| `BLUETOOTH_CONNECT` (`neverForLocation`, API 31+) | Optional | Shows Bluetooth on/off status events on the island. |
| `VIBRATE` | Automatic | Subtle haptic feedback on tap, long-press, and swipe. |
| Ignore Battery Optimization | Recommended | Prevents aggressive background termination. |

## iQOO Z9 Lite / Funtouch OS Setup

1. Open **Permissions Centre** inside ZEVU.
2. Enable **Display over other apps** and **Notification & Media Access**.
3. Open **Background / Autostart Settings** (or App Info → Battery) and select **Unrestricted** background usage.
4. Enable **Autostart** / **Allow background startup**.
5. Optionally lock ZEVU in the Recents switcher to prevent OS cleanup.

## Revoking Permissions

If Overlay or Notification access is revoked at any time, ZEVU gracefully stops the overlay service without crashing and displays clear re-enable guidance inside Permissions Centre.
