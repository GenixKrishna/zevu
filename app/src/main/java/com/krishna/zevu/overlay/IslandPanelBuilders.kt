package com.krishna.zevu.overlay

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
import com.krishna.zevu.core.LockscreenPrivacyMode
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.integrations.MediaSessionMonitor
import com.krishna.zevu.integrations.SpecialDaysEngine
import com.krishna.zevu.integrations.SystemEventMonitor
import com.krishna.zevu.integrations.TimerEngine
import com.krishna.zevu.integrations.WeatherManager
import com.krishna.zevu.ui.MainActivity
import java.util.Date
import java.util.Locale

class PanelCallbacks(
    val onCollapse: () -> Unit,
    val onDismissEvent: (String) -> Unit,
    val onPinToggle: (String) -> Unit,
    val onCycleEvent: (Int) -> Unit,
    val systemMonitor: SystemEventMonitor?,
    val isLocked: Boolean = false
)

/**
 * ZEVU v1.2.0 Liquid Glass Expanded Panel Builders.
 * Returns PanelHandle so the header live clock TextView can tick every second
 * WITHOUT recreating the entire expanded view hierarchy!
 */
class ExpandedPanelHandle(
    val root: View,
    val liveClockView: TextView?
)

object IslandPanelBuilders {

    private val GLASS_TOP = Color.parseColor("#1D2434")
    private val GLASS_BOT = Color.parseColor("#101520")
    private val GLASS_STROKE = Color.argb(40, 255, 255, 255)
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
        topColor: Int = GLASS_TOP,
        botColor: Int = GLASS_BOT,
        strokeColor: Int = GLASS_STROKE,
        strokeWidthDp: Float = 0.85f,
        alphaScale: Float = 0.88f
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

    private fun rippleSurface(bg: GradientDrawable, rippleColor: Int = Color.argb(55, 255, 255, 255)): RippleDrawable =
        RippleDrawable(ColorStateList.valueOf(rippleColor), bg, bg)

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

