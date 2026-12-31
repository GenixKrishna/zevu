package com.krishna.zevu.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Choreographer
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.krishna.zevu.core.ClockFormatter
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.integrations.SystemEventMonitor
import com.krishna.zevu.motion.AdaptiveFpsEngine
import com.krishna.zevu.motion.SpringValue
import com.krishna.zevu.overlay.islands.CollapsedIsland
import com.krishna.zevu.overlay.islands.EventCapsules
import com.krishna.zevu.overlay.islands.IslandCallbacks
import com.krishna.zevu.overlay.islands.IslandDesignTokens
import com.krishna.zevu.overlay.islands.MultiEventIsland
import com.krishna.zevu.overlay.islands.MusicIsland
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * ZEVU v2.0.0 — Reference-Driven Dynamic Island Host View.
 *
 * Key upgrades:
 * - Dispatches to independent modular UI components (`CollapsedIsland`, `MusicIsland`,
 *   `EventCapsules`, `MultiEventIsland`) — NO generic dashboard default!
 * - Stable `WindowManager` bounds: resizes host window ONCE on expand and ONCE after collapse
 *   settles (zero per-frame `updateViewLayout()` thrashing!).
 * - Animated gradient perimeter illumination + deep violet `#050508 → #321B75` MusicIsland glow.
 * - Real Adaptive FPS frame-interval gating & interruptible Rust spring motion.
 * - Lifecycle-aware live seconds clock updating ONLY its TextView (pauses when screen is off).
 */
