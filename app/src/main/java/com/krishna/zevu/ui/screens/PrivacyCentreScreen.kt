package com.krishna.zevu.ui.screens

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.ui.components.GlassCard
import com.krishna.zevu.ui.components.SectionHeader
import com.krishna.zevu.ui.components.SettingToggleRow
import com.krishna.zevu.ui.theme.ZevuColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PrivacyCentreScreen() {
    val context = LocalContext.current
    val prefs = ZevuApp.instance.preferences
    val config by prefs.config.collectAsState()
    val history by prefs.history.collectAsState()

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
            .take(40)
    }

    val storageKb = prefs.storageUsageBytes() / 1024f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        SectionHeader(
            "Privacy Centre",
            "100% local-first. ZEVU does not request Internet access or upload personal data."
        )

        GlassCard {
            SettingToggleRow(
                "Privacy Mode",
                "Mask all notification & message previews on the island",
                config.privacyMode,
                { v -> prefs.update { it.copy(privacyMode = v) } },
                accent = ZevuColors.Green
            )
            SettingToggleRow(
                "Hide Sensitive System Alerts",
                "Respect Android VISIBILITY_PRIVATE flag automatically",
                config.hideSensitiveContent,
                { v -> prefs.update { it.copy(hideSensitiveContent = v) } },
                accent = ZevuColors.Green
            )
            SettingToggleRow(
                "Keep Local Notification History",
                "Stored strictly on-device, never synced to cloud",
                config.keepHistory,
                { v -> prefs.update { it.copy(keepHistory = v) } }
            )
            SettingToggleRow(
                "Allowlist Mode",
                if (config.useAllowlistMode) "Only selected apps appear on island"
                else "Blocklist mode: hide checked apps",
                config.useAllowlistMode,
                { v -> prefs.update { it.copy(useAllowlistMode = v) } },
                accent = ZevuColors.Cyan
            )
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
                    Text(
                        "${"%.1f".format(storageKb)} KB used · ${history.size} history items",
                        fontSize = 12.sp,
                        color = ZevuColors.TextSecondary
                    )
                }
                OutlinedButton(
                    onClick = {
                        prefs.clearHistory()
                        Toast.makeText(context, "Notification history cleared", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Clear")
                }
            }
            if (history.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                history.take(5).forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.appName} · ${item.title}", fontSize = 12.5.sp, color = ZevuColors.TextPrimary, maxLines = 1)
                            Text(item.preview, fontSize = 11.sp, color = ZevuColors.TextSecondary, maxLines = 1)
                        }
                        Text(fmt.format(Date(item.timestampMs)), fontSize = 11.sp, color = ZevuColors.TextSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        GlassCard {
            Text(
                if (config.useAllowlistMode) "Allowed Apps" else "Blocked Apps",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = ZevuColors.TextPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (config.useAllowlistMode) "Check apps permitted to appear on ZEVU."
                else "Check apps you want to hide from ZEVU.",
                fontSize = 11.5.sp,
                color = ZevuColors.TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            launchableApps.forEach { (pkg, label) ->
                val checked = if (config.useAllowlistMode) pkg in config.allowedApps else pkg in config.blockedApps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            prefs.update { cfg ->
                                if (cfg.useAllowlistMode) {
                                    val next = if (isChecked) cfg.allowedApps + pkg else cfg.allowedApps - pkg
                                    cfg.copy(allowedApps = next)
                                } else {
                                    val next = if (isChecked) cfg.blockedApps + pkg else cfg.blockedApps - pkg
                                    cfg.copy(blockedApps = next)
                                }
                            }
                        }
                    )
                    Column {
                        Text(label, fontSize = 13.sp, color = ZevuColors.TextPrimary)
                        Text(pkg, fontSize = 10.5.sp, color = ZevuColors.TextSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
