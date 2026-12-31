package com.krishna.zevu.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.AppIconCache
import com.krishna.zevu.core.ClockFormatter
import com.krishna.zevu.core.LockscreenPrivacyMode
import com.krishna.zevu.ui.components.GlassCard
import com.krishna.zevu.ui.components.SectionHeader
import com.krishna.zevu.ui.components.SettingToggleRow
import com.krishna.zevu.ui.theme.ZevuColors
import java.util.Date

@Composable
fun PrivacyCentreScreen() {
    val context = LocalContext.current
    val prefs = ZevuApp.instance.preferences
    val config by prefs.config.collectAsState()
    val history by prefs.history.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    val launchableApps = remember {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .mapNotNull { info ->
                val pkg = info.activityInfo.packageName
                if (pkg == context.packageName) null
                else pkg to info.loadLabel(pm).toString()
            }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    val filteredApps = remember(searchQuery, launchableApps) {
        if (searchQuery.isBlank()) launchableApps
        else launchableApps.filter { (pkg, name) ->
            name.contains(searchQuery, true) || pkg.contains(searchQuery, true)
        }
    }

    val storageKb = prefs.storageUsageBytes() / 1024f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        SectionHeader(
            "Notifications & Privacy",
            "Control All vs Selected Apps, real app icons, and Lockscreen privacy."
        )

        // Lockscreen Privacy Section
        GlassCard(accentBorder = config.lockscreenEnabled) {
            Text("Lockscreen Dynamic Island", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(4.dp))
            SettingToggleRow(
                "Show Island on Lockscreen",
                "Visible when locked & screen is active (never bypasses security)",
                config.lockscreenEnabled,
                { v -> prefs.update { it.copy(lockscreenEnabled = v) } },
                accent = ZevuColors.Cyan
            )
            Spacer(Modifier.height(6.dp))
            Text("Lockscreen Notification Privacy", fontSize = 12.5.sp, color = ZevuColors.TextSecondary)
            Spacer(Modifier.height(6.dp))
            LockscreenPrivacyMode.entries.forEach { mode ->
                val selected = config.lockscreenPrivacyMode == mode
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) ZevuColors.Cyan.copy(0.14f) else ZevuColors.Elevated.copy(0.5f))
                        .border(1.dp, if (selected) ZevuColors.Cyan else Color.White.copy(0.06f), RoundedCornerShape(12.dp))
                        .clickable { prefs.update { it.copy(lockscreenPrivacyMode = mode) } }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(mode.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (selected) ZevuColors.Cyan else ZevuColors.TextPrimary)
                    Text(mode.description, fontSize = 11.sp, color = ZevuColors.TextSecondary)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        // General Privacy
        GlassCard {
            SettingToggleRow(
                "Privacy Mode (Unlocked)",
                "Mask all notification & message previews everywhere",
                config.privacyMode,
                { v -> prefs.update { it.copy(privacyMode = v) } },
                accent = ZevuColors.Green
            )
            SettingToggleRow(
                "Hide Sensitive System Alerts",
                "Optional: redact notifications flagged VISIBILITY_PRIVATE (off by default so WhatsApp/IG/Telegram previews display)",
                config.hideSensitiveContent,
                { v -> prefs.update { it.copy(hideSensitiveContent = v) } },
                accent = ZevuColors.Green
            )
            SettingToggleRow(
                "Hide Sender Names",
                "Show app name instead of contact/sender names",
                config.hideSenders,
                { v -> prefs.update { it.copy(hideSenders = v) } },
                accent = ZevuColors.Cyan
            )
            SettingToggleRow(
                "Keep Local Notification History",
                "Stored strictly on-device, never uploaded",
                config.keepHistory,
                { v -> prefs.update { it.copy(keepHistory = v) } }
            )
        }

        Spacer(Modifier.height(12.dp))
        // Notification Selection Modes: ALL vs SELECTED
        GlassCard(accentBorder = true) {
            Text("Notification App Mode", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModePill(Modifier.weight(1f), "All Apps", !config.useAllowlistMode) {
                    prefs.update { it.copy(useAllowlistMode = false) }
                }
                ModePill(Modifier.weight(1f), "Selected Apps", config.useAllowlistMode) {
                    prefs.update { it.copy(useAllowlistMode = true) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (config.useAllowlistMode) "Only toggled-ON apps (${config.allowedApps.size} selected) show notifications on ZEVU."
                else "Every app shows notifications except toggled-OFF apps (${config.blockedApps.size} blocked).",
                fontSize = 11.5.sp,
                color = ZevuColors.TextSecondary
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(10.dp))
            filteredApps.take(60).forEach { (pkg, label) ->
                val enabled = if (config.useAllowlistMode) pkg in config.allowedApps else pkg !in config.blockedApps
                val iconBmp = remember(pkg) { AppIconCache.getAppIcon(context, pkg, 72) }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (iconBmp != null) {
                        Image(
                            bitmap = iconBmp.asImageBitmap(),
                            contentDescription = label,
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = ZevuColors.TextPrimary, maxLines = 1)
                        Text(pkg, fontSize = 10.sp, color = ZevuColors.TextSecondary, maxLines = 1)
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { isOn ->
                            prefs.update { cfg ->
                                if (cfg.useAllowlistMode) {
                                    cfg.copy(allowedApps = if (isOn) cfg.allowedApps + pkg else cfg.allowedApps - pkg)
                                } else {
                                    cfg.copy(blockedApps = if (isOn) cfg.blockedApps - pkg else cfg.blockedApps + pkg)
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = ZevuColors.Violet, checkedThumbColor = ZevuColors.Background)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Local Storage", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ZevuColors.TextPrimary)
                    Text("${"%.1f".format(storageKb)} KB used · ${history.size} items", fontSize = 12.sp, color = ZevuColors.TextSecondary)
                }
                OutlinedButton(
                    onClick = {
                        prefs.clearHistory()
                        Toast.makeText(context, "Notification history cleared", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Clear") }
            }
            if (history.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                history.take(5).forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.appName} · ${item.title}", fontSize = 12.sp, color = ZevuColors.TextPrimary, maxLines = 1)
                            Text(item.preview, fontSize = 10.5.sp, color = ZevuColors.TextSecondary, maxLines = 1)
                        }
                        Text(ClockFormatter.formatTime(context, Date(item.timestampMs), includeSeconds = false), fontSize = 10.5.sp, color = ZevuColors.TextSecondary)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ModePill(modifier: Modifier, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) ZevuColors.Violet.copy(0.22f) else ZevuColors.Elevated.copy(0.55f))
            .border(1.dp, if (selected) ZevuColors.Violet else Color.White.copy(0.08f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = if (selected) ZevuColors.TextPrimary else ZevuColors.TextSecondary)
    }
}
