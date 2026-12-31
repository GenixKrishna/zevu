package com.krishna.zevu.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.integrations.LockscreenMonitor
import com.krishna.zevu.integrations.MediaSessionMonitor
import com.krishna.zevu.integrations.SystemEventMonitor
import com.krishna.zevu.motion.AdaptiveFpsEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Optional Lockscreen Overlay Service powered by `TYPE_ACCESSIBILITY_OVERLAY`.
 *
 * Strictly privacy-safe:
 * - `canRetrieveWindowContent="false"` (NEVER reads screen content)
 * - `canPerformGestures="false"` (NEVER intercepts gestures or PIN/biometrics)
 * - Renders ONLY while the device keyguard is locked AND user enabled Lockscreen Island,
 *   while `IslandOverlayService` hides its unlocked overlay so ZERO duplicate overlays appear!
 */
class ZevuAccessibilityOverlayService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var fpsEngine: AdaptiveFpsEngine
    private lateinit var systemMonitor: SystemEventMonitor
    private lateinit var lockscreenMonitor: LockscreenMonitor
    private var lockIslandView: IslandWindowView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isConnected.value = true
        windowManager = getSystemService(WindowManager::class.java)
        fpsEngine = AdaptiveFpsEngine(this)
        systemMonitor = SystemEventMonitor(this)
        lockscreenMonitor = LockscreenMonitor(this)

        fpsEngine.start()
        systemMonitor.start()
        lockscreenMonitor.start()
        MediaSessionMonitor.start(this)
        attachLockOverlay()
        observeState()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no-op: ZEVU never inspects accessibility events or window content.
    }

    override fun onInterrupt() {}

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val m = resources.displayMetrics
        lockIslandView?.updateScreenSize(m.widthPixels, m.heightPixels)
        updatePosition()
    }

    override fun onDestroy() {
        _isConnected.value = false
        scope.cancel()
        runCatching { lockIslandView?.release() }
        lockIslandView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        lockIslandView = null
        lockscreenMonitor.stop()
        systemMonitor.stop()
        fpsEngine.stop()
        super.onDestroy()
    }

    private fun attachLockOverlay() {
        lockIslandView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        val view = IslandWindowView(
            context = this,
            fpsEngine = fpsEngine,
            systemMonitor = systemMonitor,
            onBoundsChanged = { w, h, _, _ ->
                val lp = layoutParams ?: return@IslandWindowView
                if (lp.width != w || lp.height != h) {
                    lp.width = w
                    lp.height = h
                    applyTopCoordinates(lp)
                    runCatching { windowManager.updateViewLayout(lockIslandView, lp) }
                }
            },
            onDismissEvent = { id -> EventHub.remove(id) },
            onPinToggle = { id -> EventHub.togglePin(id) },
            onCycleEvent = { dir -> EventHub.cycle(dir) },
            onExpandedChanged = { }
        )

        val cfg = ZevuApp.instance.preferences.current()
        val lp = WindowManager.LayoutParams(
            dp(cfg.pillWidthDp + 28f),
            dp(cfg.pillHeightDp + 28f),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        applyTopCoordinates(lp)
        layoutParams = lp
        lockIslandView = view
        view.visibility = View.GONE
        view.updateScreenSize(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        view.applyConfig(cfg)
        runCatching { windowManager.addView(view, lp) }
    }

    private fun observeState() {
        val prefs = ZevuApp.instance.preferences
        scope.launch {
            combine(lockscreenMonitor.state, prefs.config) { screen, cfg ->
                Triple(screen, cfg.enabled && cfg.lockscreenEnabled, cfg)
            }.collect { (screen, activeOnLock, cfg) ->
                lockIslandView?.applyConfig(cfg)
                lockIslandView?.setScreenState(screen.isScreenOn, screen.isKeyguardLocked)
                // Show ONLY while locked & screen ON (unlocked state is owned by IslandOverlayService — zero duplicates!)
                val show = screen.isScreenOn && screen.isKeyguardLocked && activeOnLock
                lockIslandView?.visibility = if (show) View.VISIBLE else View.GONE
                updatePosition()
            }
        }
        scope.launch {
            combine(EventHub.activeEvent, EventHub.allEvents) { active, all ->
                val secondary = all.firstOrNull { it.id != active?.id }
                Triple(active, all.size, secondary)
            }.collect { (active, count, secondary) ->
                lockIslandView?.showEvent(active, count, secondary)
            }
        }
    }

    private fun updatePosition() {
        val lp = layoutParams ?: return
        val v = lockIslandView ?: return
        val prevX = lp.x
        val prevY = lp.y
        applyTopCoordinates(lp)
        if (lp.x != prevX || lp.y != prevY) {
            runCatching { windowManager.updateViewLayout(v, lp) }
        }
    }

    private fun applyTopCoordinates(lp: WindowManager.LayoutParams) {
        val cfg = ZevuApp.instance.preferences.current()
        val safeTop = safeTopInsetPx()
        val maxShiftX = (resources.displayMetrics.widthPixels * 0.34f).toInt()
        lp.x = (cfg.horizontalAlign * maxShiftX).toInt()
        lp.y = (safeTop + dp(cfg.verticalOffsetDp)).coerceAtLeast(0)
    }

    private fun safeTopInsetPx(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
            )
            if (insets.top > 0) return insets.top.coerceAtMost(dp(44f))
        }
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId).coerceAtMost(dp(40f)) else dp(12f)
    }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isEnabledInSettings(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val target = "${context.packageName}/${ZevuAccessibilityOverlayService::class.java.name}"
            val splitter = TextUtils.SimpleStringSplitter(':').apply { setString(enabled) }
            while (splitter.hasNext()) {
                if (splitter.next().equals(target, ignoreCase = true)) return true
            }
            return false
        }

        fun openAccessibilitySettings(context: Context) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
