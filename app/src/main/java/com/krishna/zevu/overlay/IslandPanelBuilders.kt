package com.krishna.zevu.overlay

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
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
import android.widget.SeekBar
import android.widget.TextView
import androidx.annotation.DrawableRes
import com.krishna.zevu.R
import com.krishna.zevu.core.ClockFormatter
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandAction
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.integrations.MediaSessionMonitor
import com.krishna.zevu.integrations.SystemEventMonitor
import com.krishna.zevu.integrations.TimerEngine
import com.krishna.zevu.ui.MainActivity
import java.util.Locale

class PanelCallbacks(
    val onCollapse: () -> Unit,
    val onDismissEvent: (String) -> Unit,
    val onPinToggle: (String) -> Unit,
    val onCycleEvent: (Int) -> Unit,
    val systemMonitor: SystemEventMonitor?
)

/**
 * Liquid Glass expanded Dynamic Island panel builders (v1.1.0).
 * Every panel uses content-aware wrap_content height so there is zero wasted empty space,
 * layered translucent glass surfaces, crisp vector icons, real animated equalizer bars,
 * and device-aware 12h/24h clock formatting.
 */
object IslandPanelBuilders {

    private val GLASS_CARD_TOP = Color.parseColor("#1D2333")
    private val GLASS_CARD_BOT = Color.parseColor("#111622")
    private val GLASS_STROKE = Color.argb(38, 255, 255, 255)
    private val TEXT_SECONDARY = Color.parseColor("#A0A7B5")
    private val VIOLET = Color.parseColor("#A78BFA")
    private val CYAN = Color.parseColor("#36D9FF")
    private val EMERALD = Color.parseColor("#35E6A5")
    private val RED = Color.parseColor("#FF5578")
    private val ORANGE = Color.parseColor("#FFAD42")

