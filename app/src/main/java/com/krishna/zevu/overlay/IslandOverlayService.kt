package com.krishna.zevu.overlay

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.krishna.zevu.R
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.integrations.MediaSessionMonitor
import com.krishna.zevu.integrations.SystemEventMonitor
import com.krishna.zevu.motion.AdaptiveFpsEngine
import com.krishna.zevu.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground service owning the floating ZEVU Dynamic Island window.
 * Respects camera cutouts, status bars, portrait/landscape orientation changes,
 * Android 14/15/16 specialUse foreground service requirements, and clean permission revocation.
 */
class IslandOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var fpsEngine: AdaptiveFpsEngine
    private lateinit var systemMonitor: SystemEventMonitor
    private var islandView: IslandWindowView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var dragOffsetX: Int = 0
    private var dragOffsetY: Int = 0

    private val expiryRunnable = object : Runnable {
        override fun run() {
            EventHub.pruneExpired()
            mainHandler.postDelayed(this, 2000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        fpsEngine = AdaptiveFpsEngine(this)
        systemMonitor = SystemEventMonitor(this)
        activeFpsEngine = fpsEngine
        activeSystemMonitor = systemMonitor

        startForegroundSafely()

        if (!Settings.canDrawOverlays(this)) {
            EventHub.setOverlayRunning(false)
            stopSelf()
            return
        }

        fpsEngine.start()
        systemMonitor.start()
        MediaSessionMonitor.start(this)
        attachOverlay()
        observeState()
        EventHub.setOverlayRunning(true)
        mainHandler.postDelayed(expiryRunnable, 2000L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_EXPAND) {
            islandView?.setExpanded(true)
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val metrics = resources.displayMetrics
        islandView?.updateScreenSize(metrics.widthPixels, metrics.heightPixels)
        updateWindowPosition()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(expiryRunnable)
        scope.cancel()
        runCatching { islandView?.release() }
        islandView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        islandView = null
        systemMonitor.stop()
        fpsEngine.stop()
        EventHub.setOverlayRunning(false)
        if (activeFpsEngine === fpsEngine) activeFpsEngine = null
        if (activeSystemMonitor === systemMonitor) activeSystemMonitor = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely() {
        val openIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(this, ZevuApp.CHANNEL_OVERLAY_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_zevu)
            .setContentTitle(getString(R.string.service_notification_title))
            .setContentText(getString(R.string.service_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        runCatching {
            ServiceCompat.startForeground(this, NOTIF_ID, notif, fgsType)
        }
    }

    private fun attachOverlay() {
        val view = IslandWindowView(
            context = this,
            fpsEngine = fpsEngine,
            systemMonitor = systemMonitor,
            onBoundsChanged = { w, h, dx, dy ->
                val lp = layoutParams ?: return@IslandWindowView
                dragOffsetX = (dragOffsetX + dx).coerceIn(-360, 360)
                dragOffsetY = (dragOffsetY + dy).coerceIn(-60, 420)
                if (lp.width != w || lp.height != h || dx != 0 || dy != 0) {
                    lp.width = w
                    lp.height = h
                    applyBaseCoordinates(lp)
                    runCatching { windowManager.updateViewLayout(islandView, lp) }
                }
            },
            onDismissEvent = { id -> EventHub.remove(id) },
            onPinToggle = { id -> EventHub.togglePin(id) },
            onCycleEvent = { dir -> EventHub.cycle(dir) },
            onExpandedChanged = { expanded ->
                val lp = layoutParams ?: return@IslandWindowView
                // Keep overlay non-blocking when collapsed; allow focus ONLY if needed for quick-reply keyboard
                lp.flags = if (expanded) {
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                } else {
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                }
                runCatching { windowManager.updateViewLayout(islandView, lp) }
            }
        )

        val cfg = ZevuApp.instance.preferences.current()
        val metrics = resources.displayMetrics
        val initW = dp(cfg.pillWidthDp + 24f)
        val initH = dp(cfg.pillHeightDp + 24f)

        val lp = WindowManager.LayoutParams(
            initW,
            initH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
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
        applyBaseCoordinates(lp)
        layoutParams = lp
        islandView = view
        view.updateScreenSize(metrics.widthPixels, metrics.heightPixels)
        view.applyConfig(cfg)

        runCatching { windowManager.addView(view, lp) }
    }

    private fun observeState() {
        val prefs = ZevuApp.instance.preferences
        scope.launch {
            prefs.config.collect { cfg ->
                if (!cfg.enabled) {
                    stopSelf()
                    return@collect
                }
                fpsEngine.updateProfile(
                    cfg.performanceProfile,
                    cfg.customPreferredFps,
                    cfg.customComplexity
                )
                islandView?.applyConfig(cfg)
                updateWindowPosition()
            }
        }
        scope.launch {
            combine(EventHub.activeEvent, EventHub.allEvents) { active, all ->
                active to all.size
            }.collect { (active, count) ->
                islandView?.showEvent(active, count)
            }
        }
    }

    private fun updateWindowPosition() {
        val lp = layoutParams ?: return
        val v = islandView ?: return
        applyBaseCoordinates(lp)
        runCatching { windowManager.updateViewLayout(v, lp) }
    }

    private fun applyBaseCoordinates(lp: WindowManager.LayoutParams) {
        val cfg = ZevuApp.instance.preferences.current()
        val safeTop = safeTopInsetPx()
        val metrics = resources.displayMetrics
        val maxShiftX = (metrics.widthPixels * 0.34f).toInt()
        lp.x = (cfg.horizontalAlign * maxShiftX).toInt() + dragOffsetX
        lp.y = (safeTop + dp(cfg.verticalOffsetDp) + dragOffsetY).coerceAtLeast(0)
    }

    private fun safeTopInsetPx(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wmMetrics = windowManager.currentWindowMetrics
            val insets = wmMetrics.windowInsets.getInsetsIgnoringVisibility(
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
        const val NOTIF_ID = 4201
        const val ACTION_STOP = "com.krishna.zevu.STOP_OVERLAY"
        const val ACTION_EXPAND = "com.krishna.zevu.EXPAND_OVERLAY"

        @Volatile
        var activeFpsEngine: AdaptiveFpsEngine? = null
            private set

        @Volatile
        var activeSystemMonitor: SystemEventMonitor? = null
            private set

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, IslandOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
            } else {
                runCatching { context.startService(intent) }
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandOverlayService::class.java))
        }
    }
}
