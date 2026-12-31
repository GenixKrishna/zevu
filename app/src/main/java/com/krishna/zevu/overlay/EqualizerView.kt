package com.krishna.zevu.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.Choreographer
import android.view.View
import kotlin.math.sin

/**
 * Hardware-accelerated 4-bar live audio equalizer.
 * Completely stops Choreographer ticks when paused or detached (zero idle CPU overhead).
 */
class EqualizerView(context: Context) : View(context) {

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val barRect = RectF()
    private var playing = false
    private var phase = 0f
    private var lastNanos = 0L
    private var running = false

    private val freqs = floatArrayOf(5.8f, 7.6f, 6.4f, 8.2f)
    private val offsets = floatArrayOf(0f, 1.3f, 2.7f, 0.8f)

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running || !playing) {
                running = false
                lastNanos = 0L
                return
            }
            val dt = if (lastNanos == 0L) 0.016f
            else ((frameTimeNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNanos = frameTimeNanos
            phase += dt
            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun setBarColor(color: Int) {
        barPaint.color = color
        invalidate()
    }

    fun setPlaying(active: Boolean) {
        if (playing == active) return
        playing = active
        if (active && isAttachedToWindow) startLoop()
        else {
            running = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (playing) startLoop()
    }

    override fun onDetachedFromWindow() {
        running = false
        lastNanos = 0L
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        super.onDetachedFromWindow()
    }

    private fun startLoop() {
        if (running) return
        running = true
        lastNanos = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onDraw(canvas: Canvas) {
        val count = 4
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val gap = w * 0.14f
        val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(2f)
        val radius = barW / 2f
        val minH = h * 0.24f

        for (i in 0 until count) {
            val frac = if (playing) {
                val wave = 0.5f + 0.5f * sin(phase * freqs[i] + offsets[i])
                0.24f + 0.72f * wave
            } else {
                when (i) {
                    1 -> 0.42f
                    2 -> 0.34f
                    else -> 0.22f
                }
            }
            val barH = (h * frac).coerceAtLeast(minH)
            val left = i * (barW + gap)
            val top = (h - barH) / 2f
            barRect.set(left, top, left + barW, top + barH)
            canvas.drawRoundRect(barRect, radius, radius, barPaint)
        }
    }
}
