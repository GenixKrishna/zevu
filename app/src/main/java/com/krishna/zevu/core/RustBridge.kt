package com.krishna.zevu.core

import android.util.Log
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * JNI Bridge to ZEVU's lightweight Rust core library (`libzevu_core.so`).
 * All critical calculations (priority engine, spring physics, FPS advisor,
 * UPI validation/URI encoding, timer formatting) run in native Rust.
 * If the native library fails to load in a unit-test JVM environment,
 * clean deterministic Kotlin fallbacks guarantee zero crashes.
 */
object RustBridge {
    private const val TAG = "ZevuRustBridge"

    @Volatile
    var isNativeLoaded: Boolean = false
        private set

    init {
        try {
            System.loadLibrary("zevu_core")
            isNativeLoaded = true
            Log.i(TAG, "Loaded native library: ${nativeVersion()}")
        } catch (t: UnsatisfiedLinkError) {
            isNativeLoaded = false
            Log.w(TAG, "Native library unavailable in current runtime, using fallback: ${t.message}")
        }
    }

    // --- Native declarations ---
    private external fun nativeVersion(): String
    private external fun nativePushEvent(
        id: String,
        dedupKey: String,
        kindCode: Int,
        priorityOverride: Int,
        createdMs: Long,
        ttlMs: Long,
        pinned: Boolean,
        urgent: Boolean
    ): String
    private external fun nativeRemoveEvent(id: String, nowMs: Long): String
    private external fun nativeSetPinned(id: String, pinned: Boolean, nowMs: Long): String
    private external fun nativeCycleEvent(direction: Int, nowMs: Long): String
    private external fun nativeGetActiveEventId(nowMs: Long): String
    private external fun nativeGetOrderedIdsCsv(nowMs: Long): String
    private external fun nativeClearEvents()
    private external fun nativeStepSpring(
        value: Float,
        velocity: Float,
        target: Float,
        stiffness: Float,
        dampingRatio: Float,
        dtSec: Float,
        epsilon: Float
    ): FloatArray
    private external fun nativeMorphProfile(progress: Float, kindCode: Int, intensity: Float): Float
    private external fun nativeRecordFrame(frameTimeMs: Float, targetHz: Float)
    private external fun nativeResetFps()
    private external fun nativeFpsSnapshot(
        profile: Int,
        thermalStatus: Int,
        powerSaver: Boolean,
        customComplexity: Float
    ): FloatArray
    private external fun nativeBuildUpiUri(
        upiId: String,
        payeeName: String,
        rawAmount: String,
        note: String
    ): String
    private external fun nativeValidateAmount(rawAmount: String): String
    private external fun nativeFormatDuration(ms: Long): String

    // --- Public API ---

    fun engineVersion(): String = if (isNativeLoaded) {
        try { nativeVersion() } catch (_: Throwable) { "zevu-kotlin-fallback 1.0.0" }
    } else {
        "zevu-kotlin-fallback 1.0.0"
    }

    fun pushEvent(
        id: String,
        dedupKey: String,
        kindCode: Int,
        priorityOverride: Int = 0,
        createdMs: Long = System.currentTimeMillis(),
        ttlMs: Long = 0L,
        pinned: Boolean = false,
        urgent: Boolean = false
    ): String? {
        if (!isNativeLoaded) return id
        return nativePushEvent(id, dedupKey, kindCode, priorityOverride, createdMs, ttlMs, pinned, urgent)
            .ifBlank { null }
    }

    fun removeEvent(id: String, nowMs: Long = System.currentTimeMillis()): String? {
        if (!isNativeLoaded) return null
        return nativeRemoveEvent(id, nowMs).ifBlank { null }
    }

    fun setPinned(id: String, pinned: Boolean, nowMs: Long = System.currentTimeMillis()): String? {
        if (!isNativeLoaded) return null
        return nativeSetPinned(id, pinned, nowMs).ifBlank { null }
    }

    fun cycleEvent(direction: Int, nowMs: Long = System.currentTimeMillis()): String? {
        if (!isNativeLoaded) return null
        return nativeCycleEvent(direction, nowMs).ifBlank { null }
    }

    fun getActiveEventId(nowMs: Long = System.currentTimeMillis()): String? {
        if (!isNativeLoaded) return null
        return nativeGetActiveEventId(nowMs).ifBlank { null }
    }

    fun getOrderedIds(nowMs: Long = System.currentTimeMillis()): List<String> {
        if (!isNativeLoaded) return emptyList()
        val csv = nativeGetOrderedIdsCsv(nowMs)
        return if (csv.isBlank()) emptyList() else csv.split(',').filter { it.isNotBlank() }
    }

    fun clearEvents() {
        if (isNativeLoaded) nativeClearEvents()
    }

    data class SpringStep(val value: Float, val velocity: Float, val settled: Boolean)

    fun stepSpring(
        value: Float,
        velocity: Float,
        target: Float,
        stiffness: Float,
        dampingRatio: Float,
        dtSec: Float,
        epsilon: Float = 0.001f
    ): SpringStep {
        if (isNativeLoaded) {
            val out = nativeStepSpring(value, velocity, target, stiffness, dampingRatio, dtSec, epsilon)
            if (out.size >= 3) {
                return SpringStep(out[0], out[1], out[2] >= 0.5f)
            }
        }
        // Fallback solver matching Rust logic
        val dt = dtSec.coerceIn(0f, 0.05f)
        val k = stiffness.coerceIn(20f, 2500f)
        val z = dampingRatio.coerceIn(0.25f, 2.5f)
        val c = 2f * z * sqrt(k)
        val steps = if (dt > 0.012f) 4 else 2
        val h = dt / steps
        var x = value
        var v = velocity
        repeat(steps) {
            val a = -k * (x - target) - c * v
            v += a * h
            x += v * h
        }
        val eps = max(epsilon, 0.0005f)
        return if (abs(x - target) < eps && abs(v) < eps * 10f) {
            SpringStep(target, 0f, true)
        } else {
            SpringStep(x, v, false)
        }
    }

