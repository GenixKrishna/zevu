package com.krishna.zevu.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.ui.theme.ZevuColors

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val borderBrush = if (accentBorder) {
        Brush.linearGradient(listOf(ZevuColors.Violet.copy(0.55f), ZevuColors.Cyan.copy(0.35f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(0.09f), Color.White.copy(0.04f)))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ZevuColors.Surface.copy(alpha = 0.94f))
            .border(1.dp, borderBrush, shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)) {
        Text(
            text = title,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            color = ZevuColors.TextPrimary,
            letterSpacing = (-0.4).sp
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = ZevuColors.TextSecondary
            )
        }
    }
}

@Composable
fun StatusPill(label: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(99.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = color
        )
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: Color = ZevuColors.Violet
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 12.sp, color = ZevuColors.TextSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ZevuColors.Background,
                checkedTrackColor = accent,
                uncheckedThumbColor = ZevuColors.TextSecondary,
                uncheckedTrackColor = ZevuColors.Elevated,
                uncheckedBorderColor = Color.White.copy(0.12f)
            )
        )
    }
}

@Composable
fun SettingSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    accent: Color = ZevuColors.Violet
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = ZevuColors.TextPrimary)
            Text(
                text = valueLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = ZevuColors.Elevated
            )
        )
    }
}

/**
 * Interactive live preview of the user's configured ZEVU Dynamic Island.
 * Tap to toggle between collapsed pill and expanded island window.
 */
@Composable
fun LiveIslandPreview(
    config: IslandConfig,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val stiffness = (if (config.reducedMotion) Spring.StiffnessHigh else Spring.StiffnessMediumLow) *
        config.animationSpeed.coerceIn(0.6f, 1.6f)
    val damping = if (config.reducedMotion) Spring.DampingRatioNoBouncy else Spring.DampingRatioLowBouncy

    val targetW = if (expanded) 300.dp else config.pillWidthDp.coerceIn(112f, 220f).dp
    val targetH = if (expanded) 136.dp else config.pillHeightDp.coerceIn(32f, 46f).dp
    val targetR = if (expanded) config.cornerRadiusDp.coerceIn(18f, 34f).dp else (targetH / 2)

    val animW by animateDpAsState(targetW, spring(damping, stiffness), label = "pw")
    val animH by animateDpAsState(targetH, spring(damping, stiffness), label = "ph")
    val animR by animateDpAsState(targetR, spring(damping, stiffness), label = "pr")

    val accent = Color(config.accentColorHex)
    val bg = Color(config.bgColorHex).copy(alpha = config.transparency.coerceIn(0.7f, 1f))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E111A), Color(0xFF07090E))
                )
            )
            .border(1.dp, Color.White.copy(0.08f), RoundedCornerShape(24.dp))
            .padding(vertical = 22.dp, horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(animW)
                .height(animH)
                .clip(RoundedCornerShape(animR))
                .background(bg)
                .border(
                    width = config.borderThicknessDp.coerceIn(0.5f, 2.2f).dp,
                    brush = Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = 0.85f),
                            ZevuColors.Cyan.copy(alpha = 0.55f)
                        )
                    ),
                    shape = RoundedCornerShape(animR)
                )
                .clickable { expanded = !expanded }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = if (expanded) Alignment.TopStart else Alignment.Center
        ) {
            if (!expanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = if (config.showZevuMarkInIdle) "ZEVU" else "Active",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(config.textColorHex),
                            letterSpacing = 1.2.sp
                        )
                    }
                    Text(
                        text = "▂▆▄",
                        fontSize = 10.sp,
                        color = accent
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE PREVIEW",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Tap to collapse",
                            fontSize = 10.sp,
                            color = ZevuColors.TextSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "ZEVU Dynamic Island",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(config.textColorHex),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Morphing · Spring Physics · Adaptive Hz",
                        fontSize = 11.5.sp,
                        color = ZevuColors.TextSecondary
                    )
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Made by Krishna",
                            fontSize = 9.5.sp,
                            color = ZevuColors.TextSecondary.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (expanded) "Tap pill to test collapse spring" else "Tap pill to test expand morph",
            fontSize = 11.5.sp,
            color = ZevuColors.TextSecondary
        )
    }
}
