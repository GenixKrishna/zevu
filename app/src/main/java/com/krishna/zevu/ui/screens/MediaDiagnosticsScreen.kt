package com.krishna.zevu.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.core.ClockFormatter
import com.krishna.zevu.integrations.MediaSessionMonitor
import com.krishna.zevu.permissions.PermissionManager
import com.krishna.zevu.ui.components.GlassCard
import com.krishna.zevu.ui.components.SectionHeader
import com.krishna.zevu.ui.components.StatusPill
import com.krishna.zevu.ui.theme.ZevuColors
import java.util.Date

@Composable
fun MediaDiagnosticsScreen() {
    val context = LocalContext.current
    val diag by MediaSessionMonitor.diagnostics.collectAsState()
    val perms = PermissionManager.check(context)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        SectionHeader(
            "Media Diagnostics",
            "Live inspection of Android MediaSession & EXTRA_MEDIA_SESSION token detection."
        )

        GlassCard(accentBorder = diag.activeSessionCount > 0 || diag.boundPackage != "None") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Playback Detection", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
                StatusPill(
                    label = diag.playbackStateLabel,
                    color = when (diag.playbackStateLabel) {
                        "Playing" -> ZevuColors.Green
                        "Paused", "Buffering" -> ZevuColors.Orange
                        else -> ZevuColors.TextSecondary
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
            DiagRow("Notification Access", if (perms.notificationListenerGranted) "Granted" else "Not Granted", perms.notificationListenerGranted)
            DiagRow("Listener Registered", if (diag.listenerRegistered) "Yes" else "No", diag.listenerRegistered)
            DiagRow("Active Sessions Reported", "${diag.activeSessionCount}", diag.activeSessionCount > 0)
            DiagRow("EXTRA_MEDIA_SESSION Hits", "${diag.tokenFallbackCount}", diag.tokenFallbackCount > 0)
            DiagRow("Source Method", diag.sourceMethod, diag.sourceMethod != "None")
            DiagRow("Bound App", diag.boundAppName, diag.boundAppName != "None")
            DiagRow("Package", diag.boundPackage, diag.boundPackage != "None")
            DiagRow("Track Title", diag.trackTitle, diag.trackTitle != "—")
            DiagRow("Artist", diag.artistName, diag.artistName != "—")
            DiagRow("Album Artwork", if (diag.hasArtwork) "Loaded" else "Missing", diag.hasArtwork)
            DiagRow("Seek Supported", if (diag.canSeek) "Yes" else "No", diag.canSeek)
            DiagRow("Custom Actions (Shuffle/Repeat)", "${diag.customActionCount}", diag.customActionCount > 0)
            if (diag.lastUpdatedMs > 0L) {
                DiagRow("Last Update", ClockFormatter.formatTime(context, Date(diag.lastUpdatedMs)), true)
            }
            if (diag.lastError != "None") {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ZevuColors.Red.copy(0.12f))
                        .border(1.dp, ZevuColors.Red.copy(0.35f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text("Last Error", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.Red)
                    Text(diag.lastError, fontSize = 12.sp, color = ZevuColors.TextPrimary)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                MediaSessionMonitor.start(context)
                MediaSessionMonitor.rebind()
                Toast.makeText(context, "Rescanned active media sessions", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ZevuColors.Violet,
                contentColor = ZevuColors.Background
            )
        ) {
            Text("Rescan Active Media Sessions", fontWeight = FontWeight.SemiBold)
        }

        if (!perms.notificationListenerGranted) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { PermissionManager.openNotificationListenerSettings(context) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Open Notification & Media Access Settings")
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            Text("Troubleshooting Tips", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                "• Start playback in Spotify, YouTube Music, or your player so it appears in Android's notification shade.\n" +
                    "• Ensure Notification & Media Access is enabled for ZEVU.\n" +
                    "• On iQOO / Funtouch OS, toggle ZEVU's Notification Access OFF and back ON if the OS paused the listener.\n" +
                    "• Players that do not expose an Android MediaSession cannot be controlled by third-party apps.",
                fontSize = 12.sp,
                color = ZevuColors.TextSecondary,
                lineHeight = 18.sp
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DiagRow(label: String, value: String, highlight: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = ZevuColors.TextSecondary)
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (highlight) ZevuColors.TextPrimary else ZevuColors.TextSecondary,
            maxLines = 1
        )
    }
}
