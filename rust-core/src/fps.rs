//! Adaptive FPS pacing & performance profile advisor.
//! Never fabricates FPS: calculates actual rolling frame metrics from real Choreographer deltas.

use std::collections::VecDeque;

#[derive(Clone, Copy, Debug)]
pub struct FpsSnapshot {
    pub avg_fps: f32,
    pub avg_frame_ms: f32,
    pub p95_frame_ms: f32,
    pub dropped_frames: u32,
    pub total_frames: u64,
    pub blur_scale: f32,
    pub effect_tier: i32, // 0 = minimal, 1 = balanced, 2 = full
}

pub struct FpsTracker {
    samples_ms: VecDeque<f32>,
    dropped_frames: u32,
    total_frames: u64,
    capacity: usize,
}

impl FpsTracker {
    pub fn new(capacity: usize) -> Self {
        Self {
            samples_ms: VecDeque::with_capacity(capacity),
            dropped_frames: 0,
            total_frames: 0,
            capacity: capacity.max(16),
        }
    }

    pub fn record_frame(&mut self, frame_time_ms: f32, target_hz: f32) {
        if !frame_time_ms.is_finite() || frame_time_ms <= 0.1 || frame_time_ms > 1000.0 {
            return;
        }
        if self.samples_ms.len() >= self.capacity {
            self.samples_ms.pop_front();
        }
        self.samples_ms.push_back(frame_time_ms);
        self.total_frames = self.total_frames.saturating_add(1);

        let budget_ms = 1000.0 / target_hz.max(30.0);
        if frame_time_ms > budget_ms * 1.45 {
            self.dropped_frames = self.dropped_frames.saturating_add(1);
        }
    }

    pub fn reset(&mut self) {
        self.samples_ms.clear();
        self.dropped_frames = 0;
        self.total_frames = 0;
    }

    /// Computes live metrics + recommended effect tier.
    /// `profile`: 0 = ULTRA_SMOOTH, 1 = BALANCED, 2 = BATTERY_SAVER, 3 = CUSTOM
    /// `thermal_status`: Android PowerManager thermal status (0 = NONE .. 6 = SHUTDOWN)
    pub fn snapshot(
        &self,
        profile: i32,
        thermal_status: i32,
        power_saver: bool,
        custom_complexity: f32,
    ) -> FpsSnapshot {
        let (avg_frame_ms, p95_frame_ms) = if self.samples_ms.is_empty() {
            (0.0, 0.0)
        } else {
            let sum: f32 = self.samples_ms.iter().sum();
            let avg = sum / self.samples_ms.len() as f32;
            let mut sorted: Vec<f32> = self.samples_ms.iter().copied().collect();
            sorted.sort_by(|a, b| a.partial_cmp(b).unwrap_or(std::cmp::Ordering::Equal));
            let idx = ((sorted.len() as f32 * 0.95).floor() as usize).min(sorted.len() - 1);
            (avg, sorted[idx])
        };

        let avg_fps = if avg_frame_ms > 0.01 {
            (1000.0 / avg_frame_ms).min(240.0)
        } else {
            0.0
        };

        let (mut blur_scale, mut tier) = match profile {
            0 => (1.0f32, 2),                       // Ultra Smooth
            1 => (0.72f32, 1),                      // Balanced
            2 => (0.0f32, 0),                       // Battery Saver
            3 => {
                let c = custom_complexity.clamp(0.0, 1.0);
                let t = if c >= 0.7 { 2 } else if c >= 0.35 { 1 } else { 0 };
                (c, t)
            }
            _ => (0.8f32, 1),
        };

        if power_saver && profile != 0 {
            blur_scale *= 0.3;
            tier = tier.min(0);
        }

        // Thermal protection: degrade gracefully when device gets warm
        if thermal_status >= 3 {
            // SEVERE or worse
            blur_scale = 0.0;
            tier = 0;
        } else if thermal_status == 2 {
            // MODERATE
            blur_scale *= 0.5;
            tier = tier.min(1);
        }

        FpsSnapshot {
            avg_fps,
            avg_frame_ms,
            p95_frame_ms,
            dropped_frames: self.dropped_frames,
            total_frames: self.total_frames,
            blur_scale: blur_scale.clamp(0.0, 1.0),
            effect_tier: tier,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn computes_real_fps_and_drops() {
        let mut t = FpsTracker::new(60);
        for _ in 0..10 {
            t.record_frame(11.11, 90.0); // ~90Hz
        }
        t.record_frame(28.0, 90.0); // dropped frame
        let snap = t.snapshot(0, 0, false, 1.0);
        assert!(snap.avg_fps > 70.0 && snap.avg_fps < 92.0);
        assert_eq!(snap.dropped_frames, 1);
    }

    #[test]
    fn thermal_throttling_reduces_effects() {
        let t = FpsTracker::new(30);
        let snap = t.snapshot(0, 3, false, 1.0);
        assert_eq!(snap.effect_tier, 0);
        assert_eq!(snap.blur_scale, 0.0);
    }
}
