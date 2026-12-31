package com.krishna.zevu.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.krishna.zevu.core.ClockFormatter
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.integrations.SystemEventMonitor
import com.krishna.zevu.motion.AdaptiveFpsEngine
import com.krishna.zevu.motion.SpringValue
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * ZEVU v1.1.0 — Liquid Glass hardware-accelerated Dynamic Island overlay view.
 *
 * Key upgrades:
 * - Intelligent content-aware expanded height (zero excess empty black space!)
 * - Layered Liquid Glass surface: translucent AMOLED base, top specular glass sheen,
 *   soft gradient edge illumination, ambient glow halo, and expanding radial ripple feedback
 * - Live hardware 4-bar EqualizerView inside the collapsed pill while music plays
 * - Device-aware 12h / 24h clock via `ClockFormatter`
 * - Choreographer-synced Rust spring motion (stops completely when settled/idle)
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
    private var totalEventCount: Int = 0
    private var screenWidthPx: Int = resources.displayMetrics.widthPixels
    private var screenHeightPx: Int = resources.displayMetrics.heightPixels
    private var isExpanded: Boolean = false
    private var measuredExpandedHeightPx: Int = dp(180f)

    // Spring-driven morph state
    private val expandSpring = SpringValue(0f)
    private val widthSpring = SpringValue(dpF(136f))
    private val heightSpring = SpringValue(dpF(36f))
    private val radiusSpring = SpringValue(dpF(18f))

    // Paints
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pillRect = RectF()
    private val clipPath = Path()

    // Touch liquid ripple state
    private var rippleX = 0f
    private var rippleY = 0f
    private var rippleProgress = 1f // 1f = finished

    // Child containers
    private val collapsedContainer = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12f), 0, dp(12f), 0)
    }
    private val expandedContainer = FrameLayout(context).apply {
        visibility = View.GONE
        alpha = 0f
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var choreographerActive = false
    private var lastFrameNanos = 0L
    private var lastEventId: String? = null
    private var breathPhase = 0f

    private val autoCollapseRunnable = Runnable {
        if (isExpanded && currentEvent?.type != EventType.CALL) {
            setExpanded(false)
        }
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!choreographerActive) return
            val dtSec = if (lastFrameNanos == 0L) {
                1f / fpsEngine.targetRefreshRateHz().coerceAtLeast(30f)
            } else {
                ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            }
            lastFrameNanos = frameTimeNanos
            fpsEngine.recordFrameTimestamp(frameTimeNanos)

            val eventType = currentEvent?.type ?: EventType.IDLE
            val profile = SpringValue.profileFor(eventType, isExpanded, config)
            val e = expandSpring.step(profile.stiffness, profile.dampingRatio, dtSec, 0.002f)
            val w = widthSpring.step(profile.stiffness, profile.dampingRatio, dtSec, 0.5f)
            val h = heightSpring.step(profile.stiffness, profile.dampingRatio, dtSec, 0.5f)
            val r = radiusSpring.step(profile.stiffness * 1.05f, profile.dampingRatio, dtSec, 0.4f)

            val diag = fpsEngine.diagnostics.value
            if (diag.effectTier > 0 && !config.reducedMotion) {
                breathPhase += dtSec * 1.8f
            }
            if (rippleProgress < 1f) {
                rippleProgress = (rippleProgress + dtSec * 3.1f).coerceAtMost(1f)
            }

            val padGlow = glowMarginPx()
            val totalW = (w + padGlow * 2f).toInt().coerceAtLeast(dp(64f))
            val totalH = (h + padGlow * 2f).toInt().coerceAtLeast(dp(30f))
            onBoundsChanged(totalW, totalH, 0, 0)

            // Crossfade + subtle vertical slide + blur-to-sharp reveal
            val collapsedAlpha = (1f - (e * 2.4f)).coerceIn(0f, 1f)
            collapsedContainer.alpha = collapsedAlpha
            collapsedContainer.visibility = if (collapsedAlpha > 0.02f) View.VISIBLE else View.GONE

            val expandedAlpha = ((e - 0.16f) / 0.84f).coerceIn(0f, 1f)
            expandedContainer.alpha = expandedAlpha
            expandedContainer.visibility = if (expandedAlpha > 0.01f) View.VISIBLE else View.GONE
            val scaleLerp = 0.94f + 0.06f * expandedAlpha
            expandedContainer.scaleX = scaleLerp
            expandedContainer.scaleY = scaleLerp
            expandedContainer.translationY = (1f - expandedAlpha) * -dpF(8f)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                config.blurTransitions &&
                !config.reducedMotion &&
                diag.recommendedBlurScale > 0.05f
            ) {
                val blurPx = ((1f - expandedAlpha) * 16f * diag.recommendedBlurScale).coerceIn(0f, 20f)
                expandedContainer.setRenderEffect(
                    if (blurPx > 0.8f && expandedContainer.visibility == View.VISIBLE) {
                        RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                    } else null
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                expandedContainer.setRenderEffect(null)
            }

            invalidate()

            val allSettled = expandSpring.isSettled && widthSpring.isSettled &&
                heightSpring.isSettled && radiusSpring.isSettled && rippleProgress >= 1f
            if (allSettled) {
                choreographerActive = false
                lastFrameNanos = 0L
                fpsEngine.onAnimationIdle()
                if (!isExpanded) {
                    expandedContainer.visibility = View.GONE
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

        override fun onFling(
            e1: MotionEvent?,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            val dx = e2.x - (e1?.x ?: e2.x)
            val dy = e2.y - (e1?.y ?: e2.y)
            if (abs(dx) > abs(dy) && abs(dx) > dp(42f) && config.swipeToSwitch && totalEventCount > 1) {
                if (config.hapticFeedback) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCycleEvent(if (dx < 0) 1 else -1)
                return true
            }
            if (dy < -dp(36f) && abs(velocityY) > 250f) {
                if (isExpanded) {
                    setExpanded(false)
                    return true
                } else if (config.swipeToDismiss && currentEvent != null) {
                    onDismissEvent(currentEvent!!.id)
                    return true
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

        addView(collapsedContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
            gravity = Gravity.CENTER
        })
        addView(expandedContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
            gravity = Gravity.CENTER
        })
        rebuildCollapsedContent()
    }

    fun updateScreenSize(widthPx: Int, heightPx: Int) {
        screenWidthPx = widthPx.coerceAtLeast(320)
        screenHeightPx = heightPx.coerceAtLeast(480)
        if (isExpanded) measureExpandedContent()
        retargetGeometry()
    }

    fun applyConfig(newConfig: IslandConfig) {
        config = newConfig
        rebuildCollapsedContent()
        if (isExpanded) {
            rebuildExpandedContent()
            measureExpandedContent()
        }
        retargetGeometry()
        invalidate()
    }

    fun showEvent(event: IslandEvent?, count: Int) {
        val prevId = lastEventId
        currentEvent = event
        totalEventCount = count
        lastEventId = event?.id

        rebuildCollapsedContent()
        if (isExpanded) {
            rebuildExpandedContent()
            measureExpandedContent()
        } else if (event != null && event.id != prevId && (event.urgent || event.type == EventType.CHARGING)) {
            val targetW = computeCollapsedWidthPx()
            widthSpring.snapTo(targetW + dpF(16f) * config.morphIntensity)
            startChoreographer()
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
            if (config.autoCollapseSec > 0 && currentEvent?.type != EventType.CALL) {
                mainHandler.postDelayed(autoCollapseRunnable, config.autoCollapseSec * 1000L)
            }
        }
        retargetGeometry()
    }

    fun release() {
        choreographerActive = false
        mainHandler.removeCallbacks(autoCollapseRunnable)
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = !isExpanded

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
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
                        lastRawX = event.rawX
                        lastRawY = event.rawY
                        val pad = glowMarginPx()
                        onBoundsChanged(
                            (widthSpring.value + pad * 2f).toInt(),
                            (heightSpring.value + pad * 2f).toInt(),
                            stepX,
                            stepY
                        )
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> isDragging = false
        }
        return true
    }

    private fun triggerRipple(x: Float, y: Float) {
        if (config.reducedMotion) return
        rippleX = x
        rippleY = y
        rippleProgress = 0f
        startChoreographer()
    }

    override fun onDraw(canvas: Canvas) {
        val pad = glowMarginPx().toFloat()
        val w = widthSpring.value.coerceAtLeast(dpF(56f))
        val h = heightSpring.value.coerceAtLeast(dpF(28f))

        // Organic liquid stretch proportional to spring velocity
        val stretch = if (!config.reducedMotion) {
            (widthSpring.velocity / 5200f).coerceIn(-0.045f, 0.045f) * config.morphIntensity
        } else 0f
        val drawW = (w * (1f + stretch)).coerceAtLeast(dpF(52f))
        val drawH = (h * (1f - stretch * 0.4f)).coerceAtLeast(dpF(26f))
        val left = (width - drawW) / 2f
        val top = pad.coerceAtMost((height - drawH).coerceAtLeast(0f))
        pillRect.set(left, top, left + drawW, top + drawH)

        val r = min(radiusSpring.value, min(drawW, drawH) / 2f)
        val accent = (currentEvent?.accentHex ?: config.accentColorHex).toInt()
        val diag = fpsEngine.diagnostics.value
        val allowGlow = config.glowIntensity > 0.05f && diag.effectTier > 0 && !config.reducedMotion

        // 1. Restrained ambient glow halo
        if (allowGlow) {
            val breath = 0.92f + 0.08f * sin(breathPhase)
            val glowAlpha = ((if (isExpanded) 72 else 40) * config.glowIntensity * diag.recommendedBlurScale * breath)
                .toInt().coerceIn(0, 120)
            glowPaint.color = Color.argb(glowAlpha, Color.red(accent), Color.green(accent), Color.blue(accent))
            val grow = dpF(if (isExpanded) 9f else 4.5f) * config.glowIntensity
            val glowRect = RectF(
                pillRect.left - grow * 0.65f,
                pillRect.top - grow * 0.4f,
                pillRect.right + grow * 0.65f,
                pillRect.bottom + grow * 0.85f
            )
            canvas.drawRoundRect(glowRect, r + grow * 0.5f, r + grow * 0.5f, glowPaint)
        }

        // 2. Layered Liquid Glass base gradient
        val bgBase = config.bgColorHex.toInt()
        val bgAlpha = (config.transparency.coerceIn(0.68f, 1f) * 255f).toInt()
        val topGlass = Color.argb(
            bgAlpha,
            min(255, Color.red(bgBase) + 14),
            min(255, Color.green(bgBase) + 17),
            min(255, Color.blue(bgBase) + 26)
        )
        val botGlass = Color.argb(bgAlpha, Color.red(bgBase), Color.green(bgBase), Color.blue(bgBase))
        bgPaint.shader = LinearGradient(
            pillRect.left, pillRect.top, pillRect.left, pillRect.bottom,
            topGlass, botGlass, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(pillRect, r, r, bgPaint)

        // 3. Top Liquid Glass specular inner highlight sheen
        val sheenH = (drawH * 0.30f).coerceAtMost(dpF(54f))
        sheenPaint.shader = LinearGradient(
            pillRect.left, pillRect.top, pillRect.left, pillRect.top + sheenH,
            Color.argb(if (isExpanded) 28 else 22, 255, 255, 255),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        clipPath.reset()
        clipPath.addRoundRect(pillRect, r, r, Path.Direction.CW)
        val save = canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRect(pillRect.left, pillRect.top, pillRect.right, pillRect.top + sheenH, sheenPaint)

        // 4. Radial liquid ripple wave on interaction
        if (rippleProgress < 1f) {
            val maxR = max(drawW, drawH) * 0.85f
            val curR = maxR * rippleProgress
            val ripAlpha = ((1f - rippleProgress) * 75f).toInt().coerceIn(0, 75)
            ripplePaint.shader = RadialGradient(
                rippleX, rippleY, curR.coerceAtLeast(1f),
                Color.argb(ripAlpha, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(rippleX, rippleY, curR, ripplePaint)
        }
        canvas.restoreToCount(save)

        // 5. Fine gradient edge illumination (Violet → subtle White → Cyan)
        val strokePx = dpF(config.borderThicknessDp.coerceIn(0f, 2.5f))
        if (strokePx > 0.2f) {
            borderPaint.strokeWidth = strokePx
            val secondary = Color.parseColor("#36D9FF")
            val edgeAlpha = if (isExpanded) 195 else 125
            borderPaint.shader = LinearGradient(
                pillRect.left, pillRect.top, pillRect.right, pillRect.bottom,
                intArrayOf(
                    Color.argb(edgeAlpha, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Color.argb((edgeAlpha * 0.42f).toInt(), 255, 255, 255),
                    Color.argb((edgeAlpha * 0.78f).toInt(), Color.red(secondary), Color.green(secondary), Color.blue(secondary))
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(pillRect, r, r, borderPaint)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val pad = glowMarginPx()
        val w = widthSpring.value.toInt().coerceAtLeast(dp(56f))
        val h = heightSpring.value.toInt().coerceAtLeast(dp(28f))
        val cx = (right - left) / 2
        val cl = (cx - w / 2).coerceAtLeast(0)
        val ct = pad.coerceAtMost(((bottom - top) - h).coerceAtLeast(0))
        collapsedContainer.measure(
            MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
        )
        collapsedContainer.layout(cl, ct, cl + w, ct + h)

        val expW = computeExpandedWidthPx()
        val expH = measuredExpandedHeightPx
        val el = (cx - expW / 2).coerceAtLeast(0)
        expandedContainer.measure(
            MeasureSpec.makeMeasureSpec(expW, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(expH, MeasureSpec.EXACTLY)
        )
        expandedContainer.layout(el, pad, el + expW, pad + expH)
    }

    /**
     * Measures expanded panel tightly around its real content (AT_MOST ceiling = ~35% screen height)
     * so there is ZERO oversized empty black rectangle!
     */
    private fun measureExpandedContent() {
        val expW = computeExpandedWidthPx()
        val maxH = maxExpandedHeightCeilingPx()
        expandedContainer.measure(
            MeasureSpec.makeMeasureSpec(expW, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST)
        )
        measuredExpandedHeightPx = expandedContainer.measuredHeight.coerceIn(dp(116f), maxH)
    }

    private fun retargetGeometry() {
        if (isExpanded) {
            expandSpring.retarget(1f)
            widthSpring.retarget(computeExpandedWidthPx().toFloat())
            heightSpring.retarget(measuredExpandedHeightPx.toFloat())
            radiusSpring.retarget(dpF(config.cornerRadiusDp.coerceIn(20f, 34f)))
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
        if (choreographerActive) return
        choreographerActive = true
        lastFrameNanos = 0L
        fpsEngine.onFrameStart()
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun computeCollapsedWidthPx(): Int {
        val ev = currentEvent
        val base = dp(config.pillWidthDp.coerceIn(96f, 230f))
        val target = when (ev?.type) {
            EventType.MEDIA -> dp(204f)
            EventType.CALL -> dp(216f)
            EventType.MESSAGE, EventType.NOTIFICATION -> dp(210f)
            EventType.CHARGING -> dp(168f)
            EventType.TIMER_ACTIVITY, EventType.ALARM_URGENT -> dp(170f)
            EventType.SYSTEM_STATUS -> dp(166f)
            else -> base
        }
        return min(target, (screenWidthPx * 0.84f).toInt())
    }

    private fun computeExpandedWidthPx(): Int {
        val isLandscape = screenWidthPx > screenHeightPx
        val ratio = if (isLandscape) 0.56f else config.expandedWidthRatio.coerceIn(0.80f, 0.95f)
        return (screenWidthPx * ratio).toInt().coerceIn(dp(280f), screenWidthPx - dp(16f))
    }

    private fun maxExpandedHeightCeilingPx(): Int {
        val isLandscape = screenWidthPx > screenHeightPx
        return if (isLandscape) {
            (screenHeightPx * 0.68f).toInt()
        } else {
            // Respect 25–35% usable height ceiling — tight content-aware wrap inside this bound
            (screenHeightPx * config.expandedHeightRatio.coerceIn(0.28f, 0.36f)).toInt()
                .coerceAtLeast(dp(250f))
        }
    }

    private fun glowMarginPx(): Int =
        if (config.glowIntensity > 0.05f && !config.reducedMotion) dp(12f) else dp(4f)

    private fun rebuildCollapsedContent() {
        collapsedContainer.removeAllViews()
        val ev = currentEvent
        val accent = (ev?.accentHex ?: config.accentColorHex).toInt()
        val textPrimary = config.textColorHex.toInt()

        if (ev == null) {
            if (config.showZevuMarkInIdle) {
                collapsedContainer.addView(makeDot(accent, 7f))
                collapsedContainer.addView(makeLabel("ZEVU", 11f, textPrimary, bold = true).apply {
                    letterSpacing = 0.14f
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
            } else {
                collapsedContainer.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })
            }
            if (config.showClockInIdle) {
                val timeStr = ClockFormatter.formatTime(context, includePeriod = false)
                collapsedContainer.addView(makeLabel(timeStr, 11f, Color.parseColor("#A0A7B5"), tabular = true))
            } else if (config.showBatteryInIdle) {
                val batt = systemMonitor.snapshot.value.batteryPercent
                collapsedContainer.addView(makeLabel("$batt%", 11f, Color.parseColor("#35E6A5"), tabular = true))
            }
            return
        }

        if (ev.artwork != null) {
            collapsedContainer.addView(ImageView(context).apply {
                setImageBitmap(ev.artwork)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)).apply { marginEnd = dp(8f) }
                background = GradientDrawable().apply { cornerRadius = dpF(99f) }
            })
        } else {
            collapsedContainer.addView(makeDot(accent, 8f))
        }

        val summary = when (ev.type) {
            EventType.MEDIA -> ev.title
            EventType.CHARGING -> "${ev.title} ${ev.batteryPercent ?: ""}%"
            EventType.TIMER_ACTIVITY -> ev.subtitle.ifBlank { ev.title }
            else -> ev.title
        }
        collapsedContainer.addView(makeLabel(summary, 11.5f, textPrimary, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })

        // Real animated equalizer in collapsed pill for active music!
        if (ev.type == EventType.MEDIA) {
            collapsedContainer.addView(EqualizerView(context).apply {
                setBarColor(accent)
                setPlaying(ev.isPlaying)
                layoutParams = LinearLayout.LayoutParams(dp(18f), dp(14f)).apply { marginStart = dp(6f) }
            })
        } else {
            val trailing = when {
                ev.extraBadge.isNotBlank() -> ev.extraBadge
                totalEventCount > 1 -> "+${totalEventCount - 1}"
                else -> ""
            }
            if (trailing.isNotBlank()) {
                collapsedContainer.addView(makeLabel(trailing, 10.5f, accent, bold = true, tabular = true).apply {
                    setPadding(dp(6f), 0, 0, 0)
                })
            }
        }
    }

    private fun rebuildExpandedContent() {
        expandedContainer.removeAllViews()
        val panel = IslandPanelBuilders.buildExpandedPanel(
            context = context,
            event = currentEvent,
            eventCount = totalEventCount,
            config = config,
            callbacks = PanelCallbacks(
                onCollapse = { setExpanded(false) },
                onDismissEvent = { id -> onDismissEvent(id) },
                onPinToggle = { id -> onPinToggle(id) },
                onCycleEvent = { dir -> onCycleEvent(dir) },
                systemMonitor = systemMonitor
            )
        )
        expandedContainer.addView(panel)
    }

    private fun makeDot(color: Int, sizeDp: Float): View = View(context).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { marginEnd = dp(8f) }
    }

    private fun makeLabel(
        text: String,
        sp: Float,
        color: Int,
        bold: Boolean = false,
        tabular: Boolean = false
    ): TextView = TextView(context).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.NORMAL) else Typeface.SANS_SERIF
        if (tabular) fontFeatureSettings = "tnum"
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
        includeFontPadding = false
    }

    private fun dp(value: Float): Int = dpF(value).toInt()
    private fun dpF(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)
}
