//! Critically/under-damped analytical spring physics solver for ZEVU.
//!
//! Designed to run at arbitrary display refresh rates (60/72/90/120/144Hz)
//! with sub-stepping for rock-solid stability and interruptible retargeting.

#[derive(Clone, Copy, Debug)]
pub struct SpringState {
    pub value: f32,
    pub velocity: f32,
    pub settled: bool,
}

/// Advances a spring state toward `target` over `dt_sec`.
/// Uses semi-implicit Euler with fixed sub-steps to guarantee stability even on frame drops.
pub fn step_spring(
    value: f32,
    velocity: f32,
    target: f32,
    stiffness: f32,
    damping_ratio: f32,
    dt_sec: f32,
    epsilon: f32,
) -> SpringState {
    let clamped_dt = dt_sec.clamp(0.0, 0.05);
    let safe_stiffness = stiffness.clamp(20.0, 2500.0);
    let safe_ratio = damping_ratio.clamp(0.25, 2.5);
    let damping = 2.0 * safe_ratio * safe_stiffness.sqrt();

    let sub_steps = if clamped_dt > 0.012 { 4 } else { 2 };
    let h = clamped_dt / sub_steps as f32;

    let mut x = value;
    let mut v = velocity;

    for _ in 0..sub_steps {
        let disp = x - target;
        let accel = -safe_stiffness * disp - damping * v;
        v += accel * h;
        x += v * h;
    }

    let eps = epsilon.max(0.0005);
    let disp_abs = (x - target).abs();
    let vel_abs = v.abs();

    if disp_abs < eps && vel_abs < eps * 10.0 {
        SpringState {
            value: target,
            velocity: 0.0,
            settled: true,
        }
    } else {
        SpringState {
            value: x,
            velocity: v,
            settled: false,
        }
    }
}

/// Computes smooth morph factor with subtle liquid overshoot mapped to [0, 1.15].
pub fn morph_profile(progress: f32, kind_code: i32, intensity: f32) -> f32 {
    let t = progress.clamp(0.0, 1.0);
    let base_curve = 1.0 - (1.0 - t).powi(3);
    let overshoot_amp = match kind_code {
        0 | 1 => 0.045, // calls & urgent: crisp, assertive
        2 => 0.055,     // music: fluid organic bounce
        5 => 0.065,     // charging: energetic surge
        _ => 0.04,
    } * intensity.clamp(0.0, 2.0);
    let wave = (t * std::f32::consts::PI).sin() * overshoot_amp * (1.0 - t);
    (base_curve + wave).clamp(0.0, 1.2)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn spring_converges_to_target_at_120hz() {
        let mut s = SpringState { value: 0.0, velocity: 0.0, settled: false };
        for _ in 0..120 {
            s = step_spring(s.value, s.velocity, 1.0, 320.0, 0.78, 1.0 / 120.0, 0.001);
        }
        assert!((s.value - 1.0).abs() < 0.01);
        assert!(s.settled);
    }

    #[test]
    fn spring_is_stable_on_frame_spike() {
        let s = step_spring(0.0, 0.0, 100.0, 500.0, 0.7, 0.5, 0.01);
        assert!(s.value.is_finite());
        assert!(s.velocity.is_finite());
    }
}
