package com.krishna.zevu.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class ZevuPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("zevu_config", Context.MODE_PRIVATE)
    private val historyPrefs: SharedPreferences =
        context.getSharedPreferences("zevu_history", Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<IslandConfig> = _config.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<NotificationHistoryItem>> = _history.asStateFlow()

    fun current(): IslandConfig = _config.value

    fun update(transform: (IslandConfig) -> IslandConfig) {
        val next = transform(_config.value)
        _config.value = next
        saveConfig(next)
    }

    fun applyThemePreset(preset: IslandThemePreset) {
        update {
            it.copy(
                themePresetId = preset.id,
                bgColorHex = preset.bgHex,
                textColorHex = preset.textHex,
                accentColorHex = preset.accentHex
            )
        }
    }

    fun resetDefaults() {
        val keepOnboarding = _config.value.onboardingCompleted
        val def = IslandConfig(onboardingCompleted = keepOnboarding)
        _config.value = def
        saveConfig(def)
    }

    fun addHistory(item: NotificationHistoryItem) {
        if (!_config.value.keepHistory) return
        val updated = (listOf(item) + _history.value.filterNot { it.id == item.id }).take(60)
        _history.value = updated
        saveHistory(updated)
    }

    fun clearHistory() {
        _history.value = emptyList()
        historyPrefs.edit().remove("items").apply()
    }

    fun storageUsageBytes(): Long {
        val cfgLen = prefs.getString("json", "")?.toByteArray()?.size ?: 0
        val histLen = historyPrefs.getString("items", "")?.toByteArray()?.size ?: 0
        return (cfgLen + histLen).toLong()
    }

    fun isPackagePermitted(pkg: String): Boolean {
        if (pkg.isBlank()) return true
        val c = _config.value
        return if (c.useAllowlistMode) {
            pkg in c.allowedApps
        } else {
            pkg !in c.blockedApps
        }
    }

    private fun saveConfig(c: IslandConfig) {
        val o = JSONObject().apply {
            put("enabled", c.enabled)
            put("startOnBoot", c.startOnBoot)
            put("onboardingCompleted", c.onboardingCompleted)
            put("lockscreenEnabled", c.lockscreenEnabled)
            put("lockscreenPrivacyMode", c.lockscreenPrivacyMode.id)
            put("horizontalAlign", c.horizontalAlign.toDouble())
            put("verticalOffsetDp", c.verticalOffsetDp.toDouble())
            put("pillWidthDp", c.pillWidthDp.toDouble())
            put("pillHeightDp", c.pillHeightDp.toDouble())
            put("expandedWidthRatio", c.expandedWidthRatio.toDouble())
            put("expandedHeightRatio", c.expandedHeightRatio.toDouble())
            put("cornerRadiusDp", c.cornerRadiusDp.toDouble())
            put("contentPaddingDp", c.contentPaddingDp.toDouble())
            put("themePresetId", c.themePresetId)
            put("bgColorHex", c.bgColorHex)
            put("textColorHex", c.textColorHex)
            put("accentColorHex", c.accentColorHex)
            put("transparency", c.transparency.toDouble())
            put("blurIntensity", c.blurIntensity.toDouble())
            put("glowIntensity", c.glowIntensity.toDouble())
            put("borderThicknessDp", c.borderThicknessDp.toDouble())
            put("shadowIntensity", c.shadowIntensity.toDouble())
            put("showClockInIdle", c.showClockInIdle)
            put("showSecondsInClock", c.showSecondsInClock)
            put("showBatteryInIdle", c.showBatteryInIdle)
            put("showZevuMarkInIdle", c.showZevuMarkInIdle)
            put("weatherEnabled", c.weatherEnabled)
            put("weatherCity", c.weatherCity)
            put("weatherUseLocation", c.weatherUseLocation)
            put("specialDaysEnabled", c.specialDaysEnabled)
            put("springIntensity", c.springIntensity.toDouble())
            put("animationSpeed", c.animationSpeed.toDouble())
            put("morphIntensity", c.morphIntensity.toDouble())
            put("blurTransitions", c.blurTransitions)
            put("eventSpecificMotion", c.eventSpecificMotion)
            put("reducedMotion", c.reducedMotion)
            put("autoCollapseSec", c.autoCollapseSec)
            put("notificationTimeoutSec", c.notificationTimeoutSec)
            put("swipeToDismiss", c.swipeToDismiss)
            put("swipeToSwitch", c.swipeToSwitch)
            put("allowDrag", c.allowDrag)
            put("hapticFeedback", c.hapticFeedback)
            put("soundOnCharging", c.soundOnCharging)
            put("performanceProfile", c.performanceProfile.code)
            put("customPreferredFps", c.customPreferredFps)
            put("customComplexity", c.customComplexity.toDouble())
            put("enableMusic", c.enableMusic)
            put("enableCharging", c.enableCharging)
            put("enableNotifications", c.enableNotifications)
            put("enableCalls", c.enableCalls)
            put("enableMessages", c.enableMessages)
            put("enableTimers", c.enableTimers)
            put("enableSystemStatus", c.enableSystemStatus)
            put("privacyMode", c.privacyMode)
            put("hideSensitiveContent", c.hideSensitiveContent)
            put("hideSenders", c.hideSenders)
            put("keepHistory", c.keepHistory)
            put("useAllowlistMode", c.useAllowlistMode)
            put("blockedApps", JSONArray(c.blockedApps.toList()))
            put("allowedApps", JSONArray(c.allowedApps.toList()))
            put("prioritizeMediaOverNotifications", c.prioritizeMediaOverNotifications)
        }
        prefs.edit().putString("json", o.toString()).apply()
    }

    private fun loadConfig(): IslandConfig {
        val raw = prefs.getString("json", null) ?: return IslandConfig()
        return try {
            val o = JSONObject(raw)
            val d = IslandConfig()
            val profCode = o.optInt("performanceProfile", d.performanceProfile.code)
            val lockPrivId = o.optString("lockscreenPrivacyMode", d.lockscreenPrivacyMode.id)
            IslandConfig(
                enabled = o.optBoolean("enabled", d.enabled),
                startOnBoot = o.optBoolean("startOnBoot", d.startOnBoot),
                onboardingCompleted = o.optBoolean("onboardingCompleted", d.onboardingCompleted),
                lockscreenEnabled = o.optBoolean("lockscreenEnabled", d.lockscreenEnabled),
                lockscreenPrivacyMode = LockscreenPrivacyMode.entries.find { it.id == lockPrivId } ?: d.lockscreenPrivacyMode,
                horizontalAlign = o.optDouble("horizontalAlign", d.horizontalAlign.toDouble()).toFloat(),
                verticalOffsetDp = o.optDouble("verticalOffsetDp", d.verticalOffsetDp.toDouble()).toFloat(),
                pillWidthDp = o.optDouble("pillWidthDp", d.pillWidthDp.toDouble()).toFloat(),
                pillHeightDp = o.optDouble("pillHeightDp", d.pillHeightDp.toDouble()).toFloat(),
                expandedWidthRatio = o.optDouble("expandedWidthRatio", d.expandedWidthRatio.toDouble()).toFloat(),
                expandedHeightRatio = o.optDouble("expandedHeightRatio", d.expandedHeightRatio.toDouble()).toFloat(),
                cornerRadiusDp = o.optDouble("cornerRadiusDp", d.cornerRadiusDp.toDouble()).toFloat(),
                contentPaddingDp = o.optDouble("contentPaddingDp", d.contentPaddingDp.toDouble()).toFloat(),
                themePresetId = o.optString("themePresetId", d.themePresetId),
                bgColorHex = o.optLong("bgColorHex", d.bgColorHex),
                textColorHex = o.optLong("textColorHex", d.textColorHex),
                accentColorHex = o.optLong("accentColorHex", d.accentColorHex),
                transparency = o.optDouble("transparency", d.transparency.toDouble()).toFloat(),
                blurIntensity = o.optDouble("blurIntensity", d.blurIntensity.toDouble()).toFloat(),
                glowIntensity = o.optDouble("glowIntensity", d.glowIntensity.toDouble()).toFloat(),
                borderThicknessDp = o.optDouble("borderThicknessDp", d.borderThicknessDp.toDouble()).toFloat(),
                shadowIntensity = o.optDouble("shadowIntensity", d.shadowIntensity.toDouble()).toFloat(),
                showClockInIdle = o.optBoolean("showClockInIdle", d.showClockInIdle),
                showSecondsInClock = o.optBoolean("showSecondsInClock", d.showSecondsInClock),
                showBatteryInIdle = o.optBoolean("showBatteryInIdle", d.showBatteryInIdle),
                showZevuMarkInIdle = o.optBoolean("showZevuMarkInIdle", d.showZevuMarkInIdle),
                weatherEnabled = o.optBoolean("weatherEnabled", d.weatherEnabled),
                weatherCity = o.optString("weatherCity", d.weatherCity),
                weatherUseLocation = o.optBoolean("weatherUseLocation", d.weatherUseLocation),
                specialDaysEnabled = o.optBoolean("specialDaysEnabled", d.specialDaysEnabled),
                springIntensity = o.optDouble("springIntensity", d.springIntensity.toDouble()).toFloat(),
                animationSpeed = o.optDouble("animationSpeed", d.animationSpeed.toDouble()).toFloat(),
                morphIntensity = o.optDouble("morphIntensity", d.morphIntensity.toDouble()).toFloat(),
                blurTransitions = o.optBoolean("blurTransitions", d.blurTransitions),
                eventSpecificMotion = o.optBoolean("eventSpecificMotion", d.eventSpecificMotion),
                reducedMotion = o.optBoolean("reducedMotion", d.reducedMotion),
                autoCollapseSec = o.optInt("autoCollapseSec", d.autoCollapseSec),
                notificationTimeoutSec = o.optInt("notificationTimeoutSec", d.notificationTimeoutSec),
                swipeToDismiss = o.optBoolean("swipeToDismiss", d.swipeToDismiss),
                swipeToSwitch = o.optBoolean("swipeToSwitch", d.swipeToSwitch),
                allowDrag = o.optBoolean("allowDrag", d.allowDrag),
                hapticFeedback = o.optBoolean("hapticFeedback", d.hapticFeedback),
                soundOnCharging = o.optBoolean("soundOnCharging", d.soundOnCharging),
                performanceProfile = PerformanceProfile.entries.find { it.code == profCode } ?: d.performanceProfile,
                customPreferredFps = o.optInt("customPreferredFps", d.customPreferredFps),
                customComplexity = o.optDouble("customComplexity", d.customComplexity.toDouble()).toFloat(),
                enableMusic = o.optBoolean("enableMusic", d.enableMusic),
                enableCharging = o.optBoolean("enableCharging", d.enableCharging),
                enableNotifications = o.optBoolean("enableNotifications", d.enableNotifications),
                enableCalls = o.optBoolean("enableCalls", d.enableCalls),
                enableMessages = o.optBoolean("enableMessages", d.enableMessages),
                enableTimers = o.optBoolean("enableTimers", d.enableTimers),
                enableSystemStatus = o.optBoolean("enableSystemStatus", d.enableSystemStatus),
                privacyMode = o.optBoolean("privacyMode", d.privacyMode),
                hideSensitiveContent = o.optBoolean("hideSensitiveContent", d.hideSensitiveContent),
                hideSenders = o.optBoolean("hideSenders", d.hideSenders),
                keepHistory = o.optBoolean("keepHistory", d.keepHistory),
                useAllowlistMode = o.optBoolean("useAllowlistMode", d.useAllowlistMode),
                blockedApps = o.optJSONArray("blockedApps").toStringSet(),
                allowedApps = o.optJSONArray("allowedApps").toStringSet(),
                prioritizeMediaOverNotifications = o.optBoolean("prioritizeMediaOverNotifications", d.prioritizeMediaOverNotifications)
            )
        } catch (_: Throwable) {
            IslandConfig()
        }
    }

    private fun saveHistory(list: List<NotificationHistoryItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("appName", it.appName)
                put("packageName", it.packageName)
                put("title", it.title)
                put("preview", it.preview)
                put("timestampMs", it.timestampMs)
                put("type", it.type.name)
            })
        }
        historyPrefs.edit().putString("items", arr.toString()).apply()
    }

    private fun loadHistory(): List<NotificationHistoryItem> {
        val raw = historyPrefs.getString("items", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val type = runCatching {
                        EventType.valueOf(o.optString("type", EventType.NOTIFICATION.name))
                    }.getOrDefault(EventType.NOTIFICATION)
                    add(
                        NotificationHistoryItem(
                            id = o.optString("id"),
                            appName = o.optString("appName"),
                            packageName = o.optString("packageName"),
                            title = o.optString("title"),
                            preview = o.optString("preview"),
                            timestampMs = o.optLong("timestampMs"),
                            type = type
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun JSONArray?.toStringSet(): Set<String> {
        if (this == null) return emptySet()
        return buildSet {
            for (i in 0 until length()) {
                val s = optString(i)
                if (s.isNotBlank()) add(s)
            }
        }
    }
}
