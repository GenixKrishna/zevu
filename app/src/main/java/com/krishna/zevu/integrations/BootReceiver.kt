package com.krishna.zevu.integrations

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.overlay.IslandOverlayService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val cfg = ZevuApp.instance.preferences.current()
            if (cfg.enabled && cfg.startOnBoot && Settings.canDrawOverlays(context)) {
                IslandOverlayService.start(context)
            }
        }
    }
}
