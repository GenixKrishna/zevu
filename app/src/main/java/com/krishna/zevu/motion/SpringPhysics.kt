package com.krishna.zevu.motion

import com.krishna.zevu.core.EventType
import com.krishna.zevu.core.IslandConfig
import com.krishna.zevu.core.RustBridge

data class MotionProfile(
    val stiffness: Float,
    val dampingRatio: Float,
    val blurAlphaBoost: Float
)

/**
 * Interruptible spring state driven by Rust `step_spring` physics.
 * Supports per-event motion profiles and live target retargeting without glitches.
 */
class SpringValue(initial: Float = 0f) {
    var value: Float = initial
        private set
    var velocity: Float = 0f
        private set
    var target: Float = initial
        private set
    var isSettled: Boolean = true
        private set

    fun retarget(newTarget: Float) {
        target = newTarget
        if (kotlin.math.abs(value - newTarget) > 0.0005f || kotlin.math.abs(velocity) > 0.005f) {
            isSettled = false
        }
    }

    fun snapTo(newValue: Float) {
        value = newValue
        target = newValue
        velocity = 0f
        isSettled = true
    }

    fun step(
        stiffness: Float,
        dampingRatio: Float,
        dtSec: Float,
        epsilon: Float = 0.001f
    ): Float {
        if (isSettled) return value
        val next = RustBridge.stepSpring(
            value = value,
            velocity = velocity,
            target = target,
            stiffness = stiffness,
            dampingRatio = dampingRatio,
            dtSec = dtSec,
            epsilon = epsilon
        )
        value = next.value
        velocity = next.velocity
        isSettled = next.settled
        return value
    }

    companion object {
        /**
         * Starting tuning targets matched to ZEVU spec:
         * - Expansion ~350ms, Collapse ~280ms, Content reveal ~180ms, Blur ~200ms.
         */
        fun profileFor(type: EventType, expanding: Boolean, config: IslandConfig): MotionProfile {
            if (config.reducedMotion) {
                return MotionProfile(stiffness = 1200f, dampingRatio = 1.0f, blurAlphaBoost = 0f)
            }
            val speedScale = config.animationSpeed.coerceIn(0.5f, 1.8f)
            val springScale = config.springIntensity.coerceIn(0.3f, 1.6f)
            val baseStiffness = if (expanding) 290f else 390f
            val baseDamping = if (expanding) 0.78f else 0.88f

            val (typeStiffMult, typeDampMult) = if (config.eventSpecificMotion) {
                when (type) {
                    EventType.CALL -> 1.18f to 0.90f          // urgent, poised
                    EventType.ALARM_URGENT -> 1.28f to 0.86f  // snappy alert
                    EventType.MEDIA -> 0.95f to 0.94f         // fluid, silky
                    EventType.CHARGING -> 1.05f to 0.84f      // energetic surge
                    EventType.MESSAGE -> 1.10f to 0.90f       // crisp arrival
                    EventType.NOTIFICATION -> 1.08f to 0.92f
                    EventType.TIMER_ACTIVITY -> 1.0f to 0.96f
                    EventType.SYSTEM_STATUS -> 1.22f to 0.95f
                    EventType.IDLE -> 0.98f to 0.92f
                }
            } else {
                1f to 1f
            }

            val finalStiffness = (baseStiffness * typeStiffMult * speedScale * speedScale).coerceIn(120f, 1400f)
            val finalDamping = (baseDamping * typeDampMult / (0.65f + 0.35f * springScale)).coerceIn(0.45f, 1.15f)
            return MotionProfile(
                stiffness = finalStiffness,
                dampingRatio = finalDamping,
                blurAlphaBoost = if (config.blurTransitions) config.blurIntensity else 0f
            )
        }
    }
}
