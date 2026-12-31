package com.krishna.zevu.core

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap

enum class EventType(val rustCode: Int, val label: String, val accentHex: Long) {
    CALL(0, "Calls", 0xFF35E6A5),
    ALARM_URGENT(1, "Alarms & Urgent", 0xFFFFAD42),
    MEDIA(2, "Music", 0xFFA78BFA),
    NOTIFICATION(3, "Notifications", 0xFF36D9FF),
    MESSAGE(4, "Messages", 0xFF4F8CFF),
    CHARGING(5, "Charging", 0xFF35E6A5),
    TIMER_ACTIVITY(6, "Timers & Live", 0xFFFFAD42),
    SYSTEM_STATUS(7, "System Status", 0xFF36D9FF),
    IDLE(8, "Default", 0xFFA78BFA)
}

enum class PerformanceProfile(val code: Int, val title: String, val description: String) {
    ULTRA_SMOOTH(0, "Ultra Smooth", "Targets active display refresh rate with full spring physics & blur."),
    BALANCED(1, "Balanced", "Adaptive workload with tuned visual effects for smooth daily use."),
    BATTERY_SAVER(2, "Battery Saver", "Disables idle animation & heavy blur to minimize background usage."),
    CUSTOM(3, "Custom", "Define your own animation complexity, preferred FPS cap & effects.")
}

enum class IslandThemePreset(
    val id: String,
    val title: String,
    val bgHex: Long,
    val textHex: Long,
    val accentHex: Long,
    val borderHex: Long
) {
    ORIGINAL_ZEVU("zevu", "ZEVU Original", 0xFF050608, 0xFFF5F7FF, 0xFFA78BFA, 0x55A78BFA),
    AMOLED_BLACK("amoled", "AMOLED Black", 0xFF000000, 0xFFF5F7FF, 0xFF36D9FF, 0x2EFFFFFF),
    VIOLET_NEON("violet", "Violet Neon", 0xFF0A0614, 0xFFF5F0FF, 0xFFA78BFA, 0x80A78BFA),
    ICE_CYAN("cyan", "Ice Cyan", 0xFF040B12, 0xFFEFFBFF, 0xFF36D9FF, 0x7036D9FF),
    EMERALD("emerald", "Emerald", 0xFF040D09, 0xFFEFFFF8, 0xFF35E6A5, 0x7035E6A5),
    MONOCHROME("mono", "Monochrome", 0xFF0B0B0F, 0xFFFFFFFF, 0xFFE4E7EE, 0x48FFFFFF),
    CUSTOM("custom", "Custom", 0xFF050608, 0xFFF5F7FF, 0xFFA78BFA, 0x55A78BFA)
}

data class IslandAction(
    val label: String,
    val pendingIntent: PendingIntent?,
    val remoteInput: RemoteInput? = null,
    val isDestructive: Boolean = false
)

data class MediaCustomControl(
    val label: String,
    val actionKey: String,
    val isShuffle: Boolean = false,
    val isRepeat: Boolean = false
)

data class IslandEvent(
    val id: String,
    val dedupKey: String = id,
    val type: EventType,
    val title: String,
    val subtitle: String = "",
    val body: String = "",
    val appName: String = "",
    val packageName: String = "",
    val accentHex: Long = type.accentHex,
    val timestampMs: Long = System.currentTimeMillis(),
    val ttlMs: Long = 0L,
    val pinned: Boolean = false,
    val urgent: Boolean = false,
    val sensitive: Boolean = false,
    val count: Int = 1,
    val progress: Float? = null,
    val isIndeterminate: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val canSeek: Boolean = false,
    val shuffleAction: MediaCustomControl? = null,
    val repeatAction: MediaCustomControl? = null,
    val batteryPercent: Int? = null,
    val batteryTempC: Float? = null,
    val isCharging: Boolean = false,
    val isMissedCall: Boolean = false,
    val isOngoingCall: Boolean = false,
    val isDownload: Boolean = false,
    val isTimerRunning: Boolean = false,
    val timerEndMs: Long = 0L,
    val timerElapsedMs: Long = 0L,
    val isStopwatch: Boolean = false,
    val extraBadge: String = "",
    val artwork: Bitmap? = null,
    val contentIntent: PendingIntent? = null,
    val actions: List<IslandAction> = emptyList()
)

data class NotificationHistoryItem(
    val id: String,
    val appName: String,
    val packageName: String,
    val title: String,
    val preview: String,
    val timestampMs: Long,
    val type: EventType
)

data class IslandConfig(
    val enabled: Boolean = true,
    val startOnBoot: Boolean = true,
    // Position
    val horizontalAlign: Float = 0f,
    val verticalOffsetDp: Float = 6f,
    // Size
    val pillWidthDp: Float = 136f,
    val pillHeightDp: Float = 36f,
    val expandedWidthRatio: Float = 0.92f,
    val expandedHeightRatio: Float = 0.30f, // Max ceiling ratio for content-aware layout (25-35%)
    val cornerRadiusDp: Float = 28f,
    val contentPaddingDp: Float = 16f,
    // Appearance / Glass
    val themePresetId: String = IslandThemePreset.ORIGINAL_ZEVU.id,
    val bgColorHex: Long = 0xFF050608,
    val textColorHex: Long = 0xFFF5F7FF,
    val accentColorHex: Long = 0xFFA78BFA,
    val transparency: Float = 0.92f,
    val blurIntensity: Float = 0.75f,
    val glowIntensity: Float = 0.60f,
    val borderThicknessDp: Float = 1.0f,
    val shadowIntensity: Float = 0.55f,
    // Idle display
    val showClockInIdle: Boolean = true,
    val showBatteryInIdle: Boolean = false,
    val showZevuMarkInIdle: Boolean = true,
    // Motion
    val springIntensity: Float = 1.0f,
    val animationSpeed: Float = 1.0f,
    val morphIntensity: Float = 1.0f,
    val blurTransitions: Boolean = true,
    val eventSpecificMotion: Boolean = true,
    val reducedMotion: Boolean = false,
    // Behaviour
    val autoCollapseSec: Int = 7,
    val notificationTimeoutSec: Int = 7,
    val swipeToDismiss: Boolean = true,
    val swipeToSwitch: Boolean = true,
    val allowDrag: Boolean = false,
    val hapticFeedback: Boolean = true,
    val soundOnCharging: Boolean = false,
    // Performance
    val performanceProfile: PerformanceProfile = PerformanceProfile.ULTRA_SMOOTH,
    val customPreferredFps: Int = 90,
    val customComplexity: Float = 0.85f,
    // Feature toggles
    val enableMusic: Boolean = true,
    val enableCharging: Boolean = true,
    val enableNotifications: Boolean = true,
    val enableCalls: Boolean = true,
    val enableMessages: Boolean = true,
    val enableTimers: Boolean = true,
    val enableSystemStatus: Boolean = true,
    // Privacy
    val privacyMode: Boolean = false,
    val hideSensitiveContent: Boolean = true,
    val keepHistory: Boolean = true,
    val useAllowlistMode: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    val allowedApps: Set<String> = emptySet(),
    val prioritizeMediaOverNotifications: Boolean = true
)
