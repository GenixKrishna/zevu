package com.krishna.zevu.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.PerformanceProfile
import com.krishna.zevu.overlay.IslandOverlayService
import com.krishna.zevu.ui.components.GlassCard
import com.krishna.zevu.ui.components.SectionHeader
import com.krishna.zevu.ui.components.SettingSliderRow
import com.krishna.zevu.ui.components.StatusPill
import com.krishna.zevu.ui.theme.ZevuColors

@Composable
fun PerformanceCentreScreen() {
    val context = LocalContext.current
    val prefs = ZevuApp.instance.preferences
    val config by prefs.config.collectAsState()
    val fpsEngine = IslandOverlayService.activeFpsEngine
    val diag = fpsEngine?.diagnostics?.collectAsState()?.value

    val activeHz = diag?.activeRefreshRateHz ?: run {
        @Suppress("DEPRECATION")
        context.display?.refreshRate ?: 60f
    }
    val supportedModes = diag?.supportedRefreshRates?.takeIf { it.isNotEmpty() } ?: listOf(activeHz)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        SectionHeader(
            "Performance Centre",
            "Adaptive Choreographer timing matched to your display's real Hz."
        )

        // Real diagnostics (never fabricated)
        GlassCard(accentBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live Frame Diagnostics", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
                StatusPill(
                    label = if (diag?.isMeasuring == true) "Measuring" else "Idle",
                    color = if (diag?.isMeasuring == true) ZevuColors.Cyan else ZevuColors.TextSecondary
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCell(Modifier.weight(1f), "DISPLAY HZ", "${activeHz.toInt()} Hz", ZevuColors.Cyan)
                StatCell(Modifier.weight(1f), "TARGET FPS", "${(fpsEngine?.targetRefreshRateHz() ?: activeHz).toInt()} FPS", ZevuColors.Violet)
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCell(
                    Modifier.weight(1f),
                    "RENDERED FPS",
                    if ((diag?.totalMeasuredFrames ?: 0L) > 0L) "${"%.1f".format(diag?.measuredAvgFps ?: 0f)}" else "—",
                    ZevuColors.Green
                )
                StatCell(
                    Modifier.weight(1f),
                    "AVG FRAME TIME",
                    if ((diag?.totalMeasuredFrames ?: 0L) > 0L) "${"%.1f".format(diag?.avgFrameTimeMs ?: 0f)} ms" else "—",
                    ZevuColors.Violet
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCell(
                    Modifier.weight(1f),
                    "DROPPED FRAMES",
                    "${diag?.droppedFrames ?: 0}",
                    if ((diag?.droppedFrames ?: 0) > 5) ZevuColors.Orange else ZevuColors.TextPrimary
                )
                StatCell(Modifier.weight(1f), "THERMAL STATE", diag?.thermalLabel ?: "Nominal", ZevuColors.Orange)
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCell(
                    Modifier.weight(1f),
                    "BATTERY SAVER",
                    if (diag?.isPowerSaveMode == true) "Active" else "Off",
                    if (diag?.isPowerSaveMode == true) ZevuColors.Orange else ZevuColors.Green
                )
                StatCell(
                    Modifier.weight(1f),
                    "EFFECT TIER",
                    when (diag?.effectTier ?: 2) { 2 -> "Full"; 1 -> "Balanced"; else -> "Minimal" },
                    ZevuColors.Cyan
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Supported display modes: ${supportedModes.joinToString(" · ") { "${it.toInt()}Hz" }}\n" +
                    "Metrics are recorded only while the island actively animates (zero idle polling).",
                fontSize = 11.5.sp,
                color = ZevuColors.TextSecondary,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { fpsEngine?.resetMetrics() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Reset Frame Counters")
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("Performance Profiles", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
        Spacer(Modifier.height(8.dp))

        PerformanceProfile.entries.forEach { profile ->
            val selected = config.performanceProfile == profile
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) ZevuColors.Violet.copy(0.14f) else ZevuColors.Surface)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) ZevuColors.Violet else Color.White.copy(0.08f),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable { prefs.update { it.copy(performanceProfile = profile) } }
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(profile.title, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
                    if (selected) StatusPill("Active", ZevuColors.Violet)
                }
                Spacer(Modifier.height(3.dp))
                Text(profile.description, fontSize = 12.sp, color = ZevuColors.TextSecondary)
            }
        }

        if (config.performanceProfile == PerformanceProfile.CUSTOM) {
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Text("Custom Profile Tuning", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
                Spacer(Modifier.height(6.dp))
                SettingSliderRow(
                    "Preferred FPS Cap",
                    "${config.customPreferredFps} Hz",
                    config.customPreferredFps.toFloat(),
                    60f..144f,
                    { v -> prefs.update { it.copy(customPreferredFps = v.toInt()) } },
                    accent = ZevuColors.Cyan
                )
                SettingSliderRow(
                    "Visual Effects Complexity",
                    "${(config.customComplexity * 100).toInt()}%",
                    config.customComplexity,
                    0f..1f,
                    { v -> prefs.update { it.copy(customComplexity = v) } },
                    accent = ZevuColors.Cyan
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StatCell(modifier: Modifier, label: String, value: String, color: Color) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ZevuColors.Elevated.copy(0.65f))
            .padding(12.dp)
    ) {
        Text(label, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextSecondary, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}