    private fun Context.dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    private fun Context.dpF(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    private fun glassSurface(
        context: Context,
        radiusDp: Float = 16f,
        topColor: Int = GLASS_CARD_TOP,
        botColor: Int = GLASS_CARD_BOT,
        strokeColor: Int = GLASS_STROKE,
        strokeWidthDp: Float = 0.85f,
        alphaScale: Float = 0.86f
    ): GradientDrawable {
        val aTop = (Color.alpha(topColor) * alphaScale).toInt().coerceIn(0, 255)
        val aBot = (Color.alpha(botColor) * alphaScale).toInt().coerceIn(0, 255)
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.argb(aTop, Color.red(topColor), Color.green(topColor), Color.blue(topColor)),
                Color.argb(aBot, Color.red(botColor), Color.green(botColor), Color.blue(botColor))
            )
        ).apply {
            cornerRadius = context.dpF(radiusDp)
            if (strokeWidthDp > 0f && Color.alpha(strokeColor) > 0) {
                setStroke(context.dp(strokeWidthDp).coerceAtLeast(1), strokeColor)
            }
        }
    }

    private fun rippleSurface(bg: GradientDrawable, rippleColor: Int = Color.argb(55, 255, 255, 255)): RippleDrawable {
        return RippleDrawable(ColorStateList.valueOf(rippleColor), bg, bg)
    }

    private fun label(
        context: Context,
        value: String,
        sizeSp: Float,
        color: Int,
        medium: Boolean = false,
        bold: Boolean = false,
        tabular: Boolean = false,
        maxLines: Int = 1
    ): TextView = TextView(context).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(color)
        typeface = when {
            bold -> Typeface.create("sans-serif", Typeface.BOLD)
            medium -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            else -> Typeface.SANS_SERIF
        }
        if (tabular) fontFeatureSettings = "tnum"
        this.maxLines = maxLines
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
    }

    private fun iconView(
        context: Context,
        @DrawableRes resId: Int,
        sizeDp: Float,
        tint: Int
    ): ImageView = ImageView(context).apply {
        setImageResource(resId)
        imageTintList = ColorStateList.valueOf(tint)
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(context.dp(sizeDp), context.dp(sizeDp))
    }

    private fun iconCircleButton(
        context: Context,
        @DrawableRes resId: Int,
        sizeDp: Float,
        iconDp: Float,
        bgColor: Int,
        tint: Int,
        strokeColor: Int = Color.argb(35, 255, 255, 255),
        onClick: () -> Unit
    ): LinearLayout {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bgColor)
            if (Color.alpha(strokeColor) > 0) setStroke(context.dp(0.8f).coerceAtLeast(1), strokeColor)
        }
        return LinearLayout(context).apply {
            gravity = Gravity.CENTER
            background = rippleSurface(bg, Color.argb(70, Color.red(tint), Color.green(tint), Color.blue(tint)))
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(context.dp(sizeDp), context.dp(sizeDp))
            addView(iconView(context, resId, iconDp, tint))
            setOnClickListener { onClick() }
        }
    }

    private fun pillButton(
        context: Context,
        textValue: String,
        bgColor: Int,
        textColor: Int,
        strokeColor: Int = Color.argb(32, 255, 255, 255),
        onClick: () -> Unit
    ): TextView {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = context.dpF(99f)
            setColor(bgColor)
            if (Color.alpha(strokeColor) > 0) setStroke(context.dp(0.8f).coerceAtLeast(1), strokeColor)
        }
        return TextView(context).apply {
            text = textValue
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(textColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            background = rippleSurface(bg)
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
        val accent = (event?.accentHex ?: config.accentColorHex).toInt()
        val pad = context.dp(config.contentPaddingDp.coerceIn(12f, 20f))

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, context.dp(12f), pad, context.dp(10f))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // ── HEADER ───────────────────────────────────────────────────────────────
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        }

        // Glowing accent dot + ZEVU / Event pill
        val badgeBg = GradientDrawable().apply {
            cornerRadius = context.dpF(99f)
            setColor(Color.argb(34, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setStroke(context.dp(0.8f).coerceAtLeast(1), Color.argb(85, Color.red(accent), Color.green(accent), Color.blue(accent)))
        }
        val badge = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = badgeBg
            setPadding(context.dp(8f), context.dp(3.5f), context.dp(10f), context.dp(3.5f))
        }
        badge.addView(View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accent)
            }
            layoutParams = LinearLayout.LayoutParams(context.dp(6.5f), context.dp(6.5f)).apply {
                marginEnd = context.dp(6f)
            }
        })
        val badgeText = when {
            event == null -> "ZEVU"
            event.isDownload -> "DOWNLOAD · ${event.appName.ifBlank { "ACTIVE" }}"
            event.appName.isNotBlank() -> "${event.type.label} · ${event.appName}"
            else -> event.type.label
        }
        badge.addView(label(context, badgeText.uppercase(Locale.getDefault()), 9.5f, accent, bold = true).apply {
            letterSpacing = 0.08f
        })
        header.addView(badge)

        header.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })

        // Event switcher badge when multiple events are queued
        if (eventCount > 1) {
            header.addView(
                pillButton(
                    context,
                    "1/$eventCount ▸",
                    Color.argb(36, 255, 255, 255),
                    textPrimary
                ) { callbacks.onCycleEvent(1) }.apply {
                    setPadding(context.dp(9f), context.dp(3f), context.dp(9f), context.dp(3f))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = context.dp(6f) }
                }
            )
        }

        // Pin button for active event
        if (event != null) {
            header.addView(
                iconCircleButton(
                    context,
                    R.drawable.ic_zevu_pin,
                    26f,
                    13f,
                    if (event.pinned) Color.argb(56, Color.red(accent), Color.green(accent), Color.blue(accent))
                    else Color.argb(26, 255, 255, 255),
                    if (event.pinned) accent else TEXT_SECONDARY,
                    strokeColor = if (event.pinned) Color.argb(110, Color.red(accent), Color.green(accent), Color.blue(accent)) else Color.argb(26, 255, 255, 255)
                ) { callbacks.onPinToggle(event.id) }.apply {
                    layoutParams = LinearLayout.LayoutParams(context.dp(26f), context.dp(26f)).apply {
                        marginEnd = context.dp(6f)
                    }
                }
            )
        }

        // Close button
        header.addView(
            iconCircleButton(
                context,
                R.drawable.ic_zevu_close,
                26f,
                14f,
                Color.argb(28, 255, 255, 255),
                TEXT_SECONDARY,
                strokeColor = Color.argb(32, 255, 255, 255)
            ) { callbacks.onCollapse() }
        )
        root.addView(header)

        // ── MAIN CONTENT (wrapped tightly — NO empty void!) ──────────────────────
        val contentView = when {
            event == null -> buildDefaultHub(context, textPrimary, accent, callbacks)
            event.type == EventType.MEDIA -> buildMusicCard(context, event, textPrimary, accent)
            event.type == EventType.CHARGING -> buildChargingCard(context, event, textPrimary, accent)
            event.type == EventType.CALL -> buildCallCard(context, event, textPrimary, accent, callbacks)
            event.type == EventType.MESSAGE -> buildNotifCard(context, event, textPrimary, accent, isMessage = true, callbacks = callbacks)
            event.type == EventType.NOTIFICATION -> buildNotifCard(context, event, textPrimary, accent, isMessage = false, callbacks = callbacks)
            event.isDownload -> buildDownloadCard(context, event, textPrimary, accent, callbacks)
            event.type == EventType.TIMER_ACTIVITY || event.type == EventType.ALARM_URGENT ->
                buildTimerCard(context, event, textPrimary, accent, callbacks)
            event.type == EventType.SYSTEM_STATUS -> buildSystemCard(context, event, textPrimary, accent, callbacks)
            else -> buildDefaultHub(context, textPrimary, accent, callbacks)
        }
        root.addView(contentView)

        // ── FOOTER ───────────────────────────────────────────────────────────────
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dp(10f) }
        }

        val leftFooter = TextView(context).apply {
            text = if (event == null) "Open ZEVU Studio" else "Swipe up to close · ZEVU Studio"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTextColor(if (event == null) CYAN else Color.argb(145, 160, 167, 181))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                openMainApp(context)
                callbacks.onCollapse()
            }
        }
        footer.addView(leftFooter)

        footer.addView(
            label(context, "Made by Krishna", 9.5f, Color.argb(175, 160, 167, 181), medium = true).apply {
                letterSpacing = 0.03f
            }
        )
        root.addView(footer)
        return root
    }

    // ── 1. DEFAULT / IDLE HUB ────────────────────────────────────────────────────
    private fun buildDefaultHub(
        context: Context,
        textPrimary: Int,
        accent: Int,
        callbacks: PanelCallbacks
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val sys = callbacks.systemMonitor?.snapshot?.value

        // Status Card: real device-format clock, date, battery pill
        val statusCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(46, 167, 139, 250))
            setPadding(context.dp(14f), context.dp(10f), context.dp(14f), context.dp(10f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        }
        val clockCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        clockCol.addView(label(context, ClockFormatter.formatTime(context), 26f, textPrimary, bold = true, tabular = true))
        clockCol.addView(label(context, ClockFormatter.formatDate(), 11.5f, TEXT_SECONDARY).apply {
            setPadding(0, context.dp(2f), 0, 0)
        })
        statusCard.addView(clockCol)

        if (sys != null) {
            val battColor = if (sys.isCharging) EMERALD else if (sys.batteryPercent <= 15) RED else CYAN
            val battPill = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassSurface(
                    context,
                    99f,
                    Color.argb(44, Color.red(battColor), Color.green(battColor), Color.blue(battColor)),
                    Color.argb(24, Color.red(battColor), Color.green(battColor), Color.blue(battColor)),
                    strokeColor = Color.argb(95, Color.red(battColor), Color.green(battColor), Color.blue(battColor))
                )
                setPadding(context.dp(11f), context.dp(6f), context.dp(12f), context.dp(6f))
            }
            if (sys.isCharging) {
                battPill.addView(iconView(context, R.drawable.ic_zevu_bolt, 13f, battColor).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(4f)
                })
            }
            battPill.addView(label(context, "${sys.batteryPercent}%", 13.5f, battColor, bold = true, tabular = true))
            statusCard.addView(battPill)
        }
        col.addView(statusCard)

        // Quick Actions 3×2 balanced glass grid: Torch, Wi-Fi, Bluetooth / Timer, Stopwatch, Settings
        val row1 = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(8f) }
        }
        val torchOn = sys?.isTorchOn == true
        row1.addView(quickActionTile(context, R.drawable.ic_zevu_torch, if (torchOn) "Torch On" else "Torch", torchOn, ORANGE, textPrimary) {
            callbacks.systemMonitor?.toggleFlashlight()
        })
        row1.addView(space(context, 7f))
        row1.addView(quickActionTile(context, R.drawable.ic_zevu_wifi, "Wi-Fi", sys?.isWifiConnected == true, CYAN, textPrimary) {
            runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            callbacks.onCollapse()
        })
        row1.addView(space(context, 7f))
        row1.addView(quickActionTile(context, R.drawable.ic_zevu_bt, "Bluetooth", sys?.isBluetoothOn == true, VIOLET, textPrimary) {
            runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            callbacks.onCollapse()
        })
        col.addView(row1)

        val row2 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(quickActionTile(context, R.drawable.ic_zevu_timer, "5m Timer", false, ORANGE, textPrimary) {
            TimerEngine.startCountdown(5, "Focus 5m")
        })
        row2.addView(space(context, 7f))
        row2.addView(quickActionTile(context, R.drawable.ic_zevu_timer, "Stopwatch", false, EMERALD, textPrimary) {
            TimerEngine.startStopwatch("Stopwatch")
        })
        row2.addView(space(context, 7f))
        row2.addView(quickActionTile(context, R.drawable.ic_zevu_settings, "Settings", false, accent, textPrimary) {
            openMainApp(context)
            callbacks.onCollapse()
        })
        col.addView(row2)
        return col
    }

    private fun quickActionTile(
        context: Context,
        @DrawableRes iconRes: Int,
        title: String,
        active: Boolean,
        accent: Int,
        textPrimary: Int,
        onClick: () -> Unit
    ): LinearLayout {
        val bg = if (active) {
            glassSurface(
                context,
                14f,
                Color.argb(66, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.argb(38, Color.red(accent), Color.green(accent), Color.blue(accent)),
                strokeColor = Color.argb(130, Color.red(accent), Color.green(accent), Color.blue(accent))
            )
        } else {
            glassSurface(context, 14f)
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL
            background = rippleSurface(bg)
            isClickable = true
            isFocusable = true
            setPadding(context.dp(8f), context.dp(9f), context.dp(8f), context.dp(9f))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(iconView(context, iconRes, 15f, if (active) accent else textPrimary).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(5f)
            })
            addView(label(context, title, 11f, if (active) accent else textPrimary, medium = true))
            setOnClickListener { onClick() }
        }
    }

    // ── 2. MUSIC PLAYER CARD ─────────────────────────────────────────────────────
    private fun buildMusicCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(
                context,
                20f,
                Color.argb(56, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.argb(215, 13, 16, 25),
                strokeColor = Color.argb(82, Color.red(accent), Color.green(accent), Color.blue(accent))
            )
            setPadding(context.dp(12f), context.dp(12f), context.dp(12f), context.dp(11f))
        }

        // Top Row: Album Artwork + Metadata + Live Hardware Equalizer
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        }

        val artSize = context.dp(58f)
        val artBg = GradientDrawable().apply {
            cornerRadius = context.dpF(15f)
            setColor(Color.parseColor("#202738"))
            setStroke(context.dp(1f), Color.argb(65, 255, 255, 255))
        }
        top.addView(ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = artBg
            layoutParams = LinearLayout.LayoutParams(artSize, artSize).apply {
                marginEnd = context.dp(12f)
            }
            if (event.artwork != null) {
                setImageBitmap(event.artwork)
            } else {
                setImageResource(R.drawable.ic_zevu_play)
                imageTintList = ColorStateList.valueOf(accent)
                setPadding(context.dp(17f), context.dp(17f), context.dp(17f), context.dp(17f))
            }
            setOnClickListener { MediaSessionMonitor.openActiveMediaApp(context) }
        })

        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        meta.addView(label(context, event.title, 15.5f, textPrimary, bold = true))
        meta.addView(label(context, event.subtitle, 12.5f, TEXT_SECONDARY).apply {
            setPadding(0, context.dp(2f), 0, 0)
        })
        if (event.appName.isNotBlank()) {
            meta.addView(label(context, if (event.isPlaying) "Playing on ${event.appName}" else "Paused · ${event.appName}", 10f, accent, medium = true).apply {
                setPadding(0, context.dp(3f), 0, 0)
            })
        }
        top.addView(meta)

        // Real animated 4-bar EqualizerView (zero CPU when paused)
        top.addView(EqualizerView(context).apply {
            setBarColor(accent)
            setPlaying(event.isPlaying)
            layoutParams = LinearLayout.LayoutParams(context.dp(24f), context.dp(20f)).apply {
                marginStart = context.dp(8f)
            }
        })
        card.addView(top)

        // Interactive SeekBar + Tabular Elapsed/Total
        if (event.durationMs > 0L) {
            val sb = SeekBar(context).apply {
                max = 1000
                progress = ((event.positionMs.toFloat() / event.durationMs.toFloat()) * 1000f).toInt().coerceIn(0, 1000)
                isEnabled = event.canSeek
                progressTintList = ColorStateList.valueOf(accent)
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                progressBackgroundTintList = ColorStateList.valueOf(Color.argb(58, 255, 255, 255))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {}
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {
                        val frac = (s?.progress ?: 0) / 1000f
                        MediaSessionMonitor.seekTo((event.durationMs * frac).toLong())
                    }
                })
            }
            card.addView(sb)

            val times = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = context.dp(1f)
                    bottomMargin = context.dp(10f)
                }
            }
            times.addView(label(context, RustBridge.formatDuration(event.positionMs), 10.5f, TEXT_SECONDARY, tabular = true).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            times.addView(label(context, RustBridge.formatDuration(event.durationMs), 10.5f, TEXT_SECONDARY, tabular = true))
            card.addView(times)
        }

        // Transport Controls Row: [Shuffle] Prev [Play/Pause] Next [Repeat]
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        event.shuffleAction?.let { shuf ->
            controls.addView(iconCircleButton(context, R.drawable.ic_zevu_shuffle, 34f, 16f, Color.argb(24, 255, 255, 255), accent) {
                MediaSessionMonitor.sendCustomAction(shuf.actionKey)
            }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(10f) })
        }

        controls.addView(iconCircleButton(context, R.drawable.ic_zevu_prev, 40f, 20f, Color.argb(32, 255, 255, 255), textPrimary) {
            MediaSessionMonitor.skipPrevious()
        })

        controls.addView(
            iconCircleButton(
                context,
                if (event.isPlaying) R.drawable.ic_zevu_pause else R.drawable.ic_zevu_play,
                48f,
                22f,
                accent,
                Color.parseColor("#050608"),
                strokeColor = Color.argb(120, 255, 255, 255)
            ) { MediaSessionMonitor.playPause() }.apply {
                layoutParams = LinearLayout.LayoutParams(context.dp(48f), context.dp(48f)).apply {
                    marginStart = context.dp(16f)
                    marginEnd = context.dp(16f)
                }
            }
        )

        controls.addView(iconCircleButton(context, R.drawable.ic_zevu_next, 40f, 20f, Color.argb(32, 255, 255, 255), textPrimary) {
            MediaSessionMonitor.skipNext()
        })

        event.repeatAction?.let { rep ->
            controls.addView(iconCircleButton(context, R.drawable.ic_zevu_repeat, 34f, 16f, Color.argb(24, 255, 255, 255), accent) {
                MediaSessionMonitor.sendCustomAction(rep.actionKey)
            }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = context.dp(10f) })
        }
        card.addView(controls)
        return card
    }

    // ── 3. CHARGING CARD ─────────────────────────────────────────────────────────
    private fun buildChargingCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int
    ): View {
        val pct = event.batteryPercent ?: 0
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(
                context,
                18f,
                Color.argb(54, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.argb(215, 11, 18, 17),
                strokeColor = Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent))
            )
            setPadding(context.dp(14f), context.dp(12f), context.dp(14f), context.dp(12f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        }
        if (event.isCharging) {
            row.addView(iconView(context, R.drawable.ic_zevu_bolt, 26f, accent).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(10f)
            })
        }
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(label(context, event.title, 16f, textPrimary, bold = true))
        info.addView(label(context, event.body, 11.5f, TEXT_SECONDARY, maxLines = 2).apply {
            setPadding(0, context.dp(2f), 0, 0)
        })
        row.addView(info)
        row.addView(label(context, "$pct%", 28f, accent, bold = true, tabular = true))
        card.addView(row)

        card.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = pct.coerceIn(0, 100)
            progressTintList = ColorStateList.valueOf(accent)
            progressBackgroundTintList = ColorStateList.valueOf(Color.argb(46, 255, 255, 255))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(7f))
        })
        return card
    }

    // ── 4. CALL CARD ─────────────────────────────────────────────────────────────
    private fun buildCallCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int,
        callbacks: PanelCallbacks
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(14f), context.dp(12f), context.dp(14f), context.dp(12f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        }
        row.addView(ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(context.dp(46f), context.dp(46f)).apply {
                marginEnd = context.dp(12f)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#202738"))
                setStroke(context.dp(1f), accent)
            }
            clipToOutline = true
            scaleType = ImageView.ScaleType.CENTER_CROP
            if (event.artwork != null) setImageBitmap(event.artwork)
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
        meta.addView(label(context, event.title, 16f, textPrimary, bold = true))
        val sub = when {
            event.isMissedCall -> "Missed call · Tap to return"
            event.isOngoingCall -> "Ongoing call"
            else -> event.body.ifBlank { "Incoming call" }
        }
        meta.addView(label(context, sub, 12f, accent))
        row.addView(meta)
        card.addView(row)

        val btnRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        event.actions.take(2).forEach { act ->
            val bg = if (act.isDestructive) RED else accent
            btnRow.addView(pillButton(context, act.label, bg, Color.parseColor("#050608"), strokeColor = 0) {
                runCatching { act.pendingIntent?.send() }
                callbacks.onCollapse()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = context.dp(8f)
                }
            })
        }
        btnRow.addView(pillButton(context, "Open", Color.argb(38, 255, 255, 255), textPrimary) {
            runCatching { event.contentIntent?.send() }
            callbacks.onCollapse()
        })
        card.addView(btnRow)
        return card
    }

    // ── 5. NOTIFICATION / MESSAGE CARD ───────────────────────────────────────────
    private fun buildNotifCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int,
        isMessage: Boolean,
        callbacks: PanelCallbacks
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(72, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(13f), context.dp(11f), context.dp(13f), context.dp(11f))
        }
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(6f) }
        }
        if (event.artwork != null) {
            top.addView(ImageView(context).apply {
                setImageBitmap(event.artwork)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = glassSurface(context, if (isMessage) 99f else 11f)
                layoutParams = LinearLayout.LayoutParams(context.dp(36f), context.dp(36f)).apply {
                    marginEnd = context.dp(10f)
                }
            })
        }
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(label(context, event.title, 14.5f, textPrimary, bold = true))
        if (event.extraBadge.isNotBlank()) {
            info.addView(label(context, "${event.extraBadge} unread", 10f, accent, medium = true))
        }
        top.addView(info)
        card.addView(top)

        card.addView(label(context, event.body, 12.5f, TEXT_SECONDARY, maxLines = 4).apply {
            setLineSpacing(context.dpF(2f), 1f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        })

        // Inline Quick Reply bar when Android RemoteInput is present
        val replyAction = event.actions.firstOrNull { it.remoteInput != null && it.pendingIntent != null }
        if (replyAction != null && !event.sensitive) {
            val replyRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassSurface(context, 14f, Color.parseColor("#202738"), Color.parseColor("#171D29"))
                setPadding(context.dp(10f), context.dp(3f), context.dp(5f), context.dp(3f))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = context.dp(8f) }
            }
            val input = EditText(context).apply {
                hint = "Reply via ${event.appName}…"
                setHintTextColor(Color.argb(135, 160, 167, 181))
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                background = null
                imeOptions = EditorInfo.IME_ACTION_SEND
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            replyRow.addView(input)
            replyRow.addView(pillButton(context, "Send", accent, Color.parseColor("#050608"), strokeColor = 0) {
                val msg = input.text?.toString()?.trim().orEmpty()
                if (msg.isNotEmpty()) {
                    sendRemoteReply(context, replyAction, msg)
                    input.setText("")
                    callbacks.onDismissEvent(event.id)
                }
            })
            card.addView(replyRow)
        }

        val btnRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(pillButton(context, "Open", accent, Color.parseColor("#050608"), strokeColor = 0) {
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
            btnRow.addView(pillButton(context, act.label, Color.argb(36, 255, 255, 255), textPrimary) {
                runCatching { act.pendingIntent?.send() }
                callbacks.onCollapse()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = context.dp(8f) } })
        }

        btnRow.addView(pillButton(context, "Dismiss", Color.argb(38, 255, 85, 120), RED, strokeColor = Color.argb(80, 255, 85, 120)) {
            callbacks.onDismissEvent(event.id)
        })
        card.addView(btnRow)
        return card
    }

    // ── 6. DOWNLOAD CARD ─────────────────────────────────────────────────────────
    private fun buildDownloadCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int,
        callbacks: PanelCallbacks
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(80, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(13f), context.dp(12f), context.dp(13f), context.dp(12f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(8f) }
        }
        row.addView(iconView(context, R.drawable.ic_zevu_download, 22f, accent).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(10f)
        })
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(label(context, event.title, 14.5f, textPrimary, bold = true))
        info.addView(label(context, event.body, 11.5f, TEXT_SECONDARY))
        row.addView(info)
        if (event.progress != null && !event.isIndeterminate) {
            row.addView(label(context, "${(event.progress * 100f).toInt()}%", 18f, accent, bold = true, tabular = true))
        }
        card.addView(row)
        card.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            isIndeterminate = event.isIndeterminate
            progress = ((event.progress ?: 0f) * 100f).toInt().coerceIn(0, 100)
            progressTintList = ColorStateList.valueOf(accent)
            progressBackgroundTintList = ColorStateList.valueOf(Color.argb(42, 255, 255, 255))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(6f)).apply {
                bottomMargin = context.dp(10f)
            }
        })
        val btns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        btns.addView(pillButton(context, "Open", accent, Color.parseColor("#050608"), strokeColor = 0) {
            runCatching { event.contentIntent?.send() }
            callbacks.onCollapse()
        }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = context.dp(8f) } })
        btns.addView(pillButton(context, "Hide", Color.argb(34, 255, 255, 255), TEXT_SECONDARY) {
            callbacks.onDismissEvent(event.id)
        })
        card.addView(btns)
        return card
    }

    // ── 7. TIMER / STOPWATCH / ALARM CARD ────────────────────────────────────────
    private fun buildTimerCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int,
        callbacks: PanelCallbacks
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(85, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(14f), context.dp(12f), context.dp(14f), context.dp(12f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(8f) }
        }
        val left = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        left.addView(label(context, event.title, 13.5f, TEXT_SECONDARY, medium = true))
        left.addView(label(context, event.subtitle.ifBlank { event.body }, 28f, accent, bold = true, tabular = true))
        row.addView(left)
        row.addView(iconView(context, R.drawable.ic_zevu_timer, 24f, accent))
        card.addView(row)

        if (event.progress != null || event.isIndeterminate) {
            card.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                isIndeterminate = event.isIndeterminate
                progress = ((event.progress ?: 0f) * 100f).toInt().coerceIn(0, 100)
                progressTintList = ColorStateList.valueOf(accent)
                progressBackgroundTintList = ColorStateList.valueOf(Color.argb(42, 255, 255, 255))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(6f)).apply {
                    bottomMargin = context.dp(10f)
                }
            })
        }
        val btns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        if (event.id == "zevu_live_timer") {
            btns.addView(pillButton(context, if (event.isTimerRunning) "Pause" else "Resume", accent, Color.parseColor("#050608"), strokeColor = 0) {
                TimerEngine.togglePauseResume()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = context.dp(8f) } })
            btns.addView(pillButton(context, "Stop", Color.argb(38, 255, 85, 120), RED, strokeColor = Color.argb(75, 255, 85, 120)) {
                TimerEngine.stop()
            })
        } else {
            btns.addView(pillButton(context, "Dismiss", Color.argb(36, 255, 255, 255), textPrimary) {
                callbacks.onDismissEvent(event.id)
            })
        }
        card.addView(btns)
        return card
    }

    // ── 8. SYSTEM STATUS CARD ────────────────────────────────────────────────────
    private fun buildSystemCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int,
        callbacks: PanelCallbacks
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(75, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(14f), context.dp(11f), context.dp(14f), context.dp(11f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = if (event.progress != null) context.dp(8f) else 0 }
        }
        row.addView(label(context, event.title, 15.5f, textPrimary, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(label(context, event.subtitle, 13.5f, accent, bold = true, tabular = true))
        card.addView(row)
        if (event.progress != null) {
            card.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = (event.progress * 100f).toInt().coerceIn(0, 100)
                progressTintList = ColorStateList.valueOf(accent)
                progressBackgroundTintList = ColorStateList.valueOf(Color.argb(42, 255, 255, 255))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(6f))
            })
        }
        return card
    }

    private fun space(context: Context, widthDp: Float): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(context.dp(widthDp), 1)
    }

    private fun sendRemoteReply(context: Context, action: IslandAction, replyText: String) {
        val ri: RemoteInput = action.remoteInput ?: return
        val pi: PendingIntent = action.pendingIntent ?: return
        val intent = Intent()
        val bundle = Bundle().apply { putCharSequence(ri.resultKey, replyText) }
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
