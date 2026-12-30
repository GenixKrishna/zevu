package com.krishna.zevu.overlay

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandAction
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.integrations.MediaSessionMonitor
import com.krishna.zevu.integrations.SystemEventMonitor
import com.krishna.zevu.integrations.TimerEngine
import com.krishna.zevu.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PanelCallbacks(
    val onCollapse: () -> Unit,
    val onDismissEvent: (String) -> Unit,
    val onPinToggle: (String) -> Unit,
    val onCycleEvent: (Int) -> Unit,
    val systemMonitor: SystemEventMonitor?
)

/**
 * Builds crisp, AMOLED-first interactive native Android panels for ZEVU's expanded island window.
 * Keeps allocation low and memory light for 6GB RAM devices (iQOO Z9 Lite).
 */
object IslandPanelBuilders {

    private fun Context.dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    private fun roundRect(color: Int, radiusPx: Float, strokeColor: Int = 0, strokeWidthPx: Int = 0): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(color)
            if (strokeColor != 0 && strokeWidthPx > 0) setStroke(strokeWidthPx, strokeColor)
        }
    }

    private fun text(
        context: Context,
        value: String,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false,
        tabular: Boolean = false,
        maxLines: Int = 1
    ): TextView {
        return TextView(context).apply {
            text = value
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(color)
            typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.NORMAL) else Typeface.SANS_SERIF
            if (tabular) fontFeatureSettings = "tnum"
            this.maxLines = maxLines
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
        }
    }

    private fun pillButton(
        context: Context,
        label: String,
        bgColor: Int,
        textColor: Int,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(textColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            background = roundRect(bgColor, context.dp(99f).toFloat())
            setPadding(context.dp(14f), context.dp(7f), context.dp(14f), context.dp(7f))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    fun buildExpandedPanel(
        context: Context,
        event: IslandEvent?,
        eventCount: Int,
        config: IslandConfig,
        callbacks: PanelCallbacks
    ): View {
        val textPrimary = config.textColorHex.toInt()
        val textSecondary = Color.parseColor("#A0A7B5")
        val accent = (event?.accentHex ?: config.accentColorHex).toInt()
        val elevated = Color.parseColor("#1D2330")

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = context.dp(config.contentPaddingDp.coerceIn(10f, 24f))
            setPadding(pad, pad - context.dp(2f), pad, context.dp(10f))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Top header strip: category pill + event switcher indicator + pin/close controls
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        }

        val dot = View(context).apply {
            background = roundRect(accent, context.dp(99f).toFloat())
            layoutParams = LinearLayout.LayoutParams(context.dp(7f), context.dp(7f)).apply {
                marginEnd = context.dp(7f)
            }
        }
        header.addView(dot)

        val labelText = event?.let {
            if (it.appName.isNotBlank()) "${it.type.label} · ${it.appName}" else it.type.label
        } ?: "ZEVU Island"
        header.addView(
            text(context, labelText.uppercase(Locale.getDefault()), 10.5f, accent, bold = true).apply {
                letterSpacing = 0.08f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
        )

        if (eventCount > 1) {
            header.addView(
                pillButton(context, "Next ($eventCount)", Color.parseColor("#24FFFFFF"), textPrimary) {
                    callbacks.onCycleEvent(1)
                }.apply {
                    setPadding(context.dp(9f), context.dp(3f), context.dp(9f), context.dp(3f))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = context.dp(6f) }
                }
            )
        }

        if (event != null) {
            header.addView(
                text(
                    context,
                    if (event.pinned) "PINNED" else "PIN",
                    10f,
                    if (event.pinned) accent else textSecondary,
                    bold = true
                ).apply {
                    setPadding(context.dp(8f), context.dp(3f), context.dp(8f), context.dp(3f))
                    background = roundRect(
                        if (event.pinned) Color.argb(46, Color.red(accent), Color.green(accent), Color.blue(accent))
                        else Color.argb(28, 255, 255, 255),
                        context.dp(99f).toFloat()
                    )
                    setOnClickListener { callbacks.onPinToggle(event.id) }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = context.dp(6f) }
                }
            )
        }

        header.addView(
            text(context, "✕", 12f, textSecondary, bold = true).apply {
                gravity = Gravity.CENTER
                background = roundRect(Color.argb(30, 255, 255, 255), context.dp(99f).toFloat())
                layoutParams = LinearLayout.LayoutParams(context.dp(24f), context.dp(24f))
                setOnClickListener { callbacks.onCollapse() }
            }
        )
        root.addView(header)

        // Scrollable event body so tall content never overflows safe boundaries
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val body = when (event?.type) {
            EventType.MEDIA -> buildMediaBody(context, event, textPrimary, textSecondary, accent, elevated)
            EventType.CHARGING -> buildChargingBody(context, event, textPrimary, textSecondary, accent)
            EventType.CALL -> buildCallBody(context, event, textPrimary, textSecondary, accent, elevated, callbacks)
            EventType.MESSAGE, EventType.NOTIFICATION -> buildNotifBody(context, event, textPrimary, textSecondary, accent, elevated, callbacks)
            EventType.TIMER_ACTIVITY, EventType.ALARM_URGENT -> buildTimerBody(context, event, textPrimary, textSecondary, accent, elevated, callbacks)
            EventType.SYSTEM_STATUS -> buildSystemBody(context, event, textPrimary, textSecondary, accent, elevated, callbacks)
            else -> buildIdleQuickBody(context, textPrimary, textSecondary, accent, elevated, callbacks)
        }
        scroll.addView(body)
        root.addView(scroll)

        // Footer row: subtle secondary action + mandatory bottom-right "Made by Krishna" credit
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dp(6f) }
        }

        val leftHint = if (event != null) {
            text(context, "Swipe to switch or dismiss", 9.5f, Color.argb(120, 160, 167, 181))
        } else {
            text(context, "Open ZEVU Studio", 10f, accent, bold = true).apply {
                setOnClickListener {
                    openMainApp(context)
                    callbacks.onCollapse()
                }
            }
        }
        footer.addView(
            leftHint.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
        )

        footer.addView(
            text(context, "Made by Krishna", 9.5f, Color.argb(165, 160, 167, 181)).apply {
                letterSpacing = 0.03f
                gravity = Gravity.END
            }
        )
        root.addView(footer)

        return root
    }

    private fun buildMediaBody(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
        elevated: Int
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        }

        val artSize = context.dp(56f)
        val artView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = roundRect(elevated, context.dp(14f).toFloat())
            layoutParams = LinearLayout.LayoutParams(artSize, artSize).apply {
                marginEnd = context.dp(12f)
            }
            if (event.artwork != null) {
                setImageBitmap(event.artwork)
            } else {
                setImageResource(android.R.drawable.ic_media_play)
                imageTintList = ColorStateList.valueOf(accent)
                setPadding(context.dp(14f), context.dp(14f), context.dp(14f), context.dp(14f))
            }
            setOnClickListener { MediaSessionMonitor.openActiveMediaApp(context) }
        }
        topRow.addView(artView)

        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        meta.addView(text(context, event.title, 15.5f, textPrimary, bold = true, maxLines = 1))
        meta.addView(
            text(context, event.subtitle, 12.5f, textSecondary, maxLines = 1).apply {
                setPadding(0, context.dp(3f), 0, 0)
            }
        )
        topRow.addView(meta)

        // Subtle live equalizer badge
        val eqBadge = text(
            context,
            if (event.isPlaying) "▂▆▄█" else "❚❚",
            11f,
            accent,
            bold = true
        ).apply {
            setPadding(context.dp(8f), context.dp(5f), context.dp(8f), context.dp(5f))
            background = roundRect(Color.argb(38, Color.red(accent), Color.green(accent), Color.blue(accent)), context.dp(10f).toFloat())
        }
        topRow.addView(eqBadge)
        col.addView(topRow)

        // Progress SeekBar + Tabular timestamps
        if (event.durationMs > 0L) {
            val bar = SeekBar(context).apply {
                max = 1000
                progress = ((event.positionMs.toFloat() / event.durationMs.toFloat()) * 1000f).toInt().coerceIn(0, 1000)
                progressTintList = ColorStateList.valueOf(accent)
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                progressBackgroundTintList = ColorStateList.valueOf(Color.argb(55, 255, 255, 255))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {}
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {
                        val frac = (sb?.progress ?: 0) / 1000f
                        MediaSessionMonitor.seekTo((event.durationMs * frac).toLong())
                    }
                })
            }
            col.addView(bar)

            val times = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = context.dp(2f)
                    bottomMargin = context.dp(10f)
                }
            }
            times.addView(
                text(context, RustBridge.formatDuration(event.positionMs), 10.5f, textSecondary, tabular = true).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
            )
            times.addView(
                text(context, RustBridge.formatDuration(event.durationMs), 10.5f, textSecondary, tabular = true)
            )
            col.addView(times)
        }

        // Playback controls
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        controls.addView(pillButton(context, "⏮ Prev", elevated, textPrimary) {
            MediaSessionMonitor.skipPrevious()
        })
        controls.addView(
            pillButton(
                context,
                if (event.isPlaying) "⏸ Pause" else "▶ Play",
                accent,
                Color.parseColor("#050608")
            ) {
                MediaSessionMonitor.playPause()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = context.dp(10f)
                    marginEnd = context.dp(10f)
                }
                setPadding(context.dp(22f), context.dp(8f), context.dp(22f), context.dp(8f))
            }
        )
        controls.addView(pillButton(context, "Next ⏭", elevated, textPrimary) {
            MediaSessionMonitor.skipNext()
        })
        col.addView(controls)

        return col
    }

    private fun buildChargingBody(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val pct = event.batteryPercent ?: 0
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        }
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(text(context, event.title, 17f, textPrimary, bold = true))
        info.addView(text(context, event.body, 12f, textSecondary, maxLines = 2).apply {
            setPadding(0, context.dp(4f), 0, 0)
        })
        row.addView(info)
        row.addView(text(context, "$pct%", 30f, accent, bold = true, tabular = true))
        col.addView(row)

        val pb = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = pct.coerceIn(0, 100)
            progressTintList = ColorStateList.valueOf(accent)
            progressBackgroundTintList = ColorStateList.valueOf(Color.argb(40, 255, 255, 255))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                context.dp(8f)
            )
        }
        col.addView(pb)
        return col
    }

    private fun buildCallBody(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
        elevated: Int,
        callbacks: PanelCallbacks
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(12f) }
        }
        val avatar = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(context.dp(48f), context.dp(48f)).apply {
                marginEnd = context.dp(12f)
            }
            background = roundRect(elevated, context.dp(99f).toFloat())
            clipToOutline = true
            scaleType = ImageView.ScaleType.CENTER_CROP
            if (event.artwork != null) {
                setImageBitmap(event.artwork)
            } else {
                setImageResource(android.R.drawable.sym_action_call)
                imageTintList = ColorStateList.valueOf(accent)
                setPadding(context.dp(11f), context.dp(11f), context.dp(11f), context.dp(11f))
            }
        }
        row.addView(avatar)

        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        meta.addView(text(context, event.title, 16.5f, textPrimary, bold = true))
        val sub = when {
            event.isMissedCall -> "Missed call · Tap to return"
            event.isOngoingCall -> "Ongoing call"
            else -> event.body.ifBlank { "Incoming call" }
        }
        meta.addView(text(context, sub, 12.5f, accent, maxLines = 2))
        row.addView(meta)
        col.addView(row)

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        if (event.actions.isNotEmpty()) {
            event.actions.take(2).forEach { act ->
                val bg = if (act.isDestructive) Color.parseColor("#FF5578") else accent
                btnRow.addView(
                    pillButton(context, act.label, bg, Color.parseColor("#050608")) {
                        runCatching { act.pendingIntent?.send() }
                        callbacks.onCollapse()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = context.dp(8f)
                        }
                    }
                )
            }
        }
        btnRow.addView(
            pillButton(context, "Open Call", elevated, textPrimary) {
                runCatching { event.contentIntent?.send() }
                callbacks.onCollapse()
            }
        )
        col.addView(btnRow)
        return col
    }

    private fun buildNotifBody(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
        elevated: Int,
        callbacks: PanelCallbacks
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(8f) }
        }

        if (event.artwork != null) {
            topRow.addView(
                ImageView(context).apply {
                    setImageBitmap(event.artwork)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    background = roundRect(elevated, context.dp(12f).toFloat())
                    layoutParams = LinearLayout.LayoutParams(context.dp(40f), context.dp(40f)).apply {
                        marginEnd = context.dp(10f)
                    }
                }
            )
        }

        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(text(context, event.title, 15f, textPrimary, bold = true, maxLines = 1))
        if (event.extraBadge.isNotBlank()) {
            info.addView(text(context, "${event.extraBadge} unread", 10.5f, accent, bold = true))
        }
        topRow.addView(info)
        col.addView(topRow)

        col.addView(
            text(context, event.body, 13f, textSecondary, maxLines = 5).apply {
                setLineSpacing(context.dp(2f).toFloat(), 1.0f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = context.dp(10f) }
            }
        )

        // Optional inline quick-reply bar when notification explicitly provides RemoteInput
        val replyAction = event.actions.firstOrNull { it.remoteInput != null && it.pendingIntent != null }
        if (replyAction != null && !event.sensitive) {
            val replyRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundRect(elevated, context.dp(14f).toFloat())
                setPadding(context.dp(10f), context.dp(4f), context.dp(6f), context.dp(4f))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = context.dp(8f) }
            }
            val input = EditText(context).apply {
                hint = "Reply via ${event.appName}…"
                setHintTextColor(Color.argb(130, 160, 167, 181))
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                background = null
                imeOptions = EditorInfo.IME_ACTION_SEND
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            replyRow.addView(input)
            replyRow.addView(
                pillButton(context, "Send", accent, Color.parseColor("#050608")) {
                    val msg = input.text?.toString()?.trim().orEmpty()
                    if (msg.isNotEmpty()) {
                        sendRemoteReply(context, replyAction, msg)
                        input.setText("")
                        callbacks.onDismissEvent(event.id)
                    }
                }
            )
            col.addView(replyRow)
        }

        val actionRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actionRow.addView(
            pillButton(context, "Open App", accent, Color.parseColor("#050608")) {
                if (event.contentIntent != null) {
                    runCatching { event.contentIntent.send() }
                } else if (event.packageName.isNotBlank()) {
                    context.packageManager.getLaunchIntentForPackage(event.packageName)?.let {
                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(it) }
                    }
                }
                callbacks.onCollapse()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = context.dp(8f) }
            }
        )

        event.actions.filter { it.remoteInput == null }.take(2).forEach { act ->
            actionRow.addView(
                pillButton(context, act.label, elevated, textPrimary) {
                    runCatching { act.pendingIntent?.send() }
                    callbacks.onCollapse()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = context.dp(8f) }
                }
            )
        }

        actionRow.addView(
            pillButton(context, "Dismiss", Color.argb(35, 255, 85, 120), Color.parseColor("#FF5578")) {
                callbacks.onDismissEvent(event.id)
            }
        )
        col.addView(actionRow)
        return col
    }

    private fun buildTimerBody(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
        elevated: Int,
        callbacks: PanelCallbacks
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        col.addView(text(context, event.title, 15f, textPrimary, bold = true))
        col.addView(
            text(context, event.subtitle.ifBlank { event.body }, 32f, accent, bold = true, tabular = true).apply {
                setPadding(0, context.dp(4f), 0, context.dp(8f))
            }
        )
        if (event.progress != null || event.isIndeterminate) {
            col.addView(
                ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100
                    isIndeterminate = event.isIndeterminate
                    progress = ((event.progress ?: 0f) * 100f).toInt().coerceIn(0, 100)
                    progressTintList = ColorStateList.valueOf(accent)
                    progressBackgroundTintList = ColorStateList.valueOf(Color.argb(40, 255, 255, 255))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        context.dp(6f)
                    ).apply { bottomMargin = context.dp(12f) }
                }
            )
        }
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        if (event.id == "zevu_live_timer") {
            row.addView(
                pillButton(context, if (event.isTimerRunning) "Pause" else "Resume", accent, Color.parseColor("#050608")) {
                    TimerEngine.togglePauseResume()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = context.dp(8f) }
                }
            )
            row.addView(
                pillButton(context, "Stop", elevated, textPrimary) {
                    TimerEngine.stop()
                }
            )
        } else {
            row.addView(
                pillButton(context, "Open", accent, Color.parseColor("#050608")) {
                    runCatching { event.contentIntent?.send() }
                    callbacks.onCollapse()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = context.dp(8f) }
                }
            )
            row.addView(
                pillButton(context, "Dismiss", elevated, textSecondary) {
                    callbacks.onDismissEvent(event.id)
                }
            )
        }
        col.addView(row)
        return col
    }

    private fun buildSystemBody(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
        elevated: Int,
        callbacks: PanelCallbacks
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        col.addView(text(context, event.title, 17f, textPrimary, bold = true))
        col.addView(text(context, event.subtitle, 13f, accent, tabular = true).apply {
            setPadding(0, context.dp(3f), 0, context.dp(10f))
        })
        if (event.progress != null) {
            col.addView(
                ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100
                    progress = (event.progress * 100f).toInt().coerceIn(0, 100)
                    progressTintList = ColorStateList.valueOf(accent)
                    progressBackgroundTintList = ColorStateList.valueOf(Color.argb(40, 255, 255, 255))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        context.dp(7f)
                    ).apply { bottomMargin = context.dp(12f) }
                }
            )
        }
        col.addView(buildQuickTogglesRow(context, textPrimary, accent, elevated, callbacks))
        return col
    }

    private fun buildIdleQuickBody(
        context: Context,
        textPrimary: Int,
        textSecondary: Int,
        accent: Int,
        elevated: Int,
        callbacks: PanelCallbacks
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val dateFmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
        val sys = callbacks.systemMonitor?.snapshot?.value

        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(12f) }
        }
        val left = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        left.addView(text(context, timeFmt, 30f, textPrimary, bold = true, tabular = true))
        left.addView(text(context, dateFmt, 12f, textSecondary))
        top.addView(left)

        if (sys != null) {
            val battColor = if (sys.isCharging) Color.parseColor("#35E6A5") else accent
            top.addView(
                text(
                    context,
                    "${if (sys.isCharging) "⚡ " else ""}${sys.batteryPercent}%",
                    16f,
                    battColor,
                    bold = true,
                    tabular = true
                ).apply {
                    background = roundRect(elevated, context.dp(12f).toFloat())
                    setPadding(context.dp(12f), context.dp(8f), context.dp(12f), context.dp(8f))
                }
            )
        }
        col.addView(top)
        col.addView(buildQuickTogglesRow(context, textPrimary, accent, elevated, callbacks))

        val timers = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dp(8f) }
        }
        timers.addView(
            pillButton(context, "⏱ 5m Timer", elevated, textPrimary) {
                TimerEngine.startCountdown(5, "5 min Timer")
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = context.dp(6f)
                }
            }
        )
        timers.addView(
            pillButton(context, "⏱ Stopwatch", elevated, textPrimary) {
                TimerEngine.startStopwatch("Stopwatch")
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = context.dp(6f)
                }
            }
        )
        timers.addView(
            pillButton(context, "Settings", Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent)), accent) {
                openMainApp(context)
                callbacks.onCollapse()
            }
        )
        col.addView(timers)
        return col
    }

    private fun buildQuickTogglesRow(
        context: Context,
        textPrimary: Int,
        accent: Int,
        elevated: Int,
        callbacks: PanelCallbacks
    ): View {
        val sys = callbacks.systemMonitor?.snapshot?.value
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(
            pillButton(
                context,
                if (sys?.isTorchOn == true) "Torch ON" else "Torch",
                if (sys?.isTorchOn == true) Color.parseColor("#FFAD42") else elevated,
                if (sys?.isTorchOn == true) Color.parseColor("#050608") else textPrimary
            ) {
                callbacks.systemMonitor?.toggleFlashlight()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = context.dp(6f)
                }
            }
        )
        row.addView(
            pillButton(context, "Wi-Fi", elevated, if (sys?.isWifiConnected == true) accent else textPrimary) {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                callbacks.onCollapse()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = context.dp(6f)
                }
            }
        )
        row.addView(
            pillButton(context, "Bluetooth", elevated, if (sys?.isBluetoothOn == true) accent else textPrimary) {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                callbacks.onCollapse()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        return row
    }

    private fun sendRemoteReply(context: Context, action: IslandAction, replyText: String) {
        val ri: RemoteInput = action.remoteInput ?: return
        val pi: PendingIntent = action.pendingIntent ?: return
        val intent = Intent()
        val bundle = Bundle().apply {
            putCharSequence(ri.resultKey, replyText)
        }
        RemoteInput.addResultsToIntent(arrayOf(ri), intent, bundle)
        runCatching { pi.send(context, 0, intent) }
    }

    private fun openMainApp(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { context.startActivity(intent) }
    }
}
