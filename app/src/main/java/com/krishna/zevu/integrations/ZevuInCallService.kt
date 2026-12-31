package com.krishna.zevu.integrations

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.RustBridge

/**
 * Official opt-in Android `InCallService` integration.
 *
 * Activated ONLY if the user explicitly grants ZEVU the Default Dialer role (`RoleManager.ROLE_DIALER`).
 * Never silently takes over the dialer, never auto-answers, never silently places calls.
 * When ZEVU is not the default dialer, incoming calls are handled gracefully through authorized
 * call notification actions in `ZevuNotificationListener`.
 */
class ZevuInCallService : InCallService() {

    private val handler = Handler(Looper.getMainLooper())
    private var activeCall: Call? = null
    private var connectTimeMs: Long = 0L

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            publishCallState(call, state)
        }
    }

    private val durationTicker = object : Runnable {
        override fun run() {
            val call = activeCall ?: return
            if (call.state == Call.STATE_ACTIVE && connectTimeMs > 0L) {
                val dur = RustBridge.formatDuration(System.currentTimeMillis() - connectTimeMs)
                EventHub.updateInPlace(CALL_EVENT_ID) {
                    it.copy(subtitle = dur, body = "Ongoing · $dur", isOngoingCall = true)
                }
                handler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        activeInstance = this
        activeCall = call
        call.registerCallback(callCallback)
        publishCallState(call, call.state)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        handler.removeCallbacks(durationTicker)
        call.unregisterCallback(callCallback)
        if (activeCall === call) {
            activeCall = null
            connectTimeMs = 0L
            EventHub.remove(CALL_EVENT_ID)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(durationTicker)
        if (activeInstance === this) activeInstance = null
        super.onDestroy()
    }

    private fun publishCallState(call: Call, state: Int) {
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()
        val display = call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
            ?: number.ifBlank { "Unknown Caller" }
        when (state) {
            Call.STATE_RINGING -> {
                handler.removeCallbacks(durationTicker)
                EventHub.post(
                    IslandEvent(
                        id = CALL_EVENT_ID,
                        dedupKey = CALL_EVENT_ID,
                        type = EventType.CALL,
                        title = display,
                        subtitle = number,
                        body = "Incoming call",
                        appName = "ZEVU Calls",
                        accentHex = 0xFF40E5A0,
                        urgent = true
                    )
                )
            }
            Call.STATE_ACTIVE -> {
                connectTimeMs = if (connectTimeMs == 0L) System.currentTimeMillis() else connectTimeMs
                EventHub.post(
                    IslandEvent(
                        id = CALL_EVENT_ID,
                        dedupKey = CALL_EVENT_ID,
                        type = EventType.CALL,
                        title = display,
                        subtitle = "00:00",
                        body = "Ongoing · 00:00",
                        appName = "ZEVU Calls",
                        accentHex = 0xFF40E5A0,
                        isOngoingCall = true,
                        urgent = true
                    )
                )
                handler.removeCallbacks(durationTicker)
                handler.postDelayed(durationTicker, 1000L)
            }
            Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> {
                handler.removeCallbacks(durationTicker)
                EventHub.remove(CALL_EVENT_ID)
            }
            else -> {}
        }
    }

    companion object {
        const val CALL_EVENT_ID = "zevu_telecom_call"

        @Volatile
        private var activeInstance: ZevuInCallService? = null

        fun isDefaultDialer(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = context.getSystemService(RoleManager::class.java)
                rm?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            } else false
        }

        fun createRequestDialerIntent(context: Context): Intent? {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = context.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                    rm.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                } else null
            } else null
        }

        fun answerCall() {
            activeInstance?.activeCall?.answer(0)
        }

        fun rejectOrEndCall() {
            val call = activeInstance?.activeCall ?: return
            if (call.state == Call.STATE_RINGING) call.reject(false, null)
            else call.disconnect()
        }

        fun toggleSpeaker() {
            val svc = activeInstance ?: return
            val isSpeaker = svc.callAudioState?.route == CallAudioState.ROUTE_SPEAKER
            svc.setAudioRoute(if (isSpeaker) CallAudioState.ROUTE_EARPIECE else CallAudioState.ROUTE_SPEAKER)
        }

        fun toggleMute() {
            val svc = activeInstance ?: return
            val muted = svc.callAudioState?.isMuted == true
            svc.setMuted(!muted)
        }
    }
}
