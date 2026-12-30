package com.krishna.zevu.integrations

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.krishna.zevu.ZevuApp
import com.krishna.zevu.core.EventHub
import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandEvent
import com.krishna.zevu.core.RustBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TimerState(
    val running: Boolean = false,
    val isStopwatch: Boolean = false,
    val label: String = "Focus Timer",
    val remainingMs: Long = 0L,
    val totalMs: Long = 0L,
    val elapsedMs: Long = 0L,
    val customCounter: Int = 0
)

/**
 * Event-driven Stopwatch, Countdown Timer, and Live Activity Counter engine.
 * Zero polling when idle! Only schedules 1s ticks while a timer/stopwatch is actively running.
 */
object TimerEngine {
    private const val EVENT_ID = "zevu_live_timer"
    private const val COUNTER_EVENT_ID = "zevu_live_counter"

    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null

    private var endElapsedRealtime: Long = 0L
    private var startElapsedRealtime: Long = 0L
    private var pausedRemainingMs: Long = 0L
    private var pausedElapsedMs: Long = 0L

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private val tickRunnable = object : Runnable {
        override fun run() {
            val s = _state.value
            if (!s.running) return
            val cfg = appContext?.let { ZevuApp.instance.preferences.current() }
            if (cfg != null && !cfg.enableTimers) {
                stop()
                return
            }

            if (s.isStopwatch) {
                val elapsed = SystemClock.elapsedRealtime() - startElapsedRealtime
                _state.value = s.copy(elapsedMs = elapsed)
                publishEvent(
                    title = s.label,
                    subtitle = RustBridge.formatDuration(elapsed),
                    progress = null,
                    running = true,
                    stopwatch = true
                )
                handler.postDelayed(this, 1000L)
            } else {
                val rem = (endElapsedRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                val progress = if (s.totalMs > 0) 1f - (rem.toFloat() / s.totalMs.toFloat()) else 1f
                if (rem <= 0L) {
                    _state.value = s.copy(running = false, remainingMs = 0L)
                    EventHub.post(
                        IslandEvent(
                            id = EVENT_ID,
                            dedupKey = EVENT_ID,
                            type = EventType.ALARM_URGENT,
                            title = "${s.label} finished",
                            subtitle = "Tap to dismiss",
                            body = "Timer completed",
                            appName = "ZEVU Timer",
                            accentHex = 0xFFFFAD42,
                            ttlMs = 15_000L,
                            urgent = true,
                            progress = 1f,
                            isTimerRunning = false
                        )
                    )
                } else {
                    _state.value = s.copy(remainingMs = rem)
                    publishEvent(
                        title = s.label,
                        subtitle = RustBridge.formatDuration(rem),
                        progress = progress.coerceIn(0f, 1f),
                        running = true,
                        stopwatch = false
                    )
                    handler.postDelayed(this, 1000L)
                }
            }
        }
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun startCountdown(minutes: Int, label: String = "Countdown") {
        startCountdownSeconds(minutes.coerceAtLeast(1) * 60L, label)
    }

    fun startCountdownSeconds(seconds: Long, label: String = "Countdown") {
        handler.removeCallbacks(tickRunnable)
        val totalMs = seconds.coerceAtLeast(1L) * 1000L
        endElapsedRealtime = SystemClock.elapsedRealtime() + totalMs
        pausedRemainingMs = totalMs
        _state.value = _state.value.copy(
            running = true,
            isStopwatch = false,
            label = label,
            remainingMs = totalMs,
            totalMs = totalMs
        )
        publishEvent(label, RustBridge.formatDuration(totalMs), 0f, running = true, stopwatch = false)
        handler.postDelayed(tickRunnable, 1000L)
    }

    fun startStopwatch(label: String = "Stopwatch") {
        handler.removeCallbacks(tickRunnable)
        val base = pausedElapsedMs
        startElapsedRealtime = SystemClock.elapsedRealtime() - base
        _state.value = _state.value.copy(
            running = true,
            isStopwatch = true,
            label = label,
            elapsedMs = base
        )
        publishEvent(label, RustBridge.formatDuration(base), null, running = true, stopwatch = true)
        handler.postDelayed(tickRunnable, 1000L)
    }

    fun togglePauseResume() {
        val s = _state.value
        if (s.running) {
            handler.removeCallbacks(tickRunnable)
            if (s.isStopwatch) {
                pausedElapsedMs = SystemClock.elapsedRealtime() - startElapsedRealtime
                _state.value = s.copy(running = false, elapsedMs = pausedElapsedMs)
                publishEvent(s.label, "${RustBridge.formatDuration(pausedElapsedMs)} · Paused", null, false, true)
            } else {
                pausedRemainingMs = (endElapsedRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _state.value = s.copy(running = false, remainingMs = pausedRemainingMs)
                val prog = if (s.totalMs > 0) 1f - (pausedRemainingMs.toFloat() / s.totalMs) else 0f
                publishEvent(s.label, "${RustBridge.formatDuration(pausedRemainingMs)} · Paused", prog, false, false)
            }
        } else {
            if (s.isStopwatch) {
                startStopwatch(s.label)
            } else if (pausedRemainingMs > 0L) {
                endElapsedRealtime = SystemClock.elapsedRealtime() + pausedRemainingMs
                _state.value = s.copy(running = true)
                handler.postDelayed(tickRunnable, 1000L)
            }
        }
    }

    fun stop() {
        handler.removeCallbacks(tickRunnable)
        pausedRemainingMs = 0L
        pausedElapsedMs = 0L
        _state.value = TimerState(customCounter = _state.value.customCounter)
        EventHub.remove(EVENT_ID)
    }

    fun incrementCounter(step: Int = 1, label: String = "Live Counter") {
        val next = (_state.value.customCounter + step).coerceAtLeast(0)
        _state.value = _state.value.copy(customCounter = next)
        EventHub.post(
            IslandEvent(
                id = COUNTER_EVENT_ID,
                dedupKey = COUNTER_EVENT_ID,
                type = EventType.TIMER_ACTIVITY,
                title = label,
                subtitle = "$next",
                body = "Live activity counter",
                appName = "ZEVU",
                accentHex = 0xFFFFAD42,
                extraBadge = "$next",
                ttlMs = 0L
            )
        )
    }

    fun resetCounter() {
        _state.value = _state.value.copy(customCounter = 0)
        EventHub.remove(COUNTER_EVENT_ID)
    }

    private fun publishEvent(
        title: String,
        subtitle: String,
        progress: Float?,
        running: Boolean,
        stopwatch: Boolean
    ) {
        EventHub.post(
            IslandEvent(
                id = EVENT_ID,
                dedupKey = EVENT_ID,
                type = EventType.TIMER_ACTIVITY,
                title = title,
                subtitle = subtitle,
                body = if (stopwatch) "Stopwatch active" else "Countdown active",
                appName = "ZEVU Timer",
                accentHex = 0xFFFFAD42,
                progress = progress,
                isTimerRunning = running,
                isStopwatch = stopwatch,
                extraBadge = subtitle.substringBefore(" ·"),
                ttlMs = 0L
            )
        )
    }
}
