package com.krishna.zevu.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.integrations.TimerEngine
import com.krishna.zevu.overlay.IslandOverlayService
import com.krishna.zevu.permissions.PermissionManager
import com.krishna.zevu.ui.components.GlassCard
import com.krishna.zevu.ui.components.LiveIslandPreview
import com.krishna.zevu.ui.components.StatusPill
import com.krishna.zevu.ui.theme.ZevuColors

@Composable
fun HomeDashboardScreen(
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs = ZevuApp.instance.preferences
    val config by prefs.config.collectAsState()
    val overlayRunning by EventHub.overlayRunning.collectAsState()
    val listenerConnected by EventHub.listenerConnected.collectAsState()
    val mediaActive by EventHub.mediaActive.collectAsState()
    val perms = PermissionManager.check(context)
    val fpsDiag = IslandOverlayService.activeFpsEngine?.diagnostics?.collectAsState()?.value

    val displayHz = fpsDiag?.activeRefreshRateHz ?: run {
        @Suppress("DEPRECATION")
        context.display?.refreshRate ?: 60f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        // Brand Hero Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "ZEVU",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = ZevuColors.TextPrimary,
                    letterSpacing = 2.4.sp
                )
                Text(
                    text = "Your Screen. Your Island. Your Experience.",
                    fontSize = 12.sp,
                    color = ZevuColors.TextSecondary
                )
            }
            StatusPill(
                label = if (overlayRunning) "LIVE" else "OFF",
                color = if (overlayRunning) ZevuColors.Green else ZevuColors.TextSecondary
            )
        }

        Spacer(Modifier.height(16.dp))

        // Master Enable / Disable Card
        GlassCard(accentBorder = config.enabled && perms.overlayGranted) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (overlayRunning) "Dynamic Island Active" else "Enable Dynamic Island",
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ZevuColors.TextPrimary
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (!perms.overlayGranted) {
                            "Grant Overlay permission to float above apps"
                        } else if (overlayRunning) {
                            "Running · ${RustBridge.engineVersion()}"
                        } else {
                            "Tap switch to launch ZEVU overlay"
                        },
                        fontSize = 12.sp,
                        color = if (!perms.overlayGranted) ZevuColors.Orange else ZevuColors.TextSecondary
                    )
                }
                Switch(
                    checked = config.enabled && perms.overlayGranted,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) {
                            if (!perms.overlayGranted) {
                                PermissionManager.openOverlaySettings(context)
                            } else {
                                prefs.update { it.copy(enabled = true) }
                                IslandOverlayService.start(context)
                            }
                        } else {
                            prefs.update { it.copy(enabled = false) }
                            IslandOverlayService.stop(context)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ZevuColors.Background,
                        checkedTrackColor = ZevuColors.Green
                    )
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        LiveIslandPreview(config = config)

        Spacer(Modifier.height(14.dp))
        // Display Refresh Rate & Performance Profile Summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricMiniCard(
                modifier = Modifier.weight(1f),
                label = "DISPLAY",
                value = "${displayHz.toInt()} Hz",
                accent = ZevuColors.Cyan
            )
            MetricMiniCard(
                modifier = Modifier.weight(1f),
                label = "PROFILE",
                value = config.performanceProfile.title,
                accent = ZevuColors.Violet
            )
        }

        Spacer(Modifier.height(14.dp))
        // Active Services & Permissions Status
        GlassCard {
            Text(
                "System Status",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = ZevuColors.TextPrimary
            )
            Spacer(Modifier.height(10.dp))
            ServiceStatusLine("Overlay Engine", overlayRunning)
            ServiceStatusLine("Notification Access", perms.notificationListenerGranted && listenerConnected)
            ServiceStatusLine("Media Session Monitor", mediaActive, idleLabel = "Waiting for player")
            ServiceStatusLine("Rust Core JNI", RustBridge.isNativeLoaded)
        }

        Spacer(Modifier.height(14.dp))
        // Quick Test / Live Island Capsule Previews
        GlassCard {
            Text(
                "Test Island Capsules Live",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = ZevuColors.TextPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Trigger real floating capsules on your screen to verify each redesigned layout.",
                fontSize = 11.5.sp,
                color = ZevuColors.TextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (!perms.overlayGranted) {
                            Toast.makeText(context, "Enable overlay permission first", Toast.LENGTH_SHORT).show()
                            onNavigate("permissions"); return@Button
                        }
                        if (!overlayRunning) IslandOverlayService.start(context)
                        TimerEngine.startCountdownSeconds(60, "Timer")
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3D9BFF), contentColor = ZevuColors.Background)
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Timer", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        if (!overlayRunning && perms.overlayGranted) IslandOverlayService.start(context)
                        EventHub.post(
                            IslandEvent(
                                id = "zevu_preview_charge", dedupKey = "zevu_preview_charge",
                                type = EventType.CHARGING, title = "Charging", body = "Preview · Fast Charge",
                                batteryPercent = 82, isCharging = true, progress = 0.82f,
                                accentHex = 0xFF40E5A0, ttlMs = 6000L
                            )
                        )
                    },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)
                ) { Text("Charging", fontSize = 12.sp) }
            }
            Spacer(Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        if (!overlayRunning && perms.overlayGranted) IslandOverlayService.start(context)
                        EventHub.post(
                            IslandEvent(
                                id = "zevu_preview_transfer", dedupKey = "zevu_preview_transfer",
                                type = EventType.TIMER_ACTIVITY, title = "File Transfer",
                                body = "ZEVU_backup.zip", appName = "Files",
                                progress = 0.68f, isDownload = true, accentHex = 0xFF46DFFF, ttlMs = 7000L
                            )
                        )
                    },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)
                ) { Text("Transfer", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = {
                        if (!overlayRunning && perms.overlayGranted) IslandOverlayService.start(context)
                        EventHub.post(
                            IslandEvent(
                                id = "zevu_preview_rec", dedupKey = "zevu_preview_rec",
                                type = EventType.TIMER_ACTIVITY, title = "Screen Recording",
                                subtitle = "00:18", extraBadge = "REC",
                                accentHex = 0xFFFF4F6D, ttlMs = 7000L
                            )
                        )
                    },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)
                ) { Text("Recording", fontSize = 12.sp) }
            }
        }

        Spacer(Modifier.height(14.dp))
        // Quick navigation grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile(Modifier.weight(1f), Icons.Rounded.Palette, "Studio", "Themes & Motion", ZevuColors.Violet) {
                onNavigate("studio")
            }
            QuickTile(Modifier.weight(1f), Icons.Rounded.Speed, "Performance", "Hz & FPS stats", ZevuColors.Cyan) {
                onNavigate("performance")
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile(Modifier.weight(1f), Icons.Rounded.Security, "Permissions", "iQOO / Funtouch", ZevuColors.Green) {
                onNavigate("permissions")
            }
            QuickTile(Modifier.weight(1f), Icons.Rounded.Timer, "Media Diag", "Live sessions", ZevuColors.Orange) {
                onNavigate("media_diagnostics")
            }
        }

        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun MetricMiniCard(
    modifier: Modifier,
    label: String,
    value: String,
    accent: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(ZevuColors.Surface)
            .border(1.dp, accent.copy(0.28f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = accent, letterSpacing = 1.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = ZevuColors.TextPrimary,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun ServiceStatusLine(label: String, active: Boolean, idleLabel: String = "Inactive") {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = ZevuColors.TextSecondary)
        StatusPill(
            label = if (active) "Active" else idleLabel,
            color = if (active) ZevuColors.Green else ZevuColors.TextSecondary
        )
    }
}

@Composable
private fun QuickTile(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(ZevuColors.Surface, accent.copy(alpha = 0.08f))
                )
            )
            .border(1.dp, Color.White.copy(0.08f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
        Text(subtitle, fontSize = 11.5.sp, color = ZevuColors.TextSecondary)
    }
}
