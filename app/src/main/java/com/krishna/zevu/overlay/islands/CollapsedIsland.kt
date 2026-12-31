package com.krishna.zevu.overlay.islands

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.krishna.zevu.R
import com.krishna.zevu.core.ClockFormatter
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.overlay.EqualizerView
import com.krishna.zevu.overlay.islands.IslandDesignTokens.dp
import com.krishna.zevu.overlay.islands.IslandDesignTokens.dpF
import com.krishna.zevu.overlay.islands.IslandDesignTokens.icon
import com.krishna.zevu.overlay.islands.IslandDesignTokens.label

class CollapsedHandle(
    val view: LinearLayout,
    val liveClockView: TextView?
)

/**
 * Minimal, organic CollapsedIsland pill component.
 * Shows strictly:
 * - Idle: tiny ZEVU geometric mark + live seconds clock (no weather, date, or buttons!)
 * - Active Event: contextual compact leading icon/artwork + brief label + micro indicator
 */
object CollapsedIsland {

    fun build(
        context: Context,
        config: IslandConfig,
        event: IslandEvent?,
        secondaryEvent: IslandEvent?,
        isDeviceLocked: Boolean,
        batteryPercent: Int
    ): CollapsedHandle {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(12f), 0, context.dp(12f), 0)
        }

        val textPrimary = config.textColorHex.toInt()
        val accent = ((event?.dominantColorHex ?: event?.accentHex) ?: IslandDesignTokens.ElectricPurple.toLong()).toInt()

        if (event == null) {
            if (config.showZevuMarkInIdle) {
                row.addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_zevu_brand_mark)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    layoutParams = LinearLayout.LayoutParams(context.dp(15f), context.dp(15f)).apply {
                        marginEnd = context.dp(7f)
                    }
                })
            }
            var clockTv: TextView? = null
            if (config.showClockInIdle) {
                clockTv = label(
                    context,
                    ClockFormatter.formatTime(context, includeSeconds = config.showSecondsInClock, includePeriod = false),
                    11.5f,
                    textPrimary,
                    medium = true,
                    tabular = true
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                row.addView(clockTv)
            } else if (config.showZevuMarkInIdle) {
                row.addView(label(context, "ZEVU", 10.5f, textPrimary, bold = true).apply {
                    letterSpacing = 0.16f
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
            }
            if (config.showBatteryInIdle && !config.showClockInIdle) {
                row.addView(label(context, "$batteryPercent%", 11f, IslandDesignTokens.Emerald, bold = true, tabular = true))
            }
            return CollapsedHandle(row, clockTv)
        }

        // Active Event compact capsule
        val leadingBmp = event.artwork ?: event.appIcon
        if (leadingBmp != null) {
            row.addView(ImageView(context).apply {
                setImageBitmap(leadingBmp)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = GradientDrawable().apply { cornerRadius = context.dpF(99f) }
                layoutParams = LinearLayout.LayoutParams(context.dp(22f), context.dp(22f)).apply {
                    marginEnd = context.dp(8f)
                }
            })
        } else {
            val iconRes = when {
                event.type == EventType.CHARGING -> R.drawable.ic_zevu_bolt
                event.type == EventType.TIMER_ACTIVITY -> R.drawable.ic_zevu_timer
                event.isDownload -> R.drawable.ic_zevu_download
                event.type == EventType.SYSTEM_STATUS && event.id == "zevu_torch" -> R.drawable.ic_zevu_torch
                else -> 0
            }
            if (iconRes != 0) {
                row.addView(icon(context, iconRes, 15f, accent).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(7f)
                })
            } else {
                row.addView(View(context).apply {
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
                    layoutParams = LinearLayout.LayoutParams(context.dp(8f), context.dp(8f)).apply {
                        marginEnd = context.dp(8f)
                    }
                })
            }
        }

        val summary = when {
            event.type == EventType.MEDIA -> event.title
            event.type == EventType.CHARGING -> "${event.batteryPercent ?: 0}%"
            event.type == EventType.TIMER_ACTIVITY -> event.subtitle.ifBlank { event.title }
            event.type == EventType.CALL && !isDeviceLocked -> event.title
            event.type == EventType.CALL -> "Call"
            isDeviceLocked && (event.type == EventType.MESSAGE || event.type == EventType.NOTIFICATION) ->
                event.appName.ifBlank { "Alert" }
            else -> event.title
        }
        row.addView(label(context, summary, 11.5f, textPrimary, medium = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })

        // Right-side contextual micro-indicator
        when {
            event.type == EventType.MEDIA -> {
                row.addView(EqualizerView(context).apply {
                    setBarColor(if (event.dominantColorHex != null) accent else IslandDesignTokens.Lavender)
                    setPlaying(event.isPlaying)
                    layoutParams = LinearLayout.LayoutParams(context.dp(20f), context.dp(14f)).apply {
                        marginStart = context.dp(6f)
                    }
                })
            }
            event.type == EventType.CHARGING -> {
                row.addView(label(context, "⚡", 10.5f, IslandDesignTokens.Emerald, bold = true).apply {
                    setPadding(context.dp(4f), 0, 0, 0)
                })
            }
            secondaryEvent != null -> {
                val sColor = ((secondaryEvent.dominantColorHex ?: secondaryEvent.accentHex)).toInt()
                row.addView(View(context).apply {
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(sColor) }
                    layoutParams = LinearLayout.LayoutParams(context.dp(7f), context.dp(7f)).apply {
                        marginStart = context.dp(7f)
                    }
                })
            }
            event.extraBadge.isNotBlank() -> {
                row.addView(label(context, event.extraBadge, 10f, accent, bold = true, tabular = true).apply {
                    setPadding(context.dp(6f), 0, 0, 0)
                })
            }
        }
        return CollapsedHandle(row, null)
    }
}
