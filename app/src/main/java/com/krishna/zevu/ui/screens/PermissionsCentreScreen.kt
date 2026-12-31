package com.krishna.zevu.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.krishna.zevu.integrations.ZevuInCallService
import com.krishna.zevu.overlay.ZevuAccessibilityOverlayService
import com.krishna.zevu.permissions.PermissionManager
import com.krishna.zevu.ui.components.GlassCard
import com.krishna.zevu.ui.components.SectionHeader
import com.krishna.zevu.ui.components.StatusPill
import com.krishna.zevu.ui.theme.ZevuColors

@Composable
fun PermissionsCentreScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf(PermissionManager.check(context)) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { status = PermissionManager.check(context) }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { status = PermissionManager.check(context) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = PermissionManager.check(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        SectionHeader(
            "Permissions Centre",
            "Minimal, transparent access. Zero root, zero hidden tracking."
        )

        PermissionCard(
            title = "Display Over Other Apps",
            description = "Required to render the floating ZEVU Dynamic Island overlay above applications.",
            granted = status.overlayGranted,
            buttonLabel = "Grant Overlay",
            onAction = { PermissionManager.openOverlaySettings(context) }
        )

        Spacer(Modifier.height(10.dp))
        PermissionCard(
            title = "Notification & Media Access",
            description = "Enables live notifications, messages, calls, downloads, and real MediaSession playback controls.",
            granted = status.notificationListenerGranted,
            buttonLabel = "Enable Access",
            onAction = { PermissionManager.openNotificationListenerSettings(context) }
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Spacer(Modifier.height(10.dp))
            PermissionCard(
                title = "Post Notifications (Android 13+)",
                description = "Keeps the lightweight foreground service status visible and reliable.",
                granted = status.postNotificationsGranted,
                buttonLabel = "Allow",
                onAction = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Spacer(Modifier.height(10.dp))
            PermissionCard(
                title = "Bluetooth Status (Optional)",
                description = "Displays Bluetooth connect/disconnect status changes on the island (never used for location).",
                granted = status.bluetoothConnectGranted,
                buttonLabel = "Allow",
                onAction = { btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) }
            )
        }

        Spacer(Modifier.height(10.dp))
        val lockOverlayEnabled = ZevuAccessibilityOverlayService.isEnabledInSettings(context)
        PermissionCard(
            title = "Lockscreen Overlay (Optional)",
            description = "Uses Android TYPE_ACCESSIBILITY_OVERLAY so ZEVU appears cleanly on supported lockscreens. Zero screen-content reading, zero gesture interception.",
            granted = lockOverlayEnabled,
            buttonLabel = "Enable Lockscreen Overlay",
            onAction = { ZevuAccessibilityOverlayService.openAccessibilitySettings(context) }
        )

        Spacer(Modifier.height(10.dp))
        val isDialer = ZevuInCallService.isDefaultDialer(context)
        PermissionCard(
            title = "Full Call Controls (Optional)",
            description = if (isDialer) "ZEVU is set as Default Dialer for full InCallService controls."
            else "Optional: Android allows full Answer/Reject/Speaker/Mute only for the Default Dialer. Otherwise ZEVU uses authorized call notification actions.",
            granted = isDialer,
            buttonLabel = "Set Call Role (Optional)",
            onAction = {
                ZevuInCallService.createRequestDialerIntent(context)?.let { intent ->
                    runCatching { context.startActivity(intent) }
                }
            }
        )

        Spacer(Modifier.height(10.dp))
        PermissionCard(
            title = "Ignore Battery Optimization",
            description = "Recommended so Android doesn't pause the Dynamic Island overlay unexpectedly.",
            granted = status.ignoringBatteryOptimizations,
            buttonLabel = "Configure",
            onAction = { PermissionManager.openBatteryOptimizationSettings(context) }
        )

        Spacer(Modifier.height(14.dp))
        GlassCard(accentBorder = status.isVivoOrIqoo) {
            Text(
                text = if (status.isVivoOrIqoo) "iQOO / Funtouch OS Detected" else "iQOO / Funtouch OS Background Guide",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (status.isVivoOrIqoo) ZevuColors.Green else ZevuColors.Violet
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "For rock-solid performance on iQOO Z9 Lite (Funtouch OS):\n" +
                    "1. Open App Info → Battery → set to Unrestricted.\n" +
                    "2. Enable Autostart / Background Startup permission.\n" +
                    "3. Lock ZEVU in Recents if aggressive memory cleanup closes it.",
                fontSize = 12.5.sp,
                color = ZevuColors.TextSecondary,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { PermissionManager.openFuntouchBackgroundSettings(context) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Open Background / Autostart Settings")
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    onAction: () -> Unit
) {
    GlassCard(accentBorder = granted) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = ZevuColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = if (granted) "Granted" else "Needed",
                color = if (granted) ZevuColors.Green else ZevuColors.Orange
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(description, fontSize = 12.sp, color = ZevuColors.TextSecondary, lineHeight = 17.sp)
        if (!granted) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZevuColors.Violet,
                    contentColor = ZevuColors.Background
                )
            ) {
                Text(buttonLabel, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
