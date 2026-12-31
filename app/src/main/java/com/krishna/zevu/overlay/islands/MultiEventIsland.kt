package com.krishna.zevu.overlay.islands

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import com.krishna.zevu.R
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.overlay.EqualizerView
import com.krishna.zevu.overlay.islands.IslandDesignTokens.dp
import com.krishna.zevu.overlay.islands.IslandDesignTokens.dpF

/**
 * MultiEventIsland — Displays two simultaneous live activities as a compact
 * split capsule bar (e.g. Music + Timer or Music + Notification).
 * Tap the secondary pill to immediately swap it to primary!
 */
object MultiEventIsland {

    fun buildSwitcherBar(
        context: Context,
        primary: IslandEvent,
        secondary: IslandEvent,
        onSwapToSecondary: () -> Unit
    ): View {
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(14f), 0, context.dp(14f), context.dp(10f))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val pAccent = ((primary.dominantColorHex ?: primary.accentHex)).toInt()
        val sAccent = ((secondary.dominantColorHex ?: secondary.accentHex)).toInt()

        // Active pill summary chip
        val leftChip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = IslandDesignTokens.glassPill(
                context,
                Color.argb(46, Color.red(pAccent), Color.green(pAccent), Color.blue(pAccent)),
                99f,
                Color.argb(115, Color.red(pAccent), Color.green(pAccent), Color.blue(pAccent))
            )
            setPadding(context.dp(9f), context.dp(5f), context.dp(10f), context.dp(5f))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = context.dp(6f)
            }
        }
        leftChip.addView(miniBadgeIcon(context, primary, pAccent))
        leftChip.addView(IslandDesignTokens.label(context, primary.type.label, 10f, IslandDesignTokens.TextPrimary, bold = true).apply {
            setPadding(context.dp(6f), 0, 0, 0)
        })
        bar.addView(leftChip)

        // Secondary interactive chip — tap to switch immediately!
        val rightChip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = IslandDesignTokens.ripple(
                IslandDesignTokens.glassPill(
                    context,
                    Color.argb(30, 255, 255, 255),
                    99f,
                    Color.argb(85, Color.red(sAccent), Color.green(sAccent), Color.blue(sAccent))
                )
            )
            isClickable = true
            isFocusable = true
            setPadding(context.dp(9f), context.dp(5f), context.dp(10f), context.dp(5f))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = context.dp(6f)
            }
            setOnClickListener { onSwapToSecondary() }
        }
        rightChip.addView(miniBadgeIcon(context, secondary, sAccent))
        rightChip.addView(
            IslandDesignTokens.label(
                context,
                when (secondary.type) {
                    EventType.TIMER_ACTIVITY -> secondary.subtitle.ifBlank { secondary.title }
                    EventType.CHARGING -> "${secondary.batteryPercent ?: 0}%"
                    else -> secondary.title
                },
                10f, sAccent, medium = true, tabular = true
            ).apply { setPadding(context.dp(6f), 0, 0, 0) }
        )
        bar.addView(rightChip)
        return bar
    }

    private fun miniBadgeIcon(context: Context, event: IslandEvent, accent: Int): View {
        val bmp = event.artwork ?: event.appIcon
        if (bmp != null) {
            return ImageView(context).apply {
                setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = GradientDrawable().apply { cornerRadius = context.dpF(99f) }
                layoutParams = LinearLayout.LayoutParams(context.dp(15f), context.dp(15f))
            }
        }
        if (event.type == EventType.MEDIA) {
            return EqualizerView(context).apply {
                setBarColor(accent)
                setPlaying(event.isPlaying)
                layoutParams = LinearLayout.LayoutParams(context.dp(14f), context.dp(11f))
            }
        }
        val res = when {
            event.type == EventType.CHARGING -> R.drawable.ic_zevu_bolt
            event.type == EventType.TIMER_ACTIVITY -> R.drawable.ic_zevu_timer
            event.isDownload -> R.drawable.ic_zevu_download
            else -> 0
        }
        return if (res != 0) {
            IslandDesignTokens.icon(context, res, 13f, accent)
        } else {
            View(context).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
                layoutParams = LinearLayout.LayoutParams(context.dp(7f), context.dp(7f))
            }
        }
    }
}
