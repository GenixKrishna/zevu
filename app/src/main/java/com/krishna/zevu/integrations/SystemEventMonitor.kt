package com.krishna.zevu.integrations

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SystemSnapshot(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val estimatedChargeMin: Int? = null,
    val isPowerSave: Boolean = false,
    val isDndActive: Boolean = false,
    val isWifiConnected: Boolean = false,
    val isBluetoothOn: Boolean = false,
    val isTorchOn: Boolean = false,
    val volumePercent: Int = 50,
    val autoRotateOn: Boolean = true
)

/**
 * Event-driven monitor for charging/battery, volume, connectivity, DND,
 * battery saver, clipboard confirmation, and flashlight toggle.
 * Avoids polling completely.
 */
class SystemEventMonitor(private val context: Context) {

    private val _snapshot = MutableStateFlow(SystemSnapshot())
    val snapshot: StateFlow<SystemSnapshot> = _snapshot.asStateFlow()

    private val batteryManager = context.getSystemService(BatteryManager::class.java)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private val clipboardManager = context.getSystemService(ClipboardManager::class.java)

    private var lastChargingState: Boolean? = null
    private var lastLowBatteryWarned: Boolean = false
    private var lastFullBatteryNotified: Boolean = false
    private var registered = false
    private var torchCameraId: String? = null
    private var isTorchOn = false

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> handleBatteryIntent(intent)
                Intent.ACTION_POWER_CONNECTED -> handlePowerChanged(true)
                Intent.ACTION_POWER_DISCONNECTED -> handlePowerChanged(false)
                "android.media.VOLUME_CHANGED_ACTION" -> handleVolumeChanged()
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> handlePowerSaveChanged()
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> handleDndChanged()
                BluetoothAdapter.ACTION_STATE_CHANGED -> handleBluetoothChanged(intent)
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = updateConnectivity()
        override fun onLost(network: Network) = updateConnectivity()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = updateConnectivity()
    }

    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener {
        val cfg = ZevuApp.instance.preferences.current()
        if (!cfg.enabled || !cfg.enableTimers) return@OnPrimaryClipChangedListener
        EventHub.post(
            IslandEvent(
                id = "zevu_clipboard",
                dedupKey = "zevu_clipboard",
                type = EventType.SYSTEM_STATUS,
                title = "Copied to clipboard",
                subtitle = "Clipboard updated",
                accentHex = 0xFF36D9FF,
                ttlMs = 3000L
            )
        )
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                isTorchOn = enabled
                _snapshot.value = _snapshot.value.copy(isTorchOn = enabled)
            }
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, systemReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        runCatching { connectivityManager?.registerDefaultNetworkCallback(networkCallback) }
        runCatching { clipboardManager?.addPrimaryClipChangedListener(clipboardListener) }
        initTorch()
        refreshSnapshot()
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(systemReceiver) }
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        runCatching { clipboardManager?.removePrimaryClipChangedListener(clipboardListener) }
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        registered = false
    }

    fun toggleFlashlight(): Boolean {
        val id = torchCameraId ?: return false
        return runCatching {
            val next = !isTorchOn
            cameraManager?.setTorchMode(id, next)
            isTorchOn = next
            _snapshot.value = _snapshot.value.copy(isTorchOn = next)
            EventHub.post(
                IslandEvent(
                    id = "zevu_torch",
                    dedupKey = "zevu_torch",
                    type = EventType.SYSTEM_STATUS,
                    title = if (next) "Flashlight On" else "Flashlight Off",
                    subtitle = "Tap to toggle",
                    accentHex = if (next) 0xFFFFAD42 else 0xFFA0A7B5,
                    ttlMs = 2800L
                )
            )
            true
        }.getOrDefault(false)
    }

    fun refreshSnapshot() {
        val batt = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (batt != null) {
            updateBatterySnapshot(batt)
        }
        updateConnectivity()
        val vol = getVolumePercent()
        val autoRotate = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 1
        }.getOrDefault(true)
        val dnd = (notificationManager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL) !=
            NotificationManager.INTERRUPTION_FILTER_ALL
        _snapshot.value = _snapshot.value.copy(
            isPowerSave = powerManager?.isPowerSaveMode ?: false,
            isDndActive = dnd,
            volumePercent = vol,
            autoRotateOn = autoRotate
        )
    }

    private fun handleBatteryIntent(intent: Intent) {
        val cfg = ZevuApp.instance.preferences.current()
        val snap = updateBatterySnapshot(intent)

        if (!cfg.enabled || !cfg.enableCharging) {
            lastChargingState = snap.isCharging
            return
        }

        if (lastChargingState != null && lastChargingState != snap.isCharging) {
            postChargingEvent(
                title = if (snap.isCharging) "Charging" else "Charger disconnected",
                snap = snap,
                ttlMs = 4500L,
                accentHex = if (snap.isCharging) 0xFF35E6A5 else 0xFFA0A7B5
            )
        }
        lastChargingState = snap.isCharging

        if (snap.isCharging && snap.batteryPercent >= 100 && !lastFullBatteryNotified) {
            lastFullBatteryNotified = true
            postChargingEvent("Battery full", snap, 6000L, 0xFF35E6A5)
        } else if (snap.batteryPercent < 98) {
            lastFullBatteryNotified = false
        }

        if (!snap.isCharging && snap.batteryPercent in 1..15 && !lastLowBatteryWarned) {
            lastLowBatteryWarned = true
            postChargingEvent("Low battery", snap, 6000L, 0xFFFF5578)
        } else if (snap.batteryPercent > 20 || snap.isCharging) {
            lastLowBatteryWarned = false
        }
    }

    private fun handlePowerChanged(connected: Boolean) {
        val cfg = ZevuApp.instance.preferences.current()
        refreshSnapshot()
        if (!cfg.enabled || !cfg.enableCharging) return
        val snap = _snapshot.value.copy(isCharging = connected)
        postChargingEvent(
            title = if (connected) "Charging" else "Charger disconnected",
            snap = snap,
            ttlMs = 4500L,
            accentHex = if (connected) 0xFF35E6A5 else 0xFFA0A7B5
        )
    }

    private fun updateBatterySnapshot(intent: Intent): SystemSnapshot {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100) / scale).coerceIn(0, 100) else _snapshot.value.batteryPercent
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val tempC = tempTenths / 10f
        val estMin = if (charging && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val ms = runCatching { batteryManager?.computeChargeTimeRemaining() ?: -1L }.getOrDefault(-1L)
            if (ms > 0L) ((ms / 60_000L).toInt()).coerceAtLeast(1) else null
        } else null
        val updated = _snapshot.value.copy(
            batteryPercent = pct,
            isCharging = charging,
            batteryTempC = tempC,
            estimatedChargeMin = estMin
        )
        _snapshot.value = updated
        return updated
    }

    private fun postChargingEvent(title: String, snap: SystemSnapshot, ttlMs: Long, accentHex: Long) {
        val eta = snap.estimatedChargeMin?.let { " · ~${it}m left" } ?: ""
        val temp = if (snap.batteryTempC > 0f) " · ${"%.1f".format(snap.batteryTempC)}°C" else ""
        EventHub.post(
            IslandEvent(
                id = "zevu_charging",
                dedupKey = "zevu_charging",
                type = EventType.CHARGING,
                title = title,
                subtitle = "${snap.batteryPercent}%$eta",
                body = "${if (snap.isCharging) "Connected to power" else "Running on battery"}$temp",
                appName = "Battery",
                accentHex = accentHex,
                progress = snap.batteryPercent / 100f,
                batteryPercent = snap.batteryPercent,
                batteryTempC = snap.batteryTempC,
                isCharging = snap.isCharging,
                extraBadge = "${snap.batteryPercent}%",
                ttlMs = ttlMs
            )
        )
    }

    private fun handleVolumeChanged() {
        val cfg = ZevuApp.instance.preferences.current()
        val pct = getVolumePercent()
        _snapshot.value = _snapshot.value.copy(volumePercent = pct)
        if (!cfg.enabled || !cfg.enableSystemStatus) return
        EventHub.post(
            IslandEvent(
                id = "zevu_volume",
                dedupKey = "zevu_volume",
                type = EventType.SYSTEM_STATUS,
                title = "Volume",
                subtitle = "$pct%",
                progress = pct / 100f,
                accentHex = 0xFF36D9FF,
                extraBadge = "$pct%",
                ttlMs = 2400L
            )
        )
    }

    private fun handlePowerSaveChanged() {
        val enabled = powerManager?.isPowerSaveMode ?: false
        _snapshot.value = _snapshot.value.copy(isPowerSave = enabled)
        val cfg = ZevuApp.instance.preferences.current()
        if (!cfg.enabled || !cfg.enableSystemStatus) return
        EventHub.post(
            IslandEvent(
                id = "zevu_power_save",
                dedupKey = "zevu_power_save",
                type = EventType.SYSTEM_STATUS,
                title = if (enabled) "Battery Saver On" else "Battery Saver Off",
                subtitle = if (enabled) "Effects reduced automatically" else "Full animation profile active",
                accentHex = if (enabled) 0xFFFFAD42 else 0xFF35E6A5,
                ttlMs = 3500L
            )
        )
    }

    private fun handleDndChanged() {
        val dnd = (notificationManager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL) !=
            NotificationManager.INTERRUPTION_FILTER_ALL
        _snapshot.value = _snapshot.value.copy(isDndActive = dnd)
        val cfg = ZevuApp.instance.preferences.current()
        if (!cfg.enabled || !cfg.enableSystemStatus) return
        EventHub.post(
            IslandEvent(
                id = "zevu_dnd",
                dedupKey = "zevu_dnd",
                type = EventType.SYSTEM_STATUS,
                title = if (dnd) "Do Not Disturb" else "DND Turned Off",
                subtitle = if (dnd) "Alerts silenced" else "Alerts restored",
                accentHex = if (dnd) 0xFFA78BFA else 0xFF36D9FF,
                ttlMs = 3000L
            )
        )
    }

    private fun handleBluetoothChanged(intent: Intent) {
        val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
        val on = state == BluetoothAdapter.STATE_ON
        _snapshot.value = _snapshot.value.copy(isBluetoothOn = on)
        val cfg = ZevuApp.instance.preferences.current()
        if (!cfg.enabled || !cfg.enableSystemStatus) return
        if (state == BluetoothAdapter.STATE_ON || state == BluetoothAdapter.STATE_OFF) {
            EventHub.post(
                IslandEvent(
                    id = "zevu_bt",
                    dedupKey = "zevu_bt",
                    type = EventType.SYSTEM_STATUS,
                    title = if (on) "Bluetooth On" else "Bluetooth Off",
                    subtitle = "System connectivity",
                    accentHex = if (on) 0xFF36D9FF else 0xFFA0A7B5,
                    ttlMs = 2600L
                )
            )
        }
    }

    private fun updateConnectivity() {
        val active = connectivityManager?.activeNetwork
        val caps = active?.let { connectivityManager?.getNetworkCapabilities(it) }
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        _snapshot.value = _snapshot.value.copy(isWifiConnected = wifi)
    }

    private fun getVolumePercent(): Int {
        val am = audioManager ?: return 0
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((cur * 100) / max).coerceIn(0, 100)
    }

    private fun initTorch() {
        runCatching {
            val cm = cameraManager ?: return
            for (id in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val backFacing = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                if (hasFlash && backFacing) {
                    torchCameraId = id
                    cm.registerTorchCallback(torchCallback, null)
                    break
                }
            }
        }
    }
}
