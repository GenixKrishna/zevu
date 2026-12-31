package com.krishna.zevu.overlay.islands

import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.krishna.zevu.R
import com.krishna.zevu.core.ClockFormatter
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandAction
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.LockscreenPrivacyMode
import com.krishna.zevu.integrations.SpecialDaysEngine
import com.krishna.zevu.integrations.SystemEventMonitor
import com.krishna.zevu.integrations.TimerEngine
import com.krishna.zevu.integrations.WeatherManager
import com.krishna.zevu.overlay.EqualizerView
import com.krishna.zevu.overlay.islands.IslandDesignTokens.dp
import com.krishna.zevu.overlay.islands.IslandDesignTokens.dpF
import com.krishna.zevu.ui.MainActivity
import java.util.Date

class IslandCallbacks(
    val onCollapse: () -> Unit,
    val onDismissEvent: (String) -> Unit,
    val onCycleEvent: (Int) -> Unit,
    val systemMonitor: SystemEventMonitor?,
    val isLocked: Boolean = false
)

/**
 * Independent, uniquely proportioned floating event capsules (v2.0.0 Reference-Driven Design).
 * Every event has its own distinct composition, height, width, and accent — never one generic dashboard!
 */
object EventCapsules {

    // ── 1. TIMER ISLAND (Compact Blue Capsule) ───────────────────────────────────
    fun buildTimer(context: Context, event: IslandEvent, callbacks: IslandCallbacks): View {
        val blue = IslandDesignTokens.TimerBlue
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(16f), context.dp(12f), context.dp(16f), context.dp(10f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(IslandDesignTokens.circleIconBtn(
            context, R.drawable.ic_zevu_timer, 40f, 20f,
            Color.argb(46, 61, 155, 255), blue, Color.argb(95, 61, 155, 255)
        ) { })
        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = context.dp(12f)
            }
        }
        meta.addView(IslandDesignTokens.label(context, event.title, 11.5f, IslandDesignTokens.TextSecondary, medium = true))
        meta.addView(IslandDesignTokens.label(context, event.subtitle.ifBlank { "00:00" }, 24f, IslandDesignTokens.TextPrimary, bold = true, tabular = true))
        row.addView(meta)

