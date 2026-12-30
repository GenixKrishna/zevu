package com.krishna.zevu.motion

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Display
import android.view.WindowManager
import com.krishna.zevu.core.PerformanceProfile
import com.krishna.zevu.core.RustBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DisplayDiagnostics(
    val activeRefreshRateHz: Float = 60f,
    val supportedRefreshRates: List<Float> = listOf(60f),
    val measuredAvgFps: Float = 0f,
    val avgFrameTimeMs: Float = 0f,
    val p95FrameTimeMs: Float = 0f,
    val droppedFrames: Int = 0,
    val totalMeasuredFrames: Long = 0L,
    val thermalStatus: Int = 0,
    val thermalLabel: String = "Nominal",
    val isPowerSaveMode: Boolean = false,
    val recommendedBlurScale: Float = 1f,
    val effectTier: Int = 2,
    val isMeasuring: Boolean = false
)

/**
 * Adaptive FPS Engine that detects the active display refresh rate (60/72/90/120/144Hz),
 * listens for refresh rate & thermal/power-saver changes, and computes real frame pacing
 * diagnostics via Rust core without ever fabricating FPS numbers.
 */
class AdaptiveFpsEngine(private val context: Context) {

    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _diagnostics = MutableStateFlow(DisplayDiagnostics())
    val diagnostics: StateFlow<DisplayDiagnostics> = _diagnostics.asStateFlow()

    @Volatile
    private var currentProfile: PerformanceProfile = PerformanceProfile.ULTRA_SMOOTH

    @Volatile
    private var customPreferredFps: Int = 90

    @Volatile
    private var customComplexity: Float = 0.85f

    private var lastFrameNanos: Long = 0L
    private var lastSnapshotPushMs: Long = 0L

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshDisplayInfo()
        override fun onDisplayRemoved(displayId: Int) = refreshDisplayInfo()
        override fun onDisplayChanged(displayId: Int) = refreshDisplayInfo()
    }

    private val thermalListener = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        PowerManager.OnThermalStatusChangedListener { status ->
            pushSnapshot(isMeasuring = lastFrameNanos > 0L, thermalOverride = status)
        }
    } else null

    fun start() {
        displayManager?.registerDisplayListener(displayListener, mainHandler)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val listener = thermalListener
            if (listener != null) {
                runCatching { powerManager?.addThermalStatusListener(context.mainExecutor, listener) }
            }
        }
        refreshDisplayInfo()
    }

    fun stop() {
        displayManager?.unregisterDisplayListener(displayListener)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val listener = thermalListener
            if (listener != null) {
                runCatching { powerManager?.removeThermalStatusListener(listener) }
            }
        }
    }

    fun updateProfile(profile: PerformanceProfile, customFps: Int, customComp: Float) {
        currentProfile = profile
        customPreferredFps = customFps.coerceIn(30, 144)
        customComplexity = customComp.coerceIn(0f, 1f)
        pushSnapshot(isMeasuring = lastFrameNanos > 0L)
    }

    fun targetRefreshRateHz(): Float {
        val displayHz = _diagnostics.value.activeRefreshRateHz.coerceAtLeast(30f)
        return when (currentProfile) {
            PerformanceProfile.ULTRA_SMOOTH -> displayHz
            PerformanceProfile.BALANCED -> displayHz.coerceAtMost(90f)
            PerformanceProfile.BATTERY_SAVER -> 60f.coerceAtMost(displayHz)
            PerformanceProfile.CUSTOM -> customPreferredFps.toFloat().coerceAtMost(displayHz)
        }
    }

    fun onFrameStart() {
        lastFrameNanos = 0L
    }

    fun recordFrameTimestamp(frameTimeNanos: Long) {
        if (lastFrameNanos != 0L && frameTimeNanos > lastFrameNanos) {
            val deltaMs = (frameTimeNanos - lastFrameNanos) / 1_000_000f
            if (deltaMs in 1f..250f) {
                RustBridge.recordFrame(deltaMs, targetRefreshRateHz())
            }
        }
        lastFrameNanos = frameTimeNanos
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastSnapshotPushMs >= 160L) {
            lastSnapshotPushMs = nowMs
            pushSnapshot(isMeasuring = true)
        }
    }

    fun onAnimationIdle() {
        lastFrameNanos = 0L
        pushSnapshot(isMeasuring = false)
    }

    fun resetMetrics() {
        RustBridge.resetFps()
        lastFrameNanos = 0L
        pushSnapshot(isMeasuring = false)
    }

    fun refreshDisplayInfo() {
        val display = getPrimaryDisplay()
        val activeHz = display?.refreshRate ?: 60f
        val modes = display?.supportedModes
            ?.map { (it.refreshRate * 10f).toInt() / 10f }
            ?.distinct()
            ?.sorted()
            ?: listOf(activeHz)
        _diagnostics.value = _diagnostics.value.copy(
            activeRefreshRateHz = activeHz,
            supportedRefreshRates = modes
        )
        pushSnapshot(isMeasuring = lastFrameNanos > 0L)
    }

    private fun pushSnapshot(isMeasuring: Boolean, thermalOverride: Int? = null) {
        val thermal = thermalOverride ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager?.currentThermalStatus ?: 0 }.getOrDefault(0)
        } else 0
        val powerSave = powerManager?.isPowerSaveMode ?: false
        val snap = RustBridge.fpsSnapshot(
            profileCode = currentProfile.code,
            thermalStatus = thermal,
            powerSaver = powerSave,
            customComplexity = customComplexity
        )
        _diagnostics.value = _diagnostics.value.copy(
            measuredAvgFps = snap.avgFps,
            avgFrameTimeMs = snap.avgFrameMs,
            p95FrameTimeMs = snap.p95FrameMs,
            droppedFrames = snap.droppedFrames,
            totalMeasuredFrames = snap.totalFrames,
            thermalStatus = thermal,
            thermalLabel = thermalLabel(thermal),
            isPowerSaveMode = powerSave,
            recommendedBlurScale = snap.blurScale,
            effectTier = snap.effectTier,
            isMeasuring = isMeasuring
        )
    }

    @Suppress("DEPRECATION")
    private fun getPrimaryDisplay(): Display? {
        return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: windowManager?.defaultDisplay
    }

    private fun thermalLabel(status: Int): String = when (status) {
        0 -> "Nominal"
        1 -> "Light"
        2 -> "Moderate"
        3 -> "Severe"
        4 -> "Critical"
        5 -> "Emergency"
        6 -> "Shutdown"
        else -> "Unknown"
    }
}