    private fun iconView(context: Context, @DrawableRes resId: Int, sizeDp: Float, tint: Int): ImageView =
        ImageView(context).apply {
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
            background = rippleSurface(bg, Color.argb(72, Color.red(tint), Color.green(tint), Color.blue(tint)))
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
        strokeColor: Int = Color.argb(30, 255, 255, 255),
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
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(textColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            background = rippleSurface(bg)
            setPadding(context.dp(13f), context.dp(6.5f), context.dp(13f), context.dp(6.5f))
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
    ): ExpandedPanelHandle {
        val textPrimary = config.textColorHex.toInt()
        val accent = ((event?.dominantColorHex ?: event?.accentHex) ?: config.accentColorHex).toInt()
        val pad = context.dp(config.contentPaddingDp.coerceIn(12f, 20f))

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, context.dp(11f), pad, context.dp(10f))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // ── HEADER: ZEVU Brand Mark + Live Clock w/ Seconds + Switcher / Pin / Close ──
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(9f) }
        }

        header.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_zevu_brand_mark)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(context.dp(20f), context.dp(20f)).apply {
                marginEnd = context.dp(7f)
            }
        })

        val liveClockText = label(
            context,
            ClockFormatter.formatTime(context, includeSeconds = config.showSecondsInClock, includePeriod = false),
            12.5f,
            textPrimary,
            bold = true,
            tabular = true
        )
        header.addView(liveClockText)

        if (callbacks.isLocked) {
            header.addView(label(context, " · LOCK", 9f, CYAN, bold = true).apply { letterSpacing = 0.08f })
        }

        header.addView(View(context).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })

        if (eventCount > 1) {
            header.addView(pillButton(context, "1/$eventCount ▸", Color.argb(34, 255, 255, 255), textPrimary) {
                callbacks.onCycleEvent(1)
            }.apply {
                setPadding(context.dp(8f), context.dp(3f), context.dp(8f), context.dp(3f))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = context.dp(6f)
                }
            })
        }

        if (event != null) {
            header.addView(iconCircleButton(
                context, R.drawable.ic_zevu_pin, 25f, 12.5f,
                if (event.pinned) Color.argb(56, Color.red(accent), Color.green(accent), Color.blue(accent)) else Color.argb(26, 255, 255, 255),
                if (event.pinned) accent else TEXT_SECONDARY
            ) { callbacks.onPinToggle(event.id) }.apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(6f)
            })
        }

        header.addView(iconCircleButton(
            context, R.drawable.ic_zevu_close, 25f, 13.5f,
            Color.argb(26, 255, 255, 255), TEXT_SECONDARY
        ) { callbacks.onCollapse() })
        root.addView(header)

        // ── MAIN CONTENT ─────────────────────────────────────────────────────────
        val contentView = when {
            event == null -> buildSmartDashboard(context, textPrimary, accent, config, callbacks)
            event.type == EventType.MEDIA -> buildMusicCard(context, event, textPrimary, accent)
            event.type == EventType.CHARGING -> buildChargingCard(context, event, textPrimary, accent)
            event.type == EventType.CALL -> buildCallCard(context, event, textPrimary, accent, config, callbacks)
            event.type == EventType.MESSAGE -> buildNotificationCard(context, event, textPrimary, accent, isMessage = true, config = config, callbacks = callbacks)
            event.type == EventType.NOTIFICATION -> buildNotificationCard(context, event, textPrimary, accent, isMessage = false, config = config, callbacks = callbacks)
            event.isDownload -> buildDownloadCard(context, event, textPrimary, accent, callbacks)
            event.type == EventType.TIMER_ACTIVITY || event.type == EventType.ALARM_URGENT ->
                buildTimerCard(context, event, textPrimary, accent, callbacks)
            event.type == EventType.SYSTEM_STATUS -> buildSystemCard(context, event, textPrimary, accent)
            else -> buildSmartDashboard(context, textPrimary, accent, config, callbacks)
        }
        root.addView(contentView)

        // ── FOOTER ───────────────────────────────────────────────────────────────
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dp(9f) }
        }
        footer.addView(TextView(context).apply {
            text = if (event == null) "Open ZEVU Studio" else "Swipe up · ZEVU Studio"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setTextColor(if (event == null) CYAN else Color.argb(145, 160, 167, 181))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                openMainApp(context)
                callbacks.onCollapse()
            }
        })
        footer.addView(label(context, "Made by Krishna", 9.5f, Color.argb(175, 160, 167, 181), medium = true).apply {
            letterSpacing = 0.03f
        })
        root.addView(footer)

        return ExpandedPanelHandle(root, liveClockText)
    }

    // ── SMART INFORMATION DASHBOARD (Default Expanded State) ─────────────────────
    private fun buildSmartDashboard(
        context: Context,
        textPrimary: Int,
        accent: Int,
        config: IslandConfig,
        callbacks: PanelCallbacks
    ): View {
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val sys = callbacks.systemMonitor?.snapshot?.value

        // 1. Date & Battery Strip
        val dateCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassSurface(context, 16f, strokeColor = Color.argb(46, 167, 139, 250))
            setPadding(context.dp(12f), context.dp(9f), context.dp(12f), context.dp(9f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(8f) }
        }
        val dateCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        dateCol.addView(label(context, ClockFormatter.formatFullDate(), 13f, textPrimary, bold = true))
        dateCol.addView(label(context, "Your Screen. Your Island. Your Experience.", 9.5f, TEXT_SECONDARY))
        dateCard.addView(dateCol)

        if (sys != null) {
            val battColor = if (sys.isCharging) EMERALD else if (sys.batteryPercent <= 15) RED else CYAN
            val battPill = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassSurface(
                    context, 99f,
                    Color.argb(44, Color.red(battColor), Color.green(battColor), Color.blue(battColor)),
                    Color.argb(24, Color.red(battColor), Color.green(battColor), Color.blue(battColor)),
                    strokeColor = Color.argb(95, Color.red(battColor), Color.green(battColor), Color.blue(battColor))
                )
                setPadding(context.dp(9f), context.dp(4.5f), context.dp(10f), context.dp(4.5f))
            }
            if (sys.isCharging) {
                battPill.addView(iconView(context, R.drawable.ic_zevu_bolt, 12f, battColor).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(3f)
                })
            }
            battPill.addView(label(context, "${sys.batteryPercent}%", 12f, battColor, bold = true, tabular = true))
            dateCard.addView(battPill)
        }
        col.addView(dateCard)

        // 2. Weather Card (ONLY if enabled — never invents temperatures!)
        if (config.weatherEnabled) {
            val wx = WeatherManager.weather.value
            val wxCard = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassSurface(context, 15f, strokeColor = Color.argb(56, 54, 217, 255))
                setPadding(context.dp(12f), context.dp(8f), context.dp(12f), context.dp(8f))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = context.dp(8f) }
            }
            if (wx.available && wx.temperatureC != null) {
                wxCard.addView(label(context, wx.iconSymbol, 18f, CYAN).apply {
                    setPadding(0, 0, context.dp(9f), 0)
                })
                val wInfo = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val loc = wx.cityName.ifBlank { config.weatherCity }
                wInfo.addView(label(context, "${wx.condition} · $loc", 12f, textPrimary, medium = true))
                val metaParts = buildList {
                    wx.feelsLikeC?.let { add("Feels ${it.toInt()}°C") }
                    wx.humidityPercent?.let { add("$it% hum") }
                    if (wx.updatedAtMs > 0L) add(ClockFormatter.formatTime(context, Date(wx.updatedAtMs), includeSeconds = false))
                }
                wInfo.addView(label(context, metaParts.joinToString(" · "), 9.5f, TEXT_SECONDARY))
                wxCard.addView(wInfo)
                wxCard.addView(label(context, "${wx.temperatureC.toInt()}°", 21f, CYAN, bold = true, tabular = true))
            } else {
                wxCard.addView(label(context, "Weather: ${wx.statusMessage}", 11f, TEXT_SECONDARY).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                wxCard.addView(label(context, config.weatherCity, 10f, CYAN))
            }
            col.addView(wxCard)
        }

        // 3. Special Day / Indian Festival Card (ONLY shown when today IS a special day!)
        if (config.specialDaysEnabled) {
            val day = SpecialDaysEngine.today()
            if (day != null) {
                val sdColor = day.kind.accentHex.toInt()
                val sdCard = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = glassSurface(
                        context, 14f,
                        Color.argb(46, Color.red(sdColor), Color.green(sdColor), Color.blue(sdColor)),
                        Color.argb(26, Color.red(sdColor), Color.green(sdColor), Color.blue(sdColor)),
                        strokeColor = Color.argb(95, Color.red(sdColor), Color.green(sdColor), Color.blue(sdColor))
                    )
                    setPadding(context.dp(12f), context.dp(7f), context.dp(12f), context.dp(7f))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = context.dp(8f) }
                }
                sdCard.addView(label(context, day.title, 12f, textPrimary, bold = true).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                sdCard.addView(label(context, day.kind.label, 9.5f, sdColor, bold = true))
                col.addView(sdCard)
            }
        }

        // 4. Quick Actions 3×2 balanced glass grid
        val row1 = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(7f) }
        }
        val torchOn = sys?.isTorchOn == true
        row1.addView(quickTile(context, R.drawable.ic_zevu_torch, if (torchOn) "Torch On" else "Torch", torchOn, ORANGE, textPrimary) {
            callbacks.systemMonitor?.toggleFlashlight()
        })
        row1.addView(space(context, 7f))
        row1.addView(quickTile(context, R.drawable.ic_zevu_wifi, "Wi-Fi", sys?.isWifiConnected == true, CYAN, textPrimary) {
            runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            callbacks.onCollapse()
        })
        row1.addView(space(context, 7f))
        row1.addView(quickTile(context, R.drawable.ic_zevu_bt, "Bluetooth", sys?.isBluetoothOn == true, VIOLET, textPrimary) {
            runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            callbacks.onCollapse()
        })
        col.addView(row1)

        val row2 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(quickTile(context, R.drawable.ic_zevu_timer, "5m Timer", false, ORANGE, textPrimary) {
            TimerEngine.startCountdown(5, "Focus 5m")
        })
        row2.addView(space(context, 7f))
        row2.addView(quickTile(context, R.drawable.ic_zevu_timer, "Stopwatch", false, EMERALD, textPrimary) {
            TimerEngine.startStopwatch("Stopwatch")
        })
        row2.addView(space(context, 7f))
        row2.addView(quickTile(context, R.drawable.ic_zevu_settings, "Settings", false, accent, textPrimary) {
            openMainApp(context)
            callbacks.onCollapse()
        })
        col.addView(row2)
        return col
    }

    private fun quickTile(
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
                context, 13f,
                Color.argb(68, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.argb(38, Color.red(accent), Color.green(accent), Color.blue(accent)),
                strokeColor = Color.argb(130, Color.red(accent), Color.green(accent), Color.blue(accent))
            )
        } else glassSurface(context, 13f)
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rippleSurface(bg)
            isClickable = true
            isFocusable = true
            setPadding(context.dp(6f), context.dp(8.5f), context.dp(6f), context.dp(8.5f))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(iconView(context, iconRes, 14f, if (active) accent else textPrimary).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(5f)
            })
            addView(label(context, title, 10.5f, if (active) accent else textPrimary, medium = true))
            setOnClickListener { onClick() }
        }
    }

    // ── PREMIUM REDESIGNED MUSIC PLAYER CARD ─────────────────────────────────────
    private fun buildMusicCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(
                context, 20f,
                Color.argb(82, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.argb(228, 10, 14, 22),
                strokeColor = Color.argb(115, Color.red(accent), Color.green(accent), Color.blue(accent)),
                strokeWidthDp = 1.0f
            )
            setPadding(context.dp(13f), context.dp(12f), context.dp(13f), context.dp(12f))
        }

        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10f) }
        }

        val artSize = context.dp(64f)
        val artBg = GradientDrawable().apply {
            cornerRadius = context.dpF(16f)
            setColor(Color.parseColor("#202838"))
            setStroke(context.dp(1f), Color.argb(80, 255, 255, 255))
        }
        top.addView(ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = artBg
            layoutParams = LinearLayout.LayoutParams(artSize, artSize).apply { marginEnd = context.dp(12f) }
            if (event.artwork != null) setImageBitmap(event.artwork)
            else {
                setImageResource(R.drawable.ic_zevu_play)
                imageTintList = ColorStateList.valueOf(accent)
                setPadding(context.dp(18f), context.dp(18f), context.dp(18f), context.dp(18f))
            }
            setOnClickListener { MediaSessionMonitor.openActiveMediaApp(context) }
        })

        val meta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        meta.addView(label(context, event.title, 16f, textPrimary, bold = true))
        meta.addView(label(context, event.subtitle, 12.5f, Color.argb(215, 224, 230, 244)).apply {
            setPadding(0, context.dp(2f), 0, 0)
        })
        // Music app chip with real app icon
        val appChip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(5f), 0, 0)
        }
        if (event.appIcon != null) {
            appChip.addView(ImageView(context).apply {
                setImageBitmap(event.appIcon)
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(context.dp(13f), context.dp(13f)).apply {
                    marginEnd = context.dp(5f)
                }
            })
        }
        appChip.addView(label(context, event.appName.ifBlank { "Media Player" }, 10f, accent, medium = true))
        meta.addView(appChip)
        top.addView(meta)

        top.addView(EqualizerView(context).apply {
            setBarColor(accent)
            setPlaying(event.isPlaying)
            layoutParams = LinearLayout.LayoutParams(context.dp(24f), context.dp(20f)).apply {
                marginStart = context.dp(8f)
            }
        })
        card.addView(top)

        if (event.durationMs > 0L) {
            card.addView(SeekBar(context).apply {
                max = 1000
                progress = ((event.positionMs.toFloat() / event.durationMs.toFloat()) * 1000f).toInt().coerceIn(0, 1000)
                isEnabled = event.canSeek
                progressTintList = ColorStateList.valueOf(accent)
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                progressBackgroundTintList = ColorStateList.valueOf(Color.argb(62, 255, 255, 255))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {}
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {
                        MediaSessionMonitor.seekTo((event.durationMs * ((s?.progress ?: 0) / 1000f)).toLong())
                    }
                })
            })
            val times = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = context.dp(1f); bottomMargin = context.dp(10f) }
            }
            times.addView(label(context, RustBridge.formatDuration(event.positionMs), 10.5f, TEXT_SECONDARY, tabular = true).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            times.addView(label(context, RustBridge.formatDuration(event.durationMs), 10.5f, TEXT_SECONDARY, tabular = true))
            card.addView(times)
        }

        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        event.shuffleAction?.let { shuf ->
            controls.addView(iconCircleButton(context, R.drawable.ic_zevu_shuffle, 34f, 15.5f, Color.argb(26, 255, 255, 255), accent) {
                MediaSessionMonitor.sendCustomAction(shuf.actionKey)
            }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(10f) })
        }
        controls.addView(iconCircleButton(context, R.drawable.ic_zevu_prev, 40f, 20f, Color.argb(34, 255, 255, 255), textPrimary) {
            MediaSessionMonitor.skipPrevious()
        })
        controls.addView(iconCircleButton(
            context,
            if (event.isPlaying) R.drawable.ic_zevu_pause else R.drawable.ic_zevu_play,
            50f, 23f, accent, Color.parseColor("#050608"), strokeColor = Color.argb(130, 255, 255, 255)
        ) { MediaSessionMonitor.playPause() }.apply {
            layoutParams = LinearLayout.LayoutParams(context.dp(50f), context.dp(50f)).apply {
                marginStart = context.dp(16f); marginEnd = context.dp(16f)
            }
        })
        controls.addView(iconCircleButton(context, R.drawable.ic_zevu_next, 40f, 20f, Color.argb(34, 255, 255, 255), textPrimary) {
            MediaSessionMonitor.skipNext()
        })
        event.repeatAction?.let { rep ->
            controls.addView(iconCircleButton(context, R.drawable.ic_zevu_repeat, 34f, 15.5f, Color.argb(26, 255, 255, 255), accent) {
                MediaSessionMonitor.sendCustomAction(rep.actionKey)
            }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = context.dp(10f) })
        }
        card.addView(controls)
        return card
    }

    // ── SMART NOTIFICATION / MESSAGE CARD (App Icon + Sender + Attachment Preview) ──
    private fun buildNotificationCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int,
        isMessage: Boolean,
        config: IslandConfig,
        callbacks: PanelCallbacks
    ): View {
        val lockPrivacy = if (callbacks.isLocked) config.lockscreenPrivacyMode else LockscreenPrivacyMode.FULL
        val hideBody = lockPrivacy != LockscreenPrivacyMode.FULL || event.sensitive
        val hideSender = lockPrivacy == LockscreenPrivacyMode.ICON_ONLY || lockPrivacy == LockscreenPrivacyMode.HIDE_ALL

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(82, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(13f), context.dp(11f), context.dp(13f), context.dp(11f))
        }

        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(7f) }
        }

        val leadingBmp = event.artwork ?: event.appIcon
        if (leadingBmp != null) {
            top.addView(ImageView(context).apply {
                setImageBitmap(leadingBmp)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = glassSurface(context, if (isMessage) 99f else 10f)
                layoutParams = LinearLayout.LayoutParams(context.dp(38f), context.dp(38f)).apply {
                    marginEnd = context.dp(10f)
                }
            })
        }

        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleText = when {
            hideSender -> event.appName.ifBlank { "Notification" }
            event.senderName.isNotBlank() -> event.senderName
            else -> event.title
        }
        info.addView(label(context, titleText, 14.5f, textPrimary, bold = true))
        val subLine = buildString {
            append(event.appName)
            if (event.extraBadge.isNotBlank()) append(" · ${event.extraBadge}")
            append(" · ")
            append(ClockFormatter.formatTime(context, Date(event.timestampMs), includeSeconds = false))
        }
        info.addView(label(context, subLine, 10f, accent, medium = true))
        top.addView(info)

        // Small real app badge when avatar artwork is also shown
        if (event.artwork != null && event.appIcon != null) {
            top.addView(ImageView(context).apply {
                setImageBitmap(event.appIcon)
                layoutParams = LinearLayout.LayoutParams(context.dp(18f), context.dp(18f))
            })
        }
        card.addView(top)

        val bodyText = when {
            lockPrivacy == LockscreenPrivacyMode.HIDE_ALL -> "Private notification hidden on lockscreen"
            lockPrivacy == LockscreenPrivacyMode.ICON_ONLY -> "Unlock device to view notification"
            lockPrivacy == LockscreenPrivacyMode.SENDER_ONLY -> "New message · Unlock to preview"
            event.sensitive -> "Hidden by ZEVU Privacy Mode"
            else -> event.body
        }
        card.addView(label(context, bodyText, 12.5f, TEXT_SECONDARY, maxLines = 4).apply {
            setLineSpacing(context.dpF(2f), 1f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(9f) }
        })

        // Safe rounded attachment / photo / snap preview when exposed by Android notification API
        if (!hideBody && event.attachmentBitmap != null) {
            card.addView(ImageView(context).apply {
                setImageBitmap(event.attachmentBitmap)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = glassSurface(context, 14f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, context.dp(110f)
                ).apply { bottomMargin = context.dp(9f) }
            })
        }

        // Inline Quick Reply only when unlocked and RemoteInput exists
        val replyAction = event.actions.firstOrNull { it.remoteInput != null && it.pendingIntent != null }
        if (replyAction != null && !hideBody) {
            val replyRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassSurface(context, 14f, Color.parseColor("#202838"), Color.parseColor("#171E2B"))
                setPadding(context.dp(10f), context.dp(3f), context.dp(5f), context.dp(3f))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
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

    private fun buildChargingCard(context: Context, event: IslandEvent, textPrimary: Int, accent: Int): View {
        val pct = event.batteryPercent ?: 0
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(
                context, 18f,
                Color.argb(56, Color.red(accent), Color.green(accent), Color.blue(accent)),
                Color.argb(220, 10, 18, 16),
                strokeColor = Color.argb(100, Color.red(accent), Color.green(accent), Color.blue(accent))
            )
            setPadding(context.dp(14f), context.dp(12f), context.dp(14f), context.dp(12f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = context.dp(9f)
            }
        }
        if (event.isCharging) row.addView(iconView(context, R.drawable.ic_zevu_bolt, 24f, accent).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = context.dp(9f)
        })
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(label(context, event.title, 15.5f, textPrimary, bold = true))
        info.addView(label(context, event.body, 11.5f, TEXT_SECONDARY, maxLines = 2))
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

    private fun buildCallCard(
        context: Context,
        event: IslandEvent,
        textPrimary: Int,
        accent: Int,
        config: IslandConfig,
        callbacks: PanelCallbacks
    ): View {
        val lockHide = callbacks.isLocked && config.lockscreenPrivacyMode == LockscreenPrivacyMode.HIDE_ALL
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(14f), context.dp(12f), context.dp(14f), context.dp(12f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = context.dp(10f)
            }
        }
        row.addView(ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(context.dp(46f), context.dp(46f)).apply { marginEnd = context.dp(12f) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#202838"))
                setStroke(context.dp(1f), accent)
            }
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
        meta.addView(label(context, if (lockHide) "Incoming Call" else event.title, 16f, textPrimary, bold = true))
        val sub = when {
            event.isMissedCall -> "Missed call · Tap to return"
            event.isOngoingCall -> "Ongoing call"
            else -> "Incoming call"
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
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = context.dp(8f) }
            })
        }
        btnRow.addView(pillButton(context, "Open", Color.argb(38, 255, 255, 255), textPrimary) {
            runCatching { event.contentIntent?.send() }
            callbacks.onCollapse()
        })
        card.addView(btnRow)
        return card
    }

    private fun buildDownloadCard(context: Context, event: IslandEvent, textPrimary: Int, accent: Int, callbacks: PanelCallbacks): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(80, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(13f), context.dp(12f), context.dp(13f), context.dp(12f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = context.dp(8f)
            }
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
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(6f)).apply { bottomMargin = context.dp(10f) }
        })
        val btns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        btns.addView(pillButton(context, "Open", accent, Color.parseColor("#050608"), strokeColor = 0) {
            runCatching { event.contentIntent?.send() }
            callbacks.onCollapse()
        }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = context.dp(8f) } })
        btns.addView(pillButton(context, "Hide", Color.argb(34, 255, 255, 255), TEXT_SECONDARY) { callbacks.onDismissEvent(event.id) })
        card.addView(btns)
        return card
    }

    private fun buildTimerCard(context: Context, event: IslandEvent, textPrimary: Int, accent: Int, callbacks: PanelCallbacks): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(85, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(14f), context.dp(12f), context.dp(14f), context.dp(12f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = context.dp(8f)
            }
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
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(6f)).apply { bottomMargin = context.dp(10f) }
            })
        }
        val btns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        if (event.id == "zevu_live_timer") {
            btns.addView(pillButton(context, if (event.isTimerRunning) "Pause" else "Resume", accent, Color.parseColor("#050608"), strokeColor = 0) {
                TimerEngine.togglePauseResume()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = context.dp(8f) } })
            btns.addView(pillButton(context, "Stop", Color.argb(38, 255, 85, 120), RED, strokeColor = Color.argb(75, 255, 85, 120)) { TimerEngine.stop() })
        } else {
            btns.addView(pillButton(context, "Dismiss", Color.argb(36, 255, 255, 255), textPrimary) { callbacks.onDismissEvent(event.id) })
        }
        card.addView(btns)
        return card
    }

    private fun buildSystemCard(context: Context, event: IslandEvent, textPrimary: Int, accent: Int): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassSurface(context, 18f, strokeColor = Color.argb(75, Color.red(accent), Color.green(accent), Color.blue(accent)))
            setPadding(context.dp(14f), context.dp(11f), context.dp(14f), context.dp(11f))
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = if (event.progress != null) context.dp(8f) else 0
            }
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
        val ri = action.remoteInput ?: return
        val pi = action.pendingIntent ?: return
        val intent = Intent()
        val bundle = Bundle().apply { putCharSequence(ri.resultKey, replyText) }
        android.app.RemoteInput.addResultsToIntent(arrayOf(ri), intent, bundle)
        runCatching { pi.send(context, 0, intent) }
    }

    private fun openMainApp(context: Context) {
        runCatching {
            context.startActivity(Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            })
        }
    }
}
