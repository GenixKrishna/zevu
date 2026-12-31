package com.krishna.zevu.overlay.islands

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes

/**
 * Shared ZEVU v2.0.0 reference-driven design tokens for all independent Island components.
 */
object IslandDesignTokens {
    val AmoledBlack = Color.parseColor("#050508")
    val DeepViolet = Color.parseColor("#321B75")
    val ElectricPurple = Color.parseColor("#9164FF")
    val Lavender = Color.parseColor("#B7A0FF")
    val Cyan = Color.parseColor("#46DFFF")
    val Emerald = Color.parseColor("#40E5A0")
    val AlertRed = Color.parseColor("#FF4F6D")
    val TimerBlue = Color.parseColor("#3D9BFF")
    val TextPrimary = Color.parseColor("#F8F8FC")
    val TextSecondary = Color.parseColor("#A7A9B8")
    val GlassSurfaceDark = Color.parseColor("#14151E")
    val GlassElevated = Color.parseColor("#1F2030")

    fun Context.dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    fun Context.dpF(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    fun glassPill(
        context: Context,
        bgColor: Int = GlassElevated,
        radiusDp: Float = 99f,
        strokeColor: Int = Color.argb(45, 255, 255, 255),
        strokeDp: Float = 0.8f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = context.dpF(radiusDp)
        setColor(bgColor)
        if (strokeDp > 0f && Color.alpha(strokeColor) > 0) {
            setStroke(context.dp(strokeDp).coerceAtLeast(1), strokeColor)
        }
    }

    fun glassCircle(
        context: Context,
        bgColor: Int,
        strokeColor: Int = Color.argb(42, 255, 255, 255),
        strokeDp: Float = 0.8f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(bgColor)
        if (strokeDp > 0f && Color.alpha(strokeColor) > 0) {
            setStroke(context.dp(strokeDp).coerceAtLeast(1), strokeColor)
        }
    }

    fun ripple(bg: GradientDrawable, color: Int = Color.argb(65, 255, 255, 255)): RippleDrawable =
        RippleDrawable(ColorStateList.valueOf(color), bg, bg)

    fun label(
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

    fun icon(context: Context, @DrawableRes resId: Int, sizeDp: Float, tint: Int): ImageView =
        ImageView(context).apply {
            setImageResource(resId)
            imageTintList = ColorStateList.valueOf(tint)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(context.dp(sizeDp), context.dp(sizeDp))
        }

    fun circleIconBtn(
        context: Context,
        @DrawableRes resId: Int,
        sizeDp: Float,
        iconDp: Float,
        bgColor: Int,
        tint: Int,
        strokeColor: Int = Color.argb(40, 255, 255, 255),
        onClick: () -> Unit
    ): LinearLayout {
        val bg = glassCircle(context, bgColor, strokeColor)
        return LinearLayout(context).apply {
            gravity = Gravity.CENTER
            background = ripple(bg, Color.argb(80, Color.red(tint), Color.green(tint), Color.blue(tint)))
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(context.dp(sizeDp), context.dp(sizeDp))
            addView(icon(context, resId, iconDp, tint))
            setOnClickListener { onClick() }
        }
    }

    fun actionPill(
        context: Context,
        textValue: String,
        bgColor: Int,
        textColor: Int,
        strokeColor: Int = Color.argb(30, 255, 255, 255),
        onClick: () -> Unit
    ): TextView {
        val bg = glassPill(context, bgColor, 99f, strokeColor)
        return TextView(context).apply {
            text = textValue
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(textColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            background = ripple(bg)
            setPadding(context.dp(13f), context.dp(6.5f), context.dp(13f), context.dp(6.5f))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    fun space(context: Context, widthDp: Float): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(context.dp(widthDp), 1)
    }

    fun mixColor(c1: Int, c2: Int, ratio: Float): Int {
        val r = ratio.coerceIn(0f, 1f)
        val inv = 1f - r
        return Color.argb(
            (Color.alpha(c1) * inv + Color.alpha(c2) * r).toInt(),
            (Color.red(c1) * inv + Color.red(c2) * r).toInt(),
            (Color.green(c1) * inv + Color.green(c2) * r).toInt(),
            (Color.blue(c1) * inv + Color.blue(c2) * r).toInt()
        )
    }
}
