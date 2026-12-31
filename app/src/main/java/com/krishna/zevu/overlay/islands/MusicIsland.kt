package com.krishna.zevu.overlay.islands

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import com.krishna.zevu.R
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.integrations.MediaSessionMonitor
import com.krishna.zevu.overlay.EqualizerView
import com.krishna.zevu.overlay.islands.IslandDesignTokens.dp
import com.krishna.zevu.overlay.islands.IslandDesignTokens.dpF

/**
 * Priority Hero Component — MusicIsland (v2.0.0 Reference-Driven Composition).
 *
 * Layout:
 * - TOP: Large prominent rounded album artwork (left, 72dp) + Song title + Artist + App badge + Animated Waveform (right)
 * - MIDDLE: Elapsed time — sleek glowing seek/progress bar — Total duration
 * - BOTTOM: Spacious centered transport controls: [Shuffle] Prev  [Play/Pause]  Next [Repeat]
 *
 * Aesthetic: Deep AMOLED black & dark violet base, subtle album-art ambient illumination,
 * zero generic dashboard buttons or clutter. Preserves 100% of real MediaSession functionality.
 */
object MusicIsland {

    fun build(
        context: Context,
        event: IslandEvent,
        onCollapse: () -> Unit
    ): View {
        val artAccent = (event.dominantColorHex ?: IslandDesignTokens.ElectricPurple.toLong()).toInt()
        val purpleGlow = IslandDesignTokens.mixColor(IslandDesignTokens.ElectricPurple, artAccent, 0.45f)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val px = context.dp(18f)
            setPadding(px, context.dp(16f), px, context.dp(13f))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // ── TOP SECTION: Large Album Art | Title & Artist & App | Waveform ────────
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(16f) }
        }

        // Artwork frame with small real music app badge in bottom-right corner
        val artFrame = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(context.dp(72f), context.dp(72f)).apply {
                marginEnd = context.dp(15f)
            }
        }
        artFrame.addView(ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = GradientDrawable().apply {
                cornerRadius = context.dpF(18f)
                setColor(Color.parseColor("#1D1438"))
                setStroke(context.dp(1f), Color.argb(80, 255, 255, 255))
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            if (event.artwork != null) {
                setImageBitmap(event.artwork)
            } else {
                setImageResource(R.drawable.ic_zevu_play)
                imageTintList = ColorStateList.valueOf(IslandDesignTokens.Lavender)
                setPadding(context.dp(20f), context.dp(20f), context.dp(20f), context.dp(20f))
            }
            setOnClickListener {
                MediaSessionMonitor.openActiveMediaApp(context)
                onCollapse()
            }
        })
        if (event.appIcon != null) {
            artFrame.addView(ImageView(context).apply {
                setImageBitmap(event.appIcon)
                clipToOutline = true
                background = IslandDesignTokens.glassCircle(context, Color.parseColor("#0B0A14"), Color.argb(120, 255, 255, 255), 1f)
                setPadding(context.dp(1.5f), context.dp(1.5f), context.dp(1.5f), context.dp(1.5f))
                layoutParams = FrameLayout.LayoutParams(context.dp(20f), context.dp(20f)).apply {
                    gravity = Gravity.BOTTOM or Gravity.END
                    bottomMargin = context.dp(2f)
                    marginEnd = context.dp(2f)
                }
            })
        }
        topRow.addView(artFrame)

        // Track metadata
        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        meta.addView(
            IslandDesignTokens.label(
                context,
                event.title,
                17.5f,
                IslandDesignTokens.TextPrimary,
                bold = true,
                maxLines = 1
            )
        )
        meta.addView(
            IslandDesignTokens.label(
                context,
                event.subtitle,
                13.5f,
                IslandDesignTokens.Lavender,
                medium = true,
                maxLines = 1
            ).apply {
                setPadding(0, context.dp(3f), 0, 0)
            }
        )
        if (event.appName.isNotBlank()) {
            meta.addView(
                IslandDesignTokens.label(
                    context,
                    if (event.isPlaying) event.appName else "${event.appName} · Paused",
                    10.5f,
                    IslandDesignTokens.TextSecondary,
                    maxLines = 1
                ).apply {
                    setPadding(0, context.dp(4f), 0, 0)
                }
            )
        }
        topRow.addView(meta)

        // Right-aligned live animated waveform/equalizer
        topRow.addView(EqualizerView(context).apply {
            setBarColor(purpleGlow)
            setPlaying(event.isPlaying)
            layoutParams = LinearLayout.LayoutParams(context.dp(28f), context.dp(24f)).apply {
                marginStart = context.dp(10f)
            }
        })
        root.addView(topRow)

        // ── MIDDLE SECTION: Elapsed — Smooth Glowing Progress Bar — Duration ─────
        val duration = event.durationMs
        if (duration > 0L) {
            val seekRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = context.dp(14f) }
            }
            seekRow.addView(
                IslandDesignTokens.label(
                    context,
                    RustBridge.formatDuration(event.positionMs),
                    11f,
                    IslandDesignTokens.TextSecondary,
                    tabular = true
                )
            )
            seekRow.addView(SeekBar(context).apply {
                max = 1000
                progress = ((event.positionMs.toFloat() / duration.toFloat()) * 1000f).toInt().coerceIn(0, 1000)
                isEnabled = event.canSeek
                progressTintList = ColorStateList.valueOf(purpleGlow)
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                progressBackgroundTintList = ColorStateList.valueOf(Color.argb(56, 255, 255, 255))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = context.dp(8f)
                    marginEnd = context.dp(8f)
                }
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {}
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {
                        MediaSessionMonitor.seekTo((duration * ((s?.progress ?: 0) / 1000f)).toLong())
                    }
                })
            })
            seekRow.addView(
                IslandDesignTokens.label(
                    context,
                    RustBridge.formatDuration(duration),
                    11f,
                    IslandDesignTokens.TextSecondary,
                    tabular = true
                )
            )
            root.addView(seekRow)
        }

        // ── BOTTOM SECTION: Previous — Play/Pause — Next (+ Optional Shuffle/Repeat) ─
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        event.shuffleAction?.let { shuf ->
            controls.addView(
                IslandDesignTokens.circleIconBtn(
                    context, R.drawable.ic_zevu_shuffle, 34f, 16f,
                    Color.argb(26, 255, 255, 255), IslandDesignTokens.Lavender
                ) { MediaSessionMonitor.sendCustomAction(shuf.actionKey) }
                    .apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(14f) }
            )
        }

        controls.addView(
            IslandDesignTokens.circleIconBtn(
                context, R.drawable.ic_zevu_prev, 44f, 22f,
                Color.argb(28, 255, 255, 255), IslandDesignTokens.TextPrimary,
                strokeColor = Color.argb(38, 255, 255, 255)
            ) { MediaSessionMonitor.skipPrevious() }
        )

        controls.addView(
            IslandDesignTokens.circleIconBtn(
                context,
                if (event.isPlaying) R.drawable.ic_zevu_pause else R.drawable.ic_zevu_play,
                56f, 26f,
                purpleGlow,
                IslandDesignTokens.AmoledBlack,
                strokeColor = Color.argb(150, 255, 255, 255)
            ) { MediaSessionMonitor.playPause() }.apply {
                layoutParams = LinearLayout.LayoutParams(context.dp(56f), context.dp(56f)).apply {
                    marginStart = context.dp(22f)
                    marginEnd = context.dp(22f)
                }
            }
        )

        controls.addView(
            IslandDesignTokens.circleIconBtn(
                context, R.drawable.ic_zevu_next, 44f, 22f,
                Color.argb(28, 255, 255, 255), IslandDesignTokens.TextPrimary,
                strokeColor = Color.argb(38, 255, 255, 255)
            ) { MediaSessionMonitor.skipNext() }
        )

        event.repeatAction?.let { rep ->
            controls.addView(
                IslandDesignTokens.circleIconBtn(
                    context, R.drawable.ic_zevu_repeat, 34f, 16f,
                    Color.argb(26, 255, 255, 255), IslandDesignTokens.Lavender
                ) { MediaSessionMonitor.sendCustomAction(rep.actionKey) }
                    .apply { (layoutParams as LinearLayout.LayoutParams).marginStart = context.dp(14f) }
            )
        }
        root.addView(controls)

        // Subtle creator watermark tucked cleanly in bottom-right corner
        root.addView(
            IslandDesignTokens.label(
                context, "Made by Krishna", 8.5f, Color.argb(120, 167, 169, 184)
            ).apply {
                gravity = Gravity.END
                setPadding(0, context.dp(8f), 0, 0)
            }
        )
        return root
    }
}
