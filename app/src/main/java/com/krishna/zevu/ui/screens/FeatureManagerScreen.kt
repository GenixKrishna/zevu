package com.krishna.zevu.ui.screens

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.integrations.TimerEngine
import com.krishna.zevu.ui.components.GlassCard
import com.krishna.zevu.ui.components.SectionHeader
import com.krishna.zevu.ui.components.SettingToggleRow
import com.krishna.zevu.ui.theme.ZevuColors

@Composable
fun FeatureManagerScreen(onNavigate: (String) -> Unit) {
    val prefs = ZevuApp.instance.preferences
    val config by prefs.config.collectAsState()
    val timerState by TimerEngine.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        SectionHeader("Feature Manager", "Control every event source & live activity module.")

        GlassCard {
            SettingToggleRow(
                "Music Player",
                "Real Android MediaSession metadata, artwork, seek & equalizer",
                config.enableMusic,
                { v -> prefs.update { it.copy(enableMusic = v) } },
                accent = ZevuColors.Violet
            )
            SettingToggleRow(
                "Charging Island",
                "Charger connect/disconnect, %, temp & reliable ETA",
                config.enableCharging,
                { v -> prefs.update { it.copy(enableCharging = v) } },
                accent = ZevuColors.Green
            )
            SettingToggleRow(
                "Notifications",
                "App icons, previews, queue, actions & history",
                config.enableNotifications,
                { v -> prefs.update { it.copy(enableNotifications = v) } },
                accent = ZevuColors.Cyan
            )
            SettingToggleRow(
                "Incoming & Ongoing Calls",
                "Authorized call notification integration & return-to-call",
                config.enableCalls,
                { v -> prefs.update { it.copy(enableCalls = v) } },
                accent = ZevuColors.Green
            )
            SettingToggleRow(
                "Messages & Quick Reply",
                "WhatsApp, SMS, Telegram grouping & inline reply",
                config.enableMessages,
                { v -> prefs.update { it.copy(enableMessages = v) } },
                accent = ZevuColors.Blue
            )
            SettingToggleRow(
                "Timers, Alarms & Downloads",
                "Stopwatch, countdown, progress bars & screenshots",
                config.enableTimers,
                { v -> prefs.update { it.copy(enableTimers = v) } },
                accent = ZevuColors.Orange
            )
            SettingToggleRow(
                "System Status",
                "Volume, Wi-Fi, Bluetooth, DND, Battery Saver & Torch",
                config.enableSystemStatus,
                { v -> prefs.update { it.copy(enableSystemStatus = v) } },
                accent = ZevuColors.Cyan
            )
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Text("Event Priority Policy", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Calls & Alarms always preempt lower-priority events in the Rust priority engine.",
                fontSize = 12.sp,
                color = ZevuColors.TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            SettingToggleRow(
                "Prioritize Music over Notifications",
                "Keep active playback ahead of standard alerts",
                config.prioritizeMediaOverNotifications,
                { v -> prefs.update { it.copy(prioritizeMediaOverNotifications = v) } },
                accent = ZevuColors.Violet
            )
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Text("Live Activities & Counters", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { TimerEngine.startCountdown(5, "Focus 5m") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ZevuColors.Orange, contentColor = ZevuColors.Background)
                ) {
                    Text("5m Timer", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { TimerEngine.startStopwatch("Stopwatch") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Stopwatch", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { TimerEngine.stop() },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Stop", fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { TimerEngine.incrementCounter(1, "Live Counter") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Counter +1 (${timerState.customCounter})", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { TimerEngine.resetCounter() },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Reset", fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { onNavigate("media_diagnostics") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Open Media Diagnostics & Rescan")
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { onNavigate("privacy") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Open Privacy Centre & Per-App Filters")
        }

        Spacer(Modifier.height(24.dp))
    }
}
