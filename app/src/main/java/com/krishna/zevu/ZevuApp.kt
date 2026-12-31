package com.krishna.zevu

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.krishna.zevu.core.RustBridge
import com.krishna.zevu.core.ZevuPreferences
import com.krishna.zevu.integrations.TimerEngine
import com.krishna.zevu.integrations.WeatherManager

class ZevuApp : Application() {

    lateinit var preferences: ZevuPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        preferences = ZevuPreferences(this)
        // Touch RustBridge early so native library initializes cleanly on process start
        RustBridge.engineVersion()
        createNotificationChannels()
        TimerEngine.init(this)
        WeatherManager.init(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val serviceChannel = NotificationChannel(
                CHANNEL_OVERLAY_SERVICE,
                getString(R.string.service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.service_channel_desc)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(serviceChannel)
        }
    }

    companion object {
        const val CHANNEL_OVERLAY_SERVICE = "zevu_overlay_service"
        lateinit var instance: ZevuApp
            private set
    }
}