    fun morphProfile(progress: Float, kindCode: Int, intensity: Float): Float {
        if (isNativeLoaded) return nativeMorphProfile(progress, kindCode, intensity)
        val t = progress.coerceIn(0f, 1f)
        val base = 1f - (1f - t).pow(3)
        val amp = 0.045f * intensity.coerceIn(0f, 2f)
        return (base + sin(t * Math.PI.toFloat()) * amp * (1f - t)).coerceIn(0f, 1.2f)
    }

    fun recordFrame(frameTimeMs: Float, targetHz: Float) {
        if (isNativeLoaded) nativeRecordFrame(frameTimeMs, targetHz)
    }

    fun resetFps() {
        if (isNativeLoaded) nativeResetFps()
    }

    data class FpsMetrics(
        val avgFps: Float,
        val avgFrameMs: Float,
        val p95FrameMs: Float,
        val droppedFrames: Int,
        val totalFrames: Long,
        val blurScale: Float,
        val effectTier: Int
    )

    fun fpsSnapshot(
        profileCode: Int,
        thermalStatus: Int,
        powerSaver: Boolean,
        customComplexity: Float
    ): FpsMetrics {
        if (isNativeLoaded) {
            val out = nativeFpsSnapshot(profileCode, thermalStatus, powerSaver, customComplexity)
            if (out.size >= 7) {
                return FpsMetrics(
                    avgFps = out[0],
                    avgFrameMs = out[1],
                    p95FrameMs = out[2],
                    droppedFrames = out[3].toInt(),
                    totalFrames = out[4].toLong(),
                    blurScale = out[5],
                    effectTier = out[6].toInt()
                )
            }
        }
        return FpsMetrics(0f, 0f, 0f, 0, 0L, if (profileCode == 2) 0f else 0.8f, 1)
    }

    sealed class UpiResult {
        data class Success(val value: String) : UpiResult()
        data class Error(val message: String) : UpiResult()
    }

    fun buildUpiUri(upiId: String, payeeName: String, rawAmount: String, note: String): UpiResult {
        val res = if (isNativeLoaded) {
            nativeBuildUpiUri(upiId, payeeName, rawAmount, note)
        } else {
            fallbackBuildUpiUri(upiId, payeeName, rawAmount, note)
        }
        return if (res.startsWith("OK|")) {
            UpiResult.Success(res.removePrefix("OK|"))
        } else {
            UpiResult.Error(res.removePrefix("ERR|").ifBlank { "Invalid amount" })
        }
    }

    fun validateAmount(rawAmount: String): UpiResult {
        val res = if (isNativeLoaded) {
            nativeValidateAmount(rawAmount)
        } else {
            fallbackValidateAmount(rawAmount)
        }
        return if (res.startsWith("OK|")) {
            UpiResult.Success(res.removePrefix("OK|"))
        } else {
            UpiResult.Error(res.removePrefix("ERR|").ifBlank { "Invalid amount" })
        }
    }

    fun formatDuration(ms: Long): String {
        if (isNativeLoaded) return nativeFormatDuration(ms)
        val totalSec = max(0L, ms / 1000L)
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    private fun fallbackValidateAmount(raw: String): String {
        val t = raw.trim().replace(",", "").replace("₹", "")
        if (t.isEmpty()) return "ERR|Enter an amount in INR"
        if (t.startsWith("-") || t.startsWith("+")) return "ERR|Amount must be greater than ₹0"
        if (!Regex("""^\d+(\.\d{1,2})?$""").matches(t)) {
            return if (Regex("""^\d+\.\d{3,}$""").matches(t)) {
                "ERR|Use at most 2 decimal places"
            } else {
                "ERR|Enter a valid number (e.g. 50 or 75.50)"
            }
        }
        val d = t.toDoubleOrNull() ?: return "ERR|Enter a valid number"
        if (!d.isFinite() || d <= 0.0) return "ERR|Amount must be greater than ₹0"
        if (d > 100_000.0) return "ERR|Amount cannot exceed ₹1,00,000"
        return if (d % 1.0 == 0.0) "OK|${d.toLong()}" else "OK|${"%.2f".format(d)}"
    }

    private fun fallbackPercentEncode(input: String): String {
        val sb = StringBuilder(input.length + 8)
        for (b in input.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt() and 0xFF
            val ok = (c in 'A'.code..'Z'.code) || (c in 'a'.code..'z'.code) ||
                (c in '0'.code..'9'.code) || c == '-'.code || c == '_'.code ||
                c == '.'.code || c == '~'.code
            if (ok) sb.append(c.toChar()) else sb.append("%%%02X".format(c))
        }
        return sb.toString()
    }

    private fun fallbackBuildUpiUri(upiId: String, payeeName: String, rawAmount: String, note: String): String {
        val amtRes = fallbackValidateAmount(rawAmount)
        if (amtRes.startsWith("ERR|")) return amtRes
        val amt = amtRes.removePrefix("OK|")
        val pa = upiId.trim().split('@').joinToString("@") { fallbackPercentEncode(it) }
        val pn = fallbackPercentEncode(payeeName.trim())
        val tn = fallbackPercentEncode(note.trim())
        return "OK|upi://pay?pa=$pa&pn=$pn&am=$amt&cu=INR&tn=$tn"
    }
}
