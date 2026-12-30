# ZEVU Feature Compatibility Matrix

| Feature | Android 10–11 (API 29–30) | Android 12–13 (API 31–33) | Android 14–15 (API 34–35) | Android 16 (API 36+) Notes |
| :--- | :--- | :--- | :--- | :--- |
| Floating Dynamic Island Overlay | Full | Full | Full | `specialUse` FGS compliant |
| Spring Motion & Shape Morphing | Full | Full | Full | Choreographer Hz-adaptive |
| Blur-to-Sharp Content Reveal | Opacity/scale fallback | Full `RenderEffect` blur | Full `RenderEffect` blur | Full `RenderEffect` blur |
| 16 KB ELF Page Alignment | N/A | N/A | Verified | Verified (`max-page-size=16384`) |
| Adaptive Refresh Rate (60–144 Hz) | Full | Full | Full | Full |
| Music Player (`MediaSession`) | Full | Full | Full | Requires Notification Access |
| Charging Status & % | Full | Full | Full | ETA shown only when reliable |
| Notifications & Messages | Full | Full | Full | Respects privacy & blocklist |
| Inline Quick Reply (`RemoteInput`) | Full | Full | Full | Never silently sends |
| Call Notifications & Actions | OEM-dependent | OEM-dependent | OEM-dependent | Only authorized notif actions |
| Timers, Stopwatch, Counter | Full | Full | Full | Zero idle polling |
| System Status & Torch | Full | Full | Full | Opens system settings where restricted |
| Local UPI QR ("Buy Me a Coffee") | Full | Full | Full | Offline ZXing + UPI app intent |
| `POST_NOTIFICATIONS` Prompt | Not needed | Required (API 33) | Required | Runtime requested cleanly |

### Important Limitations

- **Call accept/decline**: Android restricts third-party apps from answering cellular calls directly without being the default Dialer. ZEVU displays incoming/ongoing call actions **only** when authorized `PendingIntent` actions are provided by the device's phone app.
- **Direct system toggles**: Android blocks non-system apps from silently toggling Wi-Fi or Bluetooth; ZEVU opens the official system settings panel cleanly.
- **Measured FPS**: Metrics reflect real `Choreographer` frame deltas collected *only* while the island actively animates. Zero frames are fabricated while idle.
- **Estimated charging time**: Displayed only when Android's `BatteryManager.computeChargeTimeRemaining()` returns a positive value.
