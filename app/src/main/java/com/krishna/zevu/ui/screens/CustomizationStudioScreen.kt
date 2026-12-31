package com.krishna.zevu.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.IslandThemePreset
import com.krishna.zevu.integrations.WeatherManager
import kotlinx.coroutines.launch
import com.krishna.zevu.ui.components.GlassCard
import com.krishna.zevu.ui.components.LiveIslandPreview
import com.krishna.zevu.ui.components.SectionHeader
import com.krishna.zevu.ui.components.SettingSliderRow
import com.krishna.zevu.ui.components.SettingToggleRow
import com.krishna.zevu.ui.theme.ZevuColors

@Composable
fun CustomizationStudioScreen() {
    val context = LocalContext.current
    val prefs = ZevuApp.instance.preferences
    val config by prefs.config.collectAsState()
    val weather by WeatherManager.weather.collectAsState()
    val scope = rememberCoroutineScope()

    val accentSwatches = listOf(
        0xFFA78BFA to "Violet",
        0xFF36D9FF to "Cyan",
        0xFF35E6A5 to "Green",
        0xFFFF5578 to "Red",
        0xFFFFAD42 to "Orange",
        0xFF4F8CFF to "Blue",
        0xFFF5F7FF to "White"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        SectionHeader("Customization Studio", "Tune geometry, themes, glassmorphism & spring motion.")

        LiveIslandPreview(config = config)

        Spacer(Modifier.height(14.dp))
        // Themes
        GlassCard {
            Text("Theme Presets", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IslandThemePreset.entries.filter { it != IslandThemePreset.CUSTOM }.forEach { preset ->
                    val selected = config.themePresetId == preset.id
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(preset.bgHex))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Color(preset.accentHex) else Color.White.copy(0.14f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { prefs.applyThemePreset(preset) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Color(preset.accentHex))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(preset.title, fontSize = 11.5.sp, color = Color(preset.textHex), fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Custom Accent Colour", fontSize = 12.5.sp, color = ZevuColors.TextSecondary)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                accentSwatches.forEach { (hex, label) ->
                    val active = config.accentColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (active) 3.dp else 1.dp,
                                color = if (active) Color.White else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable {
                                prefs.update { it.copy(themePresetId = IslandThemePreset.CUSTOM.id, accentColorHex = hex) }
                            }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        // Position & Size
        GlassCard {
            Text("Position & Size", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            SettingSliderRow(
                "Horizontal Alignment",
                when {
                    config.horizontalAlign < -0.15f -> "Left"
                    config.horizontalAlign > 0.15f -> "Right"
                    else -> "Centre"
                },
                config.horizontalAlign,
                -1f..1f,
                { v -> prefs.update { it.copy(horizontalAlign = v) } }
            )
            SettingSliderRow(
                "Vertical Offset",
                "${config.verticalOffsetDp.toInt()} dp",
                config.verticalOffsetDp,
                0f..48f,
                { v -> prefs.update { it.copy(verticalOffsetDp = v) } }
            )
            SettingSliderRow(
                "Collapsed Width",
                "${config.pillWidthDp.toInt()} dp",
                config.pillWidthDp,
                100f..220f,
                { v -> prefs.update { it.copy(pillWidthDp = v) } }
            )
            SettingSliderRow(
                "Collapsed Height",
                "${config.pillHeightDp.toInt()} dp",
                config.pillHeightDp,
                30f..46f,
                { v -> prefs.update { it.copy(pillHeightDp = v) } }
            )
            SettingSliderRow(
                "Expanded Height Ratio",
                "${(config.expandedHeightRatio * 100).toInt()}%",
                config.expandedHeightRatio,
                0.24f..0.36f,
                { v -> prefs.update { it.copy(expandedHeightRatio = v) } }
            )
            SettingSliderRow(
                "Corner Radius",
                "${config.cornerRadiusDp.toInt()} dp",
                config.cornerRadiusDp,
                18f..38f,
                { v -> prefs.update { it.copy(cornerRadiusDp = v) } }
            )
            SettingSliderRow(
                "Content Padding",
                "${config.contentPaddingDp.toInt()} dp",
                config.contentPaddingDp,
                10f..24f,
                { v -> prefs.update { it.copy(contentPaddingDp = v) } }
            )
        }

        Spacer(Modifier.height(12.dp))
        // Appearance
        GlassCard {
            Text("Surface & Glow", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            SettingSliderRow(
                "Opacity",
                "${(config.transparency * 100).toInt()}%",
                config.transparency,
                0.70f..1.0f,
                { v -> prefs.update { it.copy(transparency = v) } }
            )
            SettingSliderRow(
                "Blur Intensity",
                "${(config.blurIntensity * 100).toInt()}%",
                config.blurIntensity,
                0f..1f,
                { v -> prefs.update { it.copy(blurIntensity = v) } }
            )
            SettingSliderRow(
                "Ambient Glow",
                "${(config.glowIntensity * 100).toInt()}%",
                config.glowIntensity,
                0f..1f,
                { v -> prefs.update { it.copy(glowIntensity = v) } }
            )
            SettingSliderRow(
                "Drop Shadow Intensity",
                "${(config.shadowIntensity * 100).toInt()}%",
                config.shadowIntensity,
                0f..1f,
                { v -> prefs.update { it.copy(shadowIntensity = v) } }
            )
            SettingSliderRow(
                "Border Thickness",
                "${"%.1f".format(config.borderThicknessDp)} dp",
                config.borderThicknessDp,
                0f..2.5f,
                { v -> prefs.update { it.copy(borderThicknessDp = v) } }
            )
            SettingToggleRow("Show ZEVU Mark in Idle", "Display geometric Z symbol when idle", config.showZevuMarkInIdle, { v ->
                prefs.update { it.copy(showZevuMarkInIdle = v) }
            })
            SettingToggleRow("Show Live Clock in Idle", "Device 12h/24h clock inside collapsed pill", config.showClockInIdle, { v ->
                prefs.update { it.copy(showClockInIdle = v) }
            })
            SettingToggleRow("Show Seconds (HH:MM:SS)", "Updates every second, pauses when screen is off", config.showSecondsInClock, { v ->
                prefs.update { it.copy(showSecondsInClock = v) }
            })
            SettingToggleRow("Show Battery in Idle", "Battery percentage when clock is hidden", config.showBatteryInIdle, { v ->
                prefs.update { it.copy(showBatteryInIdle = v) }
            })
        }

        Spacer(Modifier.height(12.dp))
        // Smart Dashboard: Weather & Special Days
        GlassCard {
            Text("Smart Dashboard Info", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            SettingToggleRow(
                "Indian Festivals & Special Days",
                "Offline India holiday & festival cards (zero empty cards)",
                config.specialDaysEnabled,
                { v -> prefs.update { it.copy(specialDaysEnabled = v) } },
                accent = ZevuColors.Orange
            )
            SettingToggleRow(
                "Enable Weather (Opt-in HTTPS)",
                "Uses Open-Meteo with manual city or optional coarse location",
                config.weatherEnabled,
                { v ->
                    prefs.update { it.copy(weatherEnabled = v) }
                    if (v) scope.launch { WeatherManager.refreshIfNeeded(context, force = true) }
                },
                accent = ZevuColors.Cyan
            )
            if (config.weatherEnabled) {
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = config.weatherCity,
                    onValueChange = { city -> prefs.update { it.copy(weatherCity = city) } },
                    label = { Text("City Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                SettingToggleRow(
                    "Use Coarse Location",
                    "Fallback to manual city if permission not granted",
                    config.weatherUseLocation,
                    { v -> prefs.update { it.copy(weatherUseLocation = v) } }
                )
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val res = WeatherManager.refreshIfNeeded(context, force = true)
                            Toast.makeText(context, "Weather: ${res.statusMessage}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        if (weather.available && weather.temperatureC != null)
                            "Refresh Weather (${weather.temperatureC?.toInt()}°C · ${weather.cityName})"
                        else "Fetch Weather (${weather.statusMessage})"
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        // Motion Controls
        GlassCard {
            Text("Spring & Motion Engine", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            SettingSliderRow(
                "Spring Bounciness",
                "${(config.springIntensity * 100).toInt()}%",
                config.springIntensity,
                0.3f..1.5f,
                { v -> prefs.update { it.copy(springIntensity = v) } }
            )
            SettingSliderRow(
                "Animation Speed",
                "${"%.2f".format(config.animationSpeed)}×",
                config.animationSpeed,
                0.6f..1.6f,
                { v -> prefs.update { it.copy(animationSpeed = v) } }
            )
            SettingSliderRow(
                "Morph & Liquid Stretch",
                "${(config.morphIntensity * 100).toInt()}%",
                config.morphIntensity,
                0f..1.5f,
                { v -> prefs.update { it.copy(morphIntensity = v) } }
            )
            SettingToggleRow("Blur-to-Sharp Reveal", "Hardware RenderEffect on Android 12+", config.blurTransitions, { v ->
                prefs.update { it.copy(blurTransitions = v) }
            })
            SettingToggleRow("Event-Specific Motion", "Distinct spring feel for calls, music & charging", config.eventSpecificMotion, { v ->
                prefs.update { it.copy(eventSpecificMotion = v) }
            })
            SettingToggleRow("Reduced Motion Mode", "Minimize overshoot for accessibility", config.reducedMotion, { v ->
                prefs.update { it.copy(reducedMotion = v) }
            })
        }

        Spacer(Modifier.height(12.dp))
        // Behaviour
        GlassCard {
            Text("Behaviour & Gestures", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            SettingSliderRow(
                "Auto-Collapse Delay",
                "${config.autoCollapseSec}s",
                config.autoCollapseSec.toFloat(),
                3f..20f,
                { v -> prefs.update { it.copy(autoCollapseSec = v.toInt()) } }
            )
            SettingSliderRow(
                "Notification Timeout",
                "${config.notificationTimeoutSec}s",
                config.notificationTimeoutSec.toFloat(),
                3f..20f,
                { v -> prefs.update { it.copy(notificationTimeoutSec = v.toInt()) } }
            )
            SettingToggleRow("Swipe Up to Dismiss", "Clear active alert with upward swipe", config.swipeToDismiss, { v ->
                prefs.update { it.copy(swipeToDismiss = v) }
            })
            SettingToggleRow("Swipe Left/Right to Switch", "Cycle between simultaneous events", config.swipeToSwitch, { v ->
                prefs.update { it.copy(swipeToSwitch = v) }
            })
            SettingToggleRow("Allow Drag Reposition", "Drag collapsed pill to custom position", config.allowDrag, { v ->
                prefs.update { it.copy(allowDrag = v) }
            })
            SettingToggleRow("Haptic Feedback", "Subtle tick on expand, pin & switch", config.hapticFeedback, { v ->
                prefs.update { it.copy(hapticFeedback = v) }
            })
            SettingToggleRow("Start on Device Boot", "Restore overlay automatically after restart", config.startOnBoot, { v ->
                prefs.update { it.copy(startOnBoot = v) }
            })
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                prefs.resetDefaults()
                Toast.makeText(context, "ZEVU customization reset to defaults", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Reset All Customization to Defaults")
        }
        Spacer(Modifier.height(24.dp))
    }
}