class IslandWindowView(
    context: Context,
    private val fpsEngine: AdaptiveFpsEngine,
    private val systemMonitor: SystemEventMonitor,
    private val onBoundsChanged: (widthPx: Int, heightPx: Int, dragDeltaX: Int, dragDeltaY: Int) -> Unit,
    private val onDismissEvent: (String) -> Unit,
    private val onPinToggle: (String) -> Unit,
    private val onCycleEvent: (Int) -> Unit,
    private val onExpandedChanged: (Boolean) -> Unit
) : FrameLayout(context) {

    private var config: IslandConfig = IslandConfig()
    private var currentEvent: IslandEvent? = null
    private var secondaryEvent: IslandEvent? = null
    private var totalEventCount: Int = 0
    private var isScreenInteractive: Boolean = true
    private var isDeviceLocked: Boolean = false
    private var screenWidthPx: Int = resources.displayMetrics.widthPixels
    private var screenHeightPx: Int = resources.displayMetrics.heightPixels
    private var isExpanded: Boolean = false
    private var measuredExpandedHeightPx: Int = dp(180f)

    // Springs
    private val expandSpring = SpringValue(0f)
    private val widthSpring = SpringValue(dpF(146f))
    private val heightSpring = SpringValue(dpF(36f))
    private val radiusSpring = SpringValue(dpF(18f))

    // Paints & sweep matrix
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sweepMatrix = Matrix()
    private val pillRect = RectF()
    private val clipPath = Path()

    private var rippleX = 0f
    private var rippleY = 0f
    private var rippleProgress = 1f
    private var perimeterAngle = 0f
    private var breathPhase = 0f

    // Containers & lightweight live clock refs
    private val collapsedHost = FrameLayout(context)
    private val expandedHost = FrameLayout(context).apply {
        visibility = View.GONE
        alpha = 0f
    }
    private var collapsedClockView: TextView? = null
    private var expandedClockView: TextView? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var choreographerActive = false
    private var lastFrameNanos = 0L
    private var lastRenderedNanos = 0L
    private var lastEventId: String? = null
    private var stableWindowW = -1
    private var stableWindowH = -1

    private val autoCollapseRunnable = Runnable {
        if (isExpanded && currentEvent?.type != EventType.CALL) setExpanded(false)
    }

    private val clockTickRunnable = object : Runnable {
        override fun run() {
            if (!isScreenInteractive || !isAttachedToWindow) return
            updateClockTexts()
            val delayMs = (1000L - (System.currentTimeMillis() % 1000L)).coerceIn(200L, 1000L)
            mainHandler.postDelayed(this, delayMs)
        }
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!choreographerActive) return

            val targetHz = fpsEngine.targetRefreshRateHz().coerceAtLeast(30f)
            val minFrameNanos = ((1_000_000_000f / targetHz) * 0.88f).toLong()
            if (lastRenderedNanos != 0L && (frameTimeNanos - lastRenderedNanos) < minFrameNanos) {
                Choreographer.getInstance().postFrameCallback(this)
                return
            }

            val dtSec = if (lastFrameNanos == 0L) 1f / targetHz
            else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastFrameNanos = frameTimeNanos
            lastRenderedNanos = frameTimeNanos
            fpsEngine.recordFrameTimestamp(frameTimeNanos)

            val eventType = currentEvent?.type ?: EventType.IDLE
            val profile = SpringValue.profileFor(eventType, isExpanded, config)
            val e = expandSpring.step(profile.stiffness, profile.dampingRatio, dtSec, 0.002f)
            widthSpring.step(profile.stiffness, profile.dampingRatio, dtSec, 0.6f)
            heightSpring.step(profile.stiffness, profile.dampingRatio, dtSec, 0.6f)
            radiusSpring.step(profile.stiffness * 1.05f, profile.dampingRatio, dtSec, 0.5f)

            val diag = fpsEngine.diagnostics.value
            if (diag.effectTier > 0 && !config.reducedMotion) {
                breathPhase += dtSec * 1.9f
                perimeterAngle = (perimeterAngle + dtSec * 48f) % 360f
            }
            if (rippleProgress < 1f) {
                rippleProgress = (rippleProgress + dtSec * 3.1f).coerceAtMost(1f)
            }

            val collapsedAlpha = (1f - (e * 2.4f)).coerceIn(0f, 1f)
            collapsedHost.alpha = collapsedAlpha
            collapsedHost.visibility = if (collapsedAlpha > 0.02f) View.VISIBLE else View.GONE

            val expandedAlpha = ((e - 0.16f) / 0.84f).coerceIn(0f, 1f)
            expandedHost.alpha = expandedAlpha
            expandedHost.visibility = if (expandedAlpha > 0.01f) View.VISIBLE else View.GONE
            val scaleLerp = 0.94f + 0.06f * expandedAlpha
            expandedHost.scaleX = scaleLerp
            expandedHost.scaleY = scaleLerp
            expandedHost.translationY = (1f - expandedAlpha) * -dpF(8f)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                config.blurTransitions &&
                config.blurIntensity > 0.03f &&
                !config.reducedMotion &&
                diag.recommendedBlurScale > 0.05f
            ) {
                val blurPx = ((1f - expandedAlpha) * 20f * config.blurIntensity * diag.recommendedBlurScale).coerceIn(0f, 24f)
                expandedHost.setRenderEffect(
                    if (blurPx > 0.8f && expandedHost.visibility == View.VISIBLE) {
                        RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                    } else null
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                expandedHost.setRenderEffect(null)
            }

            invalidate()

            val settled = expandSpring.isSettled && widthSpring.isSettled &&
                heightSpring.isSettled && radiusSpring.isSettled && rippleProgress >= 1f
            if (settled) {
                choreographerActive = false
                lastFrameNanos = 0L
                lastRenderedNanos = 0L
                fpsEngine.onAnimationIdle()
                if (!isExpanded) {
                    expandedHost.visibility = View.GONE
                    // Shrink WindowManager bounds ONCE after collapse finishes so unrelated screen touches pass right through!
                    syncStableWindowBounds(forExpanded = false)
                }
            } else {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var isDragging = false

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            if (config.hapticFeedback) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            triggerRipple(e.x, e.y)
            setExpanded(!isExpanded)
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            if (config.hapticFeedback) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            triggerRipple(e.x, e.y)
            val ev = currentEvent
            if (ev != null) onPinToggle(ev.id) else setExpanded(!isExpanded)
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            val dx = e2.x - (e1?.x ?: e2.x)
            val dy = e2.y - (e1?.y ?: e2.y)
            if (abs(dx) > abs(dy) && abs(dx) > dp(40f) && config.swipeToSwitch && totalEventCount > 1) {
                if (config.hapticFeedback) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCycleEvent(if (dx < 0) 1 else -1)
                return true
            }
            if (dy < -dp(34f) && abs(velocityY) > 240f) {
                if (isExpanded) {
                    setExpanded(false); return true
                } else if (config.swipeToDismiss && currentEvent != null) {
                    onDismissEvent(currentEvent!!.id); return true
                }
            }
            return false
        }
    })

    init {
        setWillNotDraw(false)
        clipChildren = false
        clipToPadding = false
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
        addView(collapsedHost, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply { gravity = Gravity.CENTER })
        addView(expandedHost, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply { gravity = Gravity.CENTER })
        rebuildCollapsedContent()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        restartClockTicker()
        syncStableWindowBounds(forExpanded = isExpanded)
    }

    override fun onDetachedFromWindow() {
        mainHandler.removeCallbacks(clockTickRunnable)
        super.onDetachedFromWindow()
    }

    fun setScreenState(screenOn: Boolean, locked: Boolean) {
        val lockChanged = isDeviceLocked != locked
        isScreenInteractive = screenOn
        isDeviceLocked = locked
        if (!screenOn) {
            mainHandler.removeCallbacks(clockTickRunnable)
            choreographerActive = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        } else {
            restartClockTicker()
            if (lockChanged) {
                rebuildCollapsedContent()
                if (isExpanded) {
                    rebuildExpandedContent()
                    measureExpandedContent()
                    syncStableWindowBounds(forExpanded = true)
                    retargetGeometry()
                }
            }
        }
    }

    fun refreshClockNow() {
        updateClockTexts()
        if (isExpanded && currentEvent == null) {
            rebuildExpandedContent()
            measureExpandedContent()
        }
    }

    fun updateScreenSize(widthPx: Int, heightPx: Int) {
        screenWidthPx = widthPx.coerceAtLeast(320)
        screenHeightPx = heightPx.coerceAtLeast(480)
        if (isExpanded) measureExpandedContent()
        syncStableWindowBounds(forExpanded = isExpanded)
        retargetGeometry()
    }

    fun applyConfig(newConfig: IslandConfig) {
        config = newConfig
        rebuildCollapsedContent()
        if (isExpanded) {
            rebuildExpandedContent()
            measureExpandedContent()
        }
        syncStableWindowBounds(forExpanded = isExpanded)
        retargetGeometry()
        restartClockTicker()
        invalidate()
    }

    fun showEvent(event: IslandEvent?, count: Int, secondary: IslandEvent? = null) {
        val prevId = lastEventId
        currentEvent = event
        secondaryEvent = secondary
        totalEventCount = count
        lastEventId = event?.id

        rebuildCollapsedContent()
        if (isExpanded) {
            rebuildExpandedContent()
            measureExpandedContent()
            syncStableWindowBounds(forExpanded = true)
        } else {
            syncStableWindowBounds(forExpanded = false)
            if (event != null && event.id != prevId && (event.urgent || event.type == EventType.CHARGING)) {
                widthSpring.snapTo(computeCollapsedWidthPx() + dpF(16f) * config.morphIntensity)
                startChoreographer()
            }
        }
        retargetGeometry()
        invalidate()
    }

    fun setExpanded(expanded: Boolean) {
        if (isExpanded == expanded) return
        isExpanded = expanded
        onExpandedChanged(expanded)
        mainHandler.removeCallbacks(autoCollapseRunnable)

        if (expanded) {
            rebuildExpandedContent()
            measureExpandedContent()
            // Expand WindowManager bounds ONCE right before animating!
            syncStableWindowBounds(forExpanded = true)
            if (config.autoCollapseSec > 0 && currentEvent?.type != EventType.CALL) {
                mainHandler.postDelayed(autoCollapseRunnable, config.autoCollapseSec * 1000L)
            }
        } else {
            expandedClockView = null
        }
        retargetGeometry()
    }

    fun release() {
        choreographerActive = false
        mainHandler.removeCallbacks(autoCollapseRunnable)
        mainHandler.removeCallbacks(clockTickRunnable)
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = !isExpanded

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX; downY = event.rawY
                lastRawX = event.rawX; lastRawY = event.rawY
                isDragging = false
                if (isExpanded) {
                    mainHandler.removeCallbacks(autoCollapseRunnable)
                    if (config.autoCollapseSec > 0 && currentEvent?.type != EventType.CALL) {
                        mainHandler.postDelayed(autoCollapseRunnable, config.autoCollapseSec * 1000L)
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (config.allowDrag && !isExpanded) {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (isDragging || abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        isDragging = true
                        val stepX = (event.rawX - lastRawX).toInt()
                        val stepY = (event.rawY - lastRawY).toInt()
                        lastRawX = event.rawX; lastRawY = event.rawY
                        onBoundsChanged(stableWindowW.coerceAtLeast(dp(120f)), stableWindowH.coerceAtLeast(dp(44f)), stepX, stepY)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> isDragging = false
        }
        return true
    }

    private fun triggerRipple(x: Float, y: Float) {
        if (config.reducedMotion) return
        rippleX = x; rippleY = y; rippleProgress = 0f
        startChoreographer()
    }

    private fun syncStableWindowBounds(forExpanded: Boolean) {
        val pad = glowMarginPx() * 2
        val targetW = (if (forExpanded) computeExpandedWidthPx() else computeCollapsedWidthPx()) + pad + dp(10f)
        val targetH = (if (forExpanded) measuredExpandedHeightPx else dp(config.pillHeightDp.coerceIn(32f, 46f))) + pad + dp(10f)
        if (targetW != stableWindowW || targetH != stableWindowH) {
            stableWindowW = targetW
            stableWindowH = targetH
            onBoundsChanged(targetW, targetH, 0, 0)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val pad = glowMarginPx().toFloat()
        val w = widthSpring.value.coerceAtLeast(dpF(56f))
        val h = heightSpring.value.coerceAtLeast(dpF(28f))

        val stretch = if (!config.reducedMotion) {
            (widthSpring.velocity / 5200f).coerceIn(-0.045f, 0.045f) * config.morphIntensity
        } else 0f
        val drawW = (w * (1f + stretch)).coerceAtLeast(dpF(52f))
        val drawH = (h * (1f - stretch * 0.4f)).coerceAtLeast(dpF(26f))
        val left = (width - drawW) / 2f
        val top = pad.coerceAtMost((height - drawH).coerceAtLeast(0f))
        pillRect.set(left, top, left + drawW, top + drawH)

        val r = min(radiusSpring.value, min(drawW, drawH) / 2f)
        val isMusic = currentEvent?.type == EventType.MEDIA
        val eventAccent = ((currentEvent?.dominantColorHex ?: currentEvent?.accentHex) ?: IslandDesignTokens.ElectricPurple.toLong()).toInt()
        val accent = if (isMusic) IslandDesignTokens.mixColor(IslandDesignTokens.ElectricPurple, eventAccent, 0.40f) else eventAccent
        val diag = fpsEngine.diagnostics.value

        // 1. Soft Ambient Drop Shadow
        if (config.shadowIntensity > 0.05f) {
            val shAlpha = ((if (isExpanded) 130 else 75) * config.shadowIntensity).toInt().coerceIn(0, 155)
            val shGrow = dpF(if (isExpanded) 9f else 4f) * config.shadowIntensity
            shadowPaint.color = Color.argb(shAlpha, 0, 0, 0)
            canvas.drawRoundRect(
                RectF(pillRect.left - shGrow * 0.5f, pillRect.top + shGrow * 0.4f, pillRect.right + shGrow * 0.5f, pillRect.bottom + shGrow),
                r + shGrow * 0.35f, r + shGrow * 0.35f, shadowPaint
            )
        }

        // 2. Restrained Ambient Event Glow (richer electric purple halo on MusicIsland!)
        val allowGlow = config.glowIntensity > 0.05f && diag.effectTier > 0 && !config.reducedMotion
        if (allowGlow) {
            val breath = 0.92f + 0.08f * sin(breathPhase)
            val baseA = if (isMusic && isExpanded) 105 else if (isExpanded) 72 else 42
            val glowAlpha = (baseA * config.glowIntensity * diag.recommendedBlurScale * breath).toInt().coerceIn(0, 135)
            glowPaint.color = Color.argb(glowAlpha, Color.red(accent), Color.green(accent), Color.blue(accent))
            val grow = dpF(if (isMusic && isExpanded) 11f else if (isExpanded) 8f else 4.5f) * config.glowIntensity
            canvas.drawRoundRect(
                RectF(pillRect.left - grow * 0.65f, pillRect.top - grow * 0.4f, pillRect.right + grow * 0.65f, pillRect.bottom + grow * 0.85f),
                r + grow * 0.55f, r + grow * 0.55f, glowPaint
            )
        }

        // 3. Organic Surface Fill (Deep AMOLED + Violet Gradient for MusicIsland!)
        val alpha = (config.transparency.coerceIn(0.75f, 1f) * 255f).toInt()
        if (isMusic && isExpanded) {
            val deepTop = IslandDesignTokens.mixColor(IslandDesignTokens.AmoledBlack, IslandDesignTokens.DeepViolet, 0.58f)
            bgPaint.shader = LinearGradient(
                pillRect.left, pillRect.top, pillRect.right, pillRect.bottom,
                intArrayOf(
                    Color.argb(alpha, Color.red(deepTop), Color.green(deepTop), Color.blue(deepTop)),
                    Color.argb(alpha, 10, 7, 22),
                    Color.argb(alpha, 5, 5, 8)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        } else {
            val bgBase = if (config.themePresetId == "zevu") IslandDesignTokens.AmoledBlack else config.bgColorHex.toInt()
            val lift = (8 + (14f * config.blurIntensity).toInt()).coerceIn(6, 26)
            bgPaint.shader = LinearGradient(
                pillRect.left, pillRect.top, pillRect.left, pillRect.bottom,
                Color.argb(alpha, min(255, Color.red(bgBase) + lift), min(255, Color.green(bgBase) + lift), min(255, Color.blue(bgBase) + lift + 8)),
                Color.argb(alpha, Color.red(bgBase), Color.green(bgBase), Color.blue(bgBase)),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(pillRect, r, r, bgPaint)

        // 4. Inner Glass Specular Reflection + Touch Ripple
        val sheenH = (drawH * 0.24f).coerceAtMost(dpF(42f))
        sheenPaint.shader = LinearGradient(
            pillRect.left, pillRect.top, pillRect.left, pillRect.top + sheenH,
            Color.argb(if (isExpanded) 28 else 22, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        clipPath.reset()
        clipPath.addRoundRect(pillRect, r, r, Path.Direction.CW)
        val save = canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRect(pillRect.left, pillRect.top, pillRect.right, pillRect.top + sheenH, sheenPaint)

        if (rippleProgress < 1f) {
            val maxR = max(drawW, drawH) * 0.85f
            val curR = maxR * rippleProgress
            ripplePaint.shader = RadialGradient(
                rippleX, rippleY, curR.coerceAtLeast(1f),
                Color.argb(((1f - rippleProgress) * 78f).toInt().coerceIn(0, 78), Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(rippleX, rippleY, curR, ripplePaint)
        }
        canvas.restoreToCount(save)

        // 5. Glowing Animated Gradient Perimeter Border
        val strokePx = dpF(config.borderThicknessDp.coerceIn(0.4f, 2.5f))
        if (strokePx > 0.2f) {
            borderPaint.strokeWidth = strokePx * (if (isMusic && isExpanded) 1.35f else 1f)
            val cx = pillRect.centerX()
            val cy = pillRect.centerY()
            val second = if (isMusic) IslandDesignTokens.Lavender else IslandDesignTokens.Cyan
            val sweep = SweepGradient(
                cx, cy,
                intArrayOf(
                    Color.argb(if (isExpanded) 225 else 135, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Color.argb(if (isExpanded) 140 else 80, Color.red(second), Color.green(second), Color.blue(second)),
                    Color.argb(if (isExpanded) 55 else 35, 255, 255, 255),
                    Color.argb(if (isExpanded) 225 else 135, Color.red(accent), Color.green(accent), Color.blue(accent))
                ),
                floatArrayOf(0f, 0.35f, 0.7f, 1f)
            )
            sweepMatrix.setRotate(perimeterAngle, cx, cy)
            sweep.setLocalMatrix(sweepMatrix)
            borderPaint.shader = sweep
            canvas.drawRoundRect(pillRect, r, r, borderPaint)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val pad = glowMarginPx()
        val w = widthSpring.value.toInt().coerceAtLeast(dp(56f))
        val h = heightSpring.value.toInt().coerceAtLeast(dp(28f))
        val cx = (right - left) / 2
        collapsedHost.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
        collapsedHost.layout((cx - w / 2).coerceAtLeast(0), pad.coerceAtMost(((bottom - top) - h).coerceAtLeast(0)), (cx - w / 2).coerceAtLeast(0) + w, pad.coerceAtMost(((bottom - top) - h).coerceAtLeast(0)) + h)

        val expW = computeExpandedWidthPx()
        val expH = measuredExpandedHeightPx
        val el = (cx - expW / 2).coerceAtLeast(0)
        expandedHost.measure(MeasureSpec.makeMeasureSpec(expW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(expH, MeasureSpec.EXACTLY))
        expandedHost.layout(el, pad, el + expW, pad + expH)
    }

    private fun measureExpandedContent() {
        val expW = computeExpandedWidthPx()
        val maxH = maxExpandedHeightCeilingPx()
        expandedHost.measure(MeasureSpec.makeMeasureSpec(expW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
        measuredExpandedHeightPx = expandedHost.measuredHeight.coerceIn(dp(92f), maxH)
    }

    private fun retargetGeometry() {
        if (isExpanded) {
            expandSpring.retarget(1f)
            widthSpring.retarget(computeExpandedWidthPx().toFloat())
            heightSpring.retarget(measuredExpandedHeightPx.toFloat())
            radiusSpring.retarget(dpF(if (currentEvent?.type == EventType.MEDIA) 34f else config.cornerRadiusDp.coerceIn(22f, 34f)))
        } else {
            expandSpring.retarget(0f)
            val cw = computeCollapsedWidthPx().toFloat()
            val ch = dpF(config.pillHeightDp.coerceIn(30f, 46f))
            widthSpring.retarget(cw)
            heightSpring.retarget(ch)
            radiusSpring.retarget(ch / 2f)
        }
        startChoreographer()
    }

    private fun startChoreographer() {
        if (choreographerActive || !isScreenInteractive) return
        choreographerActive = true
        lastFrameNanos = 0L
        lastRenderedNanos = 0L
        fpsEngine.onFrameStart()
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun restartClockTicker() {
        mainHandler.removeCallbacks(clockTickRunnable)
        if (isScreenInteractive && isAttachedToWindow) {
            updateClockTexts()
            val delayMs = (1000L - (System.currentTimeMillis() % 1000L)).coerceIn(200L, 1000L)
            mainHandler.postDelayed(clockTickRunnable, delayMs)
        }
    }

    private fun updateClockTexts() {
        val str = ClockFormatter.formatTime(context, includeSeconds = config.showSecondsInClock, includePeriod = false)
        collapsedClockView?.text = str
        expandedClockView?.text = str
    }

    private fun computeCollapsedWidthPx(): Int {
        val ev = currentEvent
        val idleW = if (config.showClockInIdle && config.showSecondsInClock) dp(max(config.pillWidthDp, 146f))
        else dp(config.pillWidthDp.coerceIn(96f, 220f))
        val target = when (ev?.type) {
            EventType.MEDIA -> dp(if (secondaryEvent != null) 216f else 198f)
            EventType.CALL -> dp(210f)
            EventType.MESSAGE, EventType.NOTIFICATION -> dp(208f)
            EventType.CHARGING -> dp(148f)
            EventType.TIMER_ACTIVITY, EventType.ALARM_URGENT -> dp(156f)
            EventType.SYSTEM_STATUS -> dp(158f)
            else -> idleW
        }
        return min(target, (screenWidthPx * 0.86f).toInt())
    }

    private fun computeExpandedWidthPx(): Int {
        val isLandscape = screenWidthPx > screenHeightPx
        val ratio = when {
            isLandscape -> 0.54f
            currentEvent?.type == EventType.MEDIA -> 0.93f
            currentEvent?.type == EventType.CHARGING -> 0.84f
            currentEvent?.type == EventType.TIMER_ACTIVITY -> 0.88f
            else -> config.expandedWidthRatio.coerceIn(0.84f, 0.94f)
        }
        return (screenWidthPx * ratio).toInt().coerceIn(dp(270f), screenWidthPx - dp(16f))
    }

    private fun maxExpandedHeightCeilingPx(): Int {
        val isLandscape = screenWidthPx > screenHeightPx
        return if (isLandscape) (screenHeightPx * 0.72f).toInt()
        else (screenHeightPx * 0.36f).toInt().coerceAtLeast(dp(260f))
    }

    private fun glowMarginPx(): Int =
        if (config.glowIntensity > 0.05f || config.shadowIntensity > 0.05f) dp(if (config.reducedMotion) 4f else 14f)
        else dp(4f)

    private fun rebuildCollapsedContent() {
        collapsedHost.removeAllViews()
        val handle = CollapsedIsland.build(
            context = context,
            config = config,
            event = currentEvent,
            secondaryEvent = secondaryEvent,
            isDeviceLocked = isDeviceLocked,
            batteryPercent = systemMonitor.snapshot.value.batteryPercent
        )
        collapsedClockView = handle.liveClockView
        collapsedHost.addView(handle.view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun rebuildExpandedContent() {
        expandedHost.removeAllViews()
        expandedClockView = null

        val wrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        val ev = currentEvent
        val callbacks = IslandCallbacks(
            onCollapse = { setExpanded(false) },
            onDismissEvent = { id -> onDismissEvent(id) },
            onCycleEvent = { dir -> onCycleEvent(dir) },
            systemMonitor = systemMonitor,
            isLocked = isDeviceLocked
        )

        val mainView: View = when {
            ev == null -> {
                val (v, tv) = EventCapsules.buildContextualInfo(context, config, callbacks)
                expandedClockView = tv
                v
            }
            ev.type == EventType.MEDIA -> MusicIsland.build(context, ev, onCollapse = { setExpanded(false) })
            ev.type == EventType.CALL -> EventCapsules.buildCall(context, ev, config, callbacks)
            ev.type == EventType.CHARGING -> EventCapsules.buildCharging(context, ev)
            ev.isStopwatch -> EventCapsules.buildStopwatch(context, ev)
            ev.isDownload -> EventCapsules.buildTransfer(context, ev, callbacks)
            ev.extraBadge == "REC" -> EventCapsules.buildRecording(context, ev, callbacks)
            ev.type == EventType.TIMER_ACTIVITY || ev.type == EventType.ALARM_URGENT -> EventCapsules.buildTimer(context, ev, callbacks)
            ev.type == EventType.MESSAGE || ev.type == EventType.NOTIFICATION -> EventCapsules.buildNotification(context, ev, config, callbacks)
            ev.type == EventType.SYSTEM_STATUS -> EventCapsules.buildSystemStatus(context, ev, callbacks)
            else -> {
                val (v, tv) = EventCapsules.buildContextualInfo(context, config, callbacks)
                expandedClockView = tv
                v
            }
        }
        wrapper.addView(mainView)

        // Multi-Event Split Switcher Bar when 2+ events are active simultaneously!
        val sec = secondaryEvent
        if (ev != null && sec != null) {
            wrapper.addView(MultiEventIsland.buildSwitcherBar(context, ev, sec) { onCycleEvent(1) })
        }

        expandedHost.addView(wrapper)
    }

    private fun dp(value: Float): Int = dpF(value).toInt()
    private fun dpF(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)
}
