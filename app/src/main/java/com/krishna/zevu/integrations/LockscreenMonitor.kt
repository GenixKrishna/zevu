package com.krishna.zevu.integrations

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScreenState(
    val isScreenOn: Boolean = true,
    val isKeyguardLocked: Boolean = false,
    val isSecureLock: Boolean = false
)

/**
 * Tracks screen on/off, lockscreen/keyguard visibility, and unlock state cleanly
 * without bypassing Android security authentication.
 */
class LockscreenMonitor(private val context: Context) {

    private val keyguardManager = context.getSystemService(KeyguardManager::class.java)
    private val powerManager = context.getSystemService(PowerManager::class.java)

    private val _state = MutableStateFlow(readCurrentState())
    val state: StateFlow<ScreenState> = _state.asStateFlow()

    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> _state.value = readCurrentState(screenOnOverride = true)
                Intent.ACTION_SCREEN_OFF -> _state.value = readCurrentState(screenOnOverride = false)
                Intent.ACTION_USER_PRESENT -> _state.value = readCurrentState(lockedOverride = false, screenOnOverride = true)
            }
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        _state.value = readCurrentState()
        registered = true
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
    }

    fun refresh() {
        _state.value = readCurrentState()
    }

    private fun readCurrentState(
        screenOnOverride: Boolean? = null,
        lockedOverride: Boolean? = null
    ): ScreenState {
        val screenOn = screenOnOverride ?: (powerManager?.isInteractive ?: true)
        val locked = lockedOverride ?: (keyguardManager?.isKeyguardLocked ?: false)
        val secure = keyguardManager?.isKeyguardSecure ?: false
        return ScreenState(
            isScreenOn = screenOn,
            isKeyguardLocked = locked,
            isSecureLock = secure
        )
    }
}