        if (event.id == "zevu_live_timer") {
            row.addView(IslandDesignTokens.circleIconBtn(
                context,
                if (event.isTimerRunning) R.drawable.ic_zevu_pause else R.drawable.ic_zevu_play,
                38f, 18f, blue, IslandDesignTokens.AmoledBlack, 0
            ) { TimerEngine.togglePauseResume() }.apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(8f)
            })
            row.addView(IslandDesignTokens.circleIconBtn(
                context, R.drawable.ic_zevu_close, 38f, 18f,
                Color.argb(38, 255, 79, 109), IslandDesignTokens.AlertRed, Color.argb(80, 255, 79, 109)
            ) { TimerEngine.stop() })
        } else {
            row.addView(IslandDesignTokens.circleIconBtn(
                context, R.drawable.ic_zevu_close, 36f, 16f,
                Color.argb(32, 255, 255, 255), IslandDesignTokens.TextSecondary
            ) { callbacks.onDismissEvent(event.id) })
        }
        root.addView(row)

        if (event.progress != null) {
            root.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = (event.progress * 100f).toInt().coerceIn(0, 100)
                progressTintList = ColorStateList.valueOf(blue)
                progressBackgroundTintList = ColorStateList.valueOf(Color.argb(42, 255, 255, 255))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(4f)).apply {
                    topMargin = context.dp(10f)
                }
            })
        }
        addCreditFooter(context, root)
        return root
    }

    // ── 2. STOPWATCH ISLAND (Compact Emerald/Cyan Capsule) ───────────────────────
    fun buildStopwatch(context: Context, event: IslandEvent): View {
        val accent = IslandDesignTokens.Emerald
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(16f), context.dp(12f), context.dp(16f), context.dp(10f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(IslandDesignTokens.circleIconBtn(
            context, R.drawable.ic_zevu_timer, 40f, 20f,
            Color.argb(42, 64, 229, 160), accent, Color.argb(95, 64, 229, 160)
        ) { })
        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = context.dp(12f)
            }
        }
        meta.addView(IslandDesignTokens.label(context, "Stopwatch", 11.5f, IslandDesignTokens.TextSecondary, medium = true))
        meta.addView(IslandDesignTokens.label(context, event.subtitle.ifBlank { "00:00" }, 24f, accent, bold = true, tabular = true))
        row.addView(meta)
        row.addView(IslandDesignTokens.circleIconBtn(
            context,
            if (event.isTimerRunning) R.drawable.ic_zevu_pause else R.drawable.ic_zevu_play,
            38f, 18f, accent, IslandDesignTokens.AmoledBlack, 0
        ) { TimerEngine.togglePauseResume() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(8f)
        })
        row.addView(IslandDesignTokens.circleIconBtn(
            context, R.drawable.ic_zevu_close, 38f, 18f,
            Color.argb(38, 255, 79, 109), IslandDesignTokens.AlertRed
        ) { TimerEngine.stop() })
        root.addView(row)
        addCreditFooter(context, root)
        return root
    }

    // ── 3. INCOMING / ONGOING CALL ISLAND (Sleek Green/Red Capsule) ──────────────
    fun buildCall(context: Context, event: IslandEvent, config: IslandConfig, callbacks: IslandCallbacks): View {
        val lockHide = callbacks.isLocked && config.lockscreenPrivacyMode == LockscreenPrivacyMode.HIDE_ALL
        val green = IslandDesignTokens.Emerald
        val red = IslandDesignTokens.AlertRed
        val accent = if (event.isMissedCall) red else green

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(16f), context.dp(12f), context.dp(16f), context.dp(10f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(context.dp(46f), context.dp(46f)).apply {
                marginEnd = context.dp(12f)
            }
            background = IslandDesignTokens.glassCircle(context, Color.parseColor("#1B212C"), accent, 1.2f)
            clipToOutline = true
            scaleType = ImageView.ScaleType.CENTER_CROP
            if (!lockHide && event.artwork != null) setImageBitmap(event.artwork)
            else {
                setImageResource(android.R.drawable.sym_action_call)
                imageTintList = ColorStateList.valueOf(accent)
                setPadding(context.dp(11f), context.dp(11f), context.dp(11f), context.dp(11f))
            }
        })
        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        meta.addView(IslandDesignTokens.label(context, if (lockHide) "Incoming Call" else event.title, 16f, IslandDesignTokens.TextPrimary, bold = true))
        meta.addView(IslandDesignTokens.label(
            context,
            when {
                event.isMissedCall -> "Missed Call"
                event.isOngoingCall -> "Ongoing Call"
                else -> "Incoming Call"
            },
            11.5f, accent, medium = true
        ))
        row.addView(meta)

        if (event.actions.isNotEmpty()) {
            event.actions.take(2).forEach { act ->
                val isRed = act.isDestructive
                row.addView(IslandDesignTokens.circleIconBtn(
                    context,
                    if (isRed) R.drawable.ic_zevu_close else android.R.drawable.sym_action_call,
                    40f, 18f,
                    if (isRed) red else green,
                    if (isRed) Color.WHITE else IslandDesignTokens.AmoledBlack, 0
                ) {
                    runCatching { act.pendingIntent?.send() }
                    callbacks.onCollapse()
                }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = context.dp(8f) })
            }
        } else {
            row.addView(IslandDesignTokens.actionPill(context, "Open", green, IslandDesignTokens.AmoledBlack, 0) {
                runCatching { event.contentIntent?.send() }
                callbacks.onCollapse()
            })
        }
        root.addView(row)
        addCreditFooter(context, root)
        return root
    }

    // ── 4. CHARGING ISLAND (Emerald Energy Capsule) ──────────────────────────────
    fun buildCharging(context: Context, event: IslandEvent): View {
        val emerald = IslandDesignTokens.Emerald
        val pct = event.batteryPercent ?: 0
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(16f), context.dp(13f), context.dp(16f), context.dp(11f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(IslandDesignTokens.circleIconBtn(
            context, R.drawable.ic_zevu_bolt, 38f, 20f,
            Color.argb(46, 64, 229, 160), emerald, Color.argb(100, 64, 229, 160)
        ) { })
        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = context.dp(12f)
            }
        }
        meta.addView(IslandDesignTokens.label(context, event.title, 15f, IslandDesignTokens.TextPrimary, bold = true))
        meta.addView(IslandDesignTokens.label(context, event.body, 11f, IslandDesignTokens.TextSecondary))
        row.addView(meta)
        row.addView(IslandDesignTokens.label(context, "$pct%", 24f, emerald, bold = true, tabular = true))
        root.addView(row)
        root.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = pct.coerceIn(0, 100)
            progressTintList = ColorStateList.valueOf(emerald)
            progressBackgroundTintList = ColorStateList.valueOf(Color.argb(40, 255, 255, 255))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(5f)).apply {
                topMargin = context.dp(10f)
            }
        })
        addCreditFooter(context, root)
        return root
    }

    // ── 5. RECORDING ISLAND (Red Waveform Capsule) ───────────────────────────────
    fun buildRecording(context: Context, event: IslandEvent, callbacks: IslandCallbacks): View {
        val red = IslandDesignTokens.AlertRed
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(16f), context.dp(12f), context.dp(16f), context.dp(10f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(View(context).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(red) }
            layoutParams = LinearLayout.LayoutParams(context.dp(12f), context.dp(12f)).apply { marginEnd = context.dp(10f) }
        })
        row.addView(EqualizerView(context).apply {
            setBarColor(red)
            setPlaying(true)
            layoutParams = LinearLayout.LayoutParams(context.dp(24f), context.dp(18f)).apply { marginEnd = context.dp(10f) }
        })
        row.addView(IslandDesignTokens.label(context, event.title, 13.5f, IslandDesignTokens.TextPrimary, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(IslandDesignTokens.label(context, event.subtitle.ifBlank { "REC" }, 13f, red, bold = true, tabular = true).apply {
            setPadding(0, 0, context.dp(10f), 0)
        })
        row.addView(IslandDesignTokens.actionPill(context, "Stop", red, Color.WHITE, 0) {
            callbacks.onDismissEvent(event.id)
        })
        root.addView(row)
        addCreditFooter(context, root)
        return root
    }

    // ── 6. FILE TRANSFER / DOWNLOAD ISLAND (Cyan Capsule) ────────────────────────
    fun buildTransfer(context: Context, event: IslandEvent, callbacks: IslandCallbacks): View {
        val cyan = IslandDesignTokens.Cyan
        val pct = event.progress?.let { (it * 100f).toInt().coerceIn(0, 100) }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(16f), context.dp(12f), context.dp(16f), context.dp(10f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(IslandDesignTokens.circleIconBtn(
            context, R.drawable.ic_zevu_download, 38f, 18f,
            Color.argb(42, 70, 223, 255), cyan, Color.argb(90, 70, 223, 255)
        ) { })
        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = context.dp(12f)
            }
        }
        meta.addView(IslandDesignTokens.label(context, event.title, 14f, IslandDesignTokens.TextPrimary, bold = true))
        meta.addView(IslandDesignTokens.label(context, event.body.ifBlank { event.appName }, 11f, IslandDesignTokens.TextSecondary))
        row.addView(meta)
        if (pct != null && !event.isIndeterminate) {
            row.addView(IslandDesignTokens.label(context, "$pct%", 17f, cyan, bold = true, tabular = true))
        }
        root.addView(row)
        root.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            isIndeterminate = event.isIndeterminate
            progress = pct ?: 0
            progressTintList = ColorStateList.valueOf(cyan)
            progressBackgroundTintList = ColorStateList.valueOf(Color.argb(40, 255, 255, 255))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(5f)).apply {
                topMargin = context.dp(9f)
            }
        })
        addCreditFooter(context, root)
        return root
    }

    // ── 7. NOTIFICATION / MESSAGE ISLAND (Real App Icon + Sender + Preview) ──────
    fun buildNotification(
        context: Context,
        event: IslandEvent,
        config: IslandConfig,
        callbacks: IslandCallbacks
    ): View {
        val lockPrivacy = if (callbacks.isLocked) config.lockscreenPrivacyMode else LockscreenPrivacyMode.FULL
        val hideBody = lockPrivacy != LockscreenPrivacyMode.FULL || event.sensitive
        val hideSender = lockPrivacy == LockscreenPrivacyMode.ICON_ONLY || lockPrivacy == LockscreenPrivacyMode.HIDE_ALL
        val accent = event.accentHex.toInt()
        val isMsg = event.type == EventType.MESSAGE

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(15f), context.dp(12f), context.dp(15f), context.dp(10f))
        }
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val leadBmp = event.artwork ?: event.appIcon
        if (leadBmp != null) {
            top.addView(ImageView(context).apply {
                setImageBitmap(leadBmp)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = IslandDesignTokens.glassPill(context, IslandDesignTokens.GlassElevated, if (isMsg) 99f else 11f)
                layoutParams = LinearLayout.LayoutParams(context.dp(40f), context.dp(40f)).apply {
                    marginEnd = context.dp(11f)
                }
            })
        } else {
            top.addView(View(context).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
                layoutParams = LinearLayout.LayoutParams(context.dp(10f), context.dp(10f)).apply { marginEnd = context.dp(11f) }
            })
        }
        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleStr = when {
            hideSender -> event.appName.ifBlank { "Notification" }
            event.senderName.isNotBlank() -> event.senderName
            else -> event.title
        }
        meta.addView(IslandDesignTokens.label(context, titleStr, 14.5f, IslandDesignTokens.TextPrimary, bold = true))
        val sub = "${event.appName} · ${ClockFormatter.formatTime(context, Date(event.timestampMs), includeSeconds = false)}"
        meta.addView(IslandDesignTokens.label(context, sub, 10f, accent, medium = true))
        top.addView(meta)
        if (event.artwork != null && event.appIcon != null) {
            top.addView(ImageView(context).apply {
                setImageBitmap(event.appIcon)
                layoutParams = LinearLayout.LayoutParams(context.dp(18f), context.dp(18f))
            })
        }
        root.addView(top)

        val bodyText = when {
            lockPrivacy == LockscreenPrivacyMode.HIDE_ALL -> "Private notification hidden"
            lockPrivacy == LockscreenPrivacyMode.ICON_ONLY -> "Unlock to view"
            lockPrivacy == LockscreenPrivacyMode.SENDER_ONLY -> "New message · Unlock to preview"
            event.sensitive -> "Hidden by ZEVU Privacy Mode"
            else -> event.body
        }
        root.addView(IslandDesignTokens.label(context, bodyText, 12.5f, IslandDesignTokens.TextSecondary, maxLines = 3).apply {
            setPadding(0, context.dp(7f), 0, context.dp(9f))
            setLineSpacing(context.dpF(2f), 1f)
        })

        if (!hideBody && event.attachmentBitmap != null) {
            root.addView(ImageView(context).apply {
                setImageBitmap(event.attachmentBitmap)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = IslandDesignTokens.glassPill(context, IslandDesignTokens.GlassElevated, 14f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(106f)).apply {
                    bottomMargin = context.dp(9f)
                }
            })
        }

        val replyAction = event.actions.firstOrNull { it.remoteInput != null && it.pendingIntent != null }
        if (replyAction != null && !hideBody) {
            val replyRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = IslandDesignTokens.glassPill(context, IslandDesignTokens.GlassElevated, 14f)
                setPadding(context.dp(10f), context.dp(3f), context.dp(5f), context.dp(3f))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = context.dp(8f)
                }
            }
            val input = EditText(context).apply {
                hint = "Reply…"
                setHintTextColor(Color.argb(130, 167, 169, 184))
                setTextColor(IslandDesignTokens.TextPrimary)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12.5f)
                background = null
                imeOptions = EditorInfo.IME_ACTION_SEND
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            replyRow.addView(input)
            replyRow.addView(IslandDesignTokens.actionPill(context, "Send", accent, IslandDesignTokens.AmoledBlack, 0) {
                val msg = input.text?.toString()?.trim().orEmpty()
                if (msg.isNotEmpty()) {
                    sendRemoteReply(context, replyAction, msg)
                    input.setText("")
                    callbacks.onDismissEvent(event.id)
                }
            })
            root.addView(replyRow)
        }

        val btnRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(IslandDesignTokens.actionPill(context, "Open", accent, IslandDesignTokens.AmoledBlack, 0) {
            if (event.contentIntent != null) runCatching { event.contentIntent.send() }
            else if (event.packageName.isNotBlank()) {
                context.packageManager.getLaunchIntentForPackage(event.packageName)?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(it) }
                }
            }
            callbacks.onCollapse()
        }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = context.dp(8f) } })

        event.actions.filter { it.remoteInput == null }.take(1).forEach { act ->
            btnRow.addView(IslandDesignTokens.actionPill(context, act.label, Color.argb(30, 255, 255, 255), IslandDesignTokens.TextPrimary) {
                runCatching { act.pendingIntent?.send() }
                callbacks.onCollapse()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = context.dp(8f) } })
        }
        btnRow.addView(IslandDesignTokens.actionPill(context, "Dismiss", Color.argb(32, 255, 79, 109), IslandDesignTokens.AlertRed, Color.argb(70, 255, 79, 109)) {
            callbacks.onDismissEvent(event.id)
        })
        root.addView(btnRow)
        addCreditFooter(context, root)
        return root
    }

    // ── 8. SYSTEM STATUS CAPSULE (Torch / Volume / Connectivity) ─────────────────
    fun buildSystemStatus(context: Context, event: IslandEvent, callbacks: IslandCallbacks): View {
        val accent = event.accentHex.toInt()
        val isTorch = event.id == "zevu_torch"
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(16f), context.dp(12f), context.dp(16f), context.dp(10f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        if (isTorch) {
            row.addView(IslandDesignTokens.circleIconBtn(
                context, R.drawable.ic_zevu_torch, 38f, 18f,
                Color.argb(56, 255, 173, 66), Color.parseColor("#FFAD42")
            ) { callbacks.systemMonitor?.toggleFlashlight() }.apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(12f)
            })
        }
        row.addView(IslandDesignTokens.label(context, event.title, 15f, IslandDesignTokens.TextPrimary, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (isTorch) {
            row.addView(IslandDesignTokens.actionPill(
                context,
                if (callbacks.systemMonitor?.snapshot?.value?.isTorchOn == true) "Turn Off" else "Turn On",
                accent, IslandDesignTokens.AmoledBlack, 0
            ) { callbacks.systemMonitor?.toggleFlashlight() })
        } else {
            row.addView(IslandDesignTokens.label(context, event.subtitle, 13.5f, accent, bold = true, tabular = true))
        }
        root.addView(row)
        if (event.progress != null) {
            root.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = (event.progress * 100f).toInt().coerceIn(0, 100)
                progressTintList = ColorStateList.valueOf(accent)
                progressBackgroundTintList = ColorStateList.valueOf(Color.argb(40, 255, 255, 255))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(5f)).apply {
                    topMargin = context.dp(9f)
                }
            })
        }
        addCreditFooter(context, root)
        return root
    }

    // ── 9. COMPACT CONTEXTUAL INFO STATE (No Generic Quick-Settings Dashboard!) ──
    fun buildContextualInfo(
        context: Context,
        config: IslandConfig,
        callbacks: IslandCallbacks
    ): Pair<View, TextView> {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(18f), context.dp(13f), context.dp(18f), context.dp(11f))
        }
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_zevu_brand_mark)
            layoutParams = LinearLayout.LayoutParams(context.dp(20f), context.dp(20f)).apply { marginEnd = context.dp(8f) }
        })
        val clockTv = IslandDesignTokens.label(
            context,
            ClockFormatter.formatTime(context, includeSeconds = config.showSecondsInClock, includePeriod = false),
            20f, IslandDesignTokens.TextPrimary, bold = true, tabular = true
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        top.addView(clockTv)
        val sys = callbacks.systemMonitor?.snapshot?.value
        if (sys != null) {
            val battColor = if (sys.isCharging) IslandDesignTokens.Emerald else IslandDesignTokens.Cyan
            top.addView(IslandDesignTokens.label(
                context, "${if (sys.isCharging) "⚡" else ""}${sys.batteryPercent}%",
                12.5f, battColor, bold = true, tabular = true
            ).apply { setPadding(0, 0, context.dp(10f), 0) })
        }
        top.addView(IslandDesignTokens.circleIconBtn(
            context, R.drawable.ic_zevu_close, 26f, 13f,
            Color.argb(28, 255, 255, 255), IslandDesignTokens.TextSecondary
        ) { callbacks.onCollapse() })
        root.addView(top)

        root.addView(IslandDesignTokens.label(
            context, ClockFormatter.formatFullDate(), 12f, IslandDesignTokens.Lavender, medium = true
        ).apply { setPadding(0, context.dp(5f), 0, 0) })

        // Optional Weather inline pill (only when enabled & cached/available)
        if (config.weatherEnabled) {
            val wx = WeatherManager.weather.value
            val wxText = if (wx.available && wx.temperatureC != null) {
                "${wx.iconSymbol} ${wx.temperatureC.toInt()}°C · ${wx.condition} · ${wx.cityName}"
            } else {
                "Weather: ${wx.statusMessage}"
            }
            root.addView(IslandDesignTokens.label(context, wxText, 11f, IslandDesignTokens.Cyan).apply {
                setPadding(0, context.dp(5f), 0, 0)
            })
        }

        // Optional Special Day inline pill (only shown on actual holidays/festivals!)
        if (config.specialDaysEnabled) {
            SpecialDaysEngine.today()?.let { sd ->
                root.addView(IslandDesignTokens.label(
                    context, "✦ ${sd.title} · ${sd.kind.label}", 11.5f, sd.kind.accentHex.toInt(), medium = true
                ).apply { setPadding(0, context.dp(5f), 0, 0) })
            }
        }

        // Subtle footer: Open Studio + Made by Krishna
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dp(10f) }
        }
        footer.addView(IslandDesignTokens.label(context, "Open ZEVU Studio", 10f, IslandDesignTokens.Cyan, medium = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                runCatching {
                    context.startActivity(Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    })
                }
                callbacks.onCollapse()
            }
        })
        footer.addView(IslandDesignTokens.label(context, "Made by Krishna", 9f, Color.argb(145, 167, 169, 184)))
        root.addView(footer)
        return root to clockTv
    }

    private fun addCreditFooter(context: Context, root: LinearLayout) {
        root.addView(IslandDesignTokens.label(
            context, "Made by Krishna", 8.5f, Color.argb(115, 167, 169, 184)
        ).apply {
            gravity = Gravity.END
            setPadding(0, context.dp(7f), 0, 0)
        })
    }

    private fun sendRemoteReply(context: Context, action: IslandAction, replyText: String) {
        val ri = action.remoteInput ?: return
        val pi = action.pendingIntent ?: return
        val intent = Intent()
        val bundle = Bundle().apply { putCharSequence(ri.resultKey, replyText) }
        RemoteInput.addResultsToIntent(arrayOf(ri), intent, bundle)
        runCatching { pi.send(context, 0, intent) }
    }
}
