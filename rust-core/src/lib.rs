//! ZEVU Rust Core — Zero-dependency native library with direct JNI entry points.

pub mod fps;
mod jni_raw;
pub mod priority;
pub mod spring;
pub mod timer;
pub mod upi;

use std::sync::{Mutex, OnceLock};

use fps::FpsTracker;
use jni_raw::{JBoolean, JClass, JFloat, JFloatArray, JInt, JLong, JNIEnv, JString, JNI_FALSE, JNI_TRUE};
use priority::PriorityEngine;

static PRIORITY_ENGINE: OnceLock<Mutex<PriorityEngine>> = OnceLock::new();
static FPS_TRACKER: OnceLock<Mutex<FpsTracker>> = OnceLock::new();

fn priority() -> &'static Mutex<PriorityEngine> {
    PRIORITY_ENGINE.get_or_init(|| Mutex::new(PriorityEngine::new()))
}

fn fps_tracker() -> &'static Mutex<FpsTracker> {
    FPS_TRACKER.get_or_init(|| Mutex::new(FpsTracker::new(120)))
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeVersion(
    env: JNIEnv,
    _class: JClass,
) -> JString {
    env.new_string("zevu-rust-core 1.0.0")
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativePushEvent(
    env: JNIEnv,
    _class: JClass,
    id: JString,
    dedup_key: JString,
    kind_code: JInt,
    priority_override: JInt,
    created_ms: JLong,
    ttl_ms: JLong,
    pinned: JBoolean,
    urgent: JBoolean,
) -> JString {
    let id_str = env.get_string(id);
    let dedup_str = env.get_string(dedup_key);
    let active = priority()
        .lock()
        .ok()
        .and_then(|mut eng| {
            eng.push_event(
                id_str,
                dedup_str,
                kind_code,
                priority_override,
                created_ms,
                ttl_ms,
                pinned == JNI_TRUE,
                urgent == JNI_TRUE,
            )
        })
        .unwrap_or_default();
    env.new_string(&active)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeRemoveEvent(
    env: JNIEnv,
    _class: JClass,
    id: JString,
    now_ms: JLong,
) -> JString {
    let id_str = env.get_string(id);
    let active = priority()
        .lock()
        .ok()
        .and_then(|mut eng| eng.remove_event(&id_str, now_ms))
        .unwrap_or_default();
    env.new_string(&active)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeSetPinned(
    env: JNIEnv,
    _class: JClass,
    id: JString,
    pinned: JBoolean,
    now_ms: JLong,
) -> JString {
    let id_str = env.get_string(id);
    let active = priority()
        .lock()
        .ok()
        .and_then(|mut eng| eng.set_pinned(&id_str, pinned == JNI_TRUE, now_ms))
        .unwrap_or_default();
    env.new_string(&active)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeCycleEvent(
    env: JNIEnv,
    _class: JClass,
    direction: JInt,
    now_ms: JLong,
) -> JString {
    let active = priority()
        .lock()
        .ok()
        .and_then(|mut eng| eng.cycle_event(direction, now_ms))
        .unwrap_or_default();
    env.new_string(&active)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeGetActiveEventId(
    env: JNIEnv,
    _class: JClass,
    now_ms: JLong,
) -> JString {
    let active = priority()
        .lock()
        .ok()
        .and_then(|mut eng| eng.get_active_id(now_ms))
        .unwrap_or_default();
    env.new_string(&active)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeGetOrderedIdsCsv(
    env: JNIEnv,
    _class: JClass,
    now_ms: JLong,
) -> JString {
    let csv = priority()
        .lock()
        .ok()
        .map(|mut eng| eng.ordered_ids(now_ms).join(","))
        .unwrap_or_default();
    env.new_string(&csv)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeClearEvents(
    _env: JNIEnv,
    _class: JClass,
) {
    if let Ok(mut eng) = priority().lock() {
        eng.clear_all();
    }
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeStepSpring(
    env: JNIEnv,
    _class: JClass,
    value: JFloat,
    velocity: JFloat,
    target: JFloat,
    stiffness: JFloat,
    damping_ratio: JFloat,
    dt_sec: JFloat,
    epsilon: JFloat,
) -> JFloatArray {
    let next = spring::step_spring(value, velocity, target, stiffness, damping_ratio, dt_sec, epsilon);
    let out = [
        next.value,
        next.velocity,
        if next.settled { 1.0 } else { 0.0 },
    ];
    env.new_float_array(&out)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeMorphProfile(
    _env: JNIEnv,
    _class: JClass,
    progress: JFloat,
    kind_code: JInt,
    intensity: JFloat,
) -> JFloat {
    spring::morph_profile(progress, kind_code, intensity)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeRecordFrame(
    _env: JNIEnv,
    _class: JClass,
    frame_time_ms: JFloat,
    target_hz: JFloat,
) {
    if let Ok(mut tracker) = fps_tracker().lock() {
        tracker.record_frame(frame_time_ms, target_hz);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeResetFps(
    _env: JNIEnv,
    _class: JClass,
) {
    if let Ok(mut tracker) = fps_tracker().lock() {
        tracker.reset();
    }
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeFpsSnapshot(
    env: JNIEnv,
    _class: JClass,
    profile: JInt,
    thermal_status: JInt,
    power_saver: JBoolean,
    custom_complexity: JFloat,
) -> JFloatArray {
    let snap = fps_tracker()
        .lock()
        .ok()
        .map(|t| t.snapshot(profile, thermal_status, power_saver == JNI_TRUE, custom_complexity))
        .unwrap_or(fps::FpsSnapshot {
            avg_fps: 0.0,
            avg_frame_ms: 0.0,
            p95_frame_ms: 0.0,
            dropped_frames: 0,
            total_frames: 0,
            blur_scale: 0.8,
            effect_tier: 1,
        });
    let out = [
        snap.avg_fps,
        snap.avg_frame_ms,
        snap.p95_frame_ms,
        snap.dropped_frames as f32,
        snap.total_frames as f32,
        snap.blur_scale,
        snap.effect_tier as f32,
    ];
    env.new_float_array(&out)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeBuildUpiUri(
    env: JNIEnv,
    _class: JClass,
    upi_id: JString,
    payee_name: JString,
    raw_amount: JString,
    note: JString,
) -> JString {
    let id = env.get_string(upi_id);
    let pn = env.get_string(payee_name);
    let amt = env.get_string(raw_amount);
    let tn = env.get_string(note);
    let response = match upi::build_upi_uri(&id, &pn, &amt, &tn) {
        Ok(uri) => format!("OK|{}", uri),
        Err(err) => format!("ERR|{}", err.message()),
    };
    env.new_string(&response)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeValidateAmount(
    env: JNIEnv,
    _class: JClass,
    raw_amount: JString,
) -> JString {
    let amt = env.get_string(raw_amount);
    let response = match upi::validate_amount(&amt) {
        Ok(norm) => format!("OK|{}", norm),
        Err(err) => format!("ERR|{}", err.message()),
    };
    env.new_string(&response)
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeFormatDuration(
    env: JNIEnv,
    _class: JClass,
    ms: JLong,
) -> JString {
    env.new_string(&timer::format_duration_ms(ms))
}

#[no_mangle]
pub extern "system" fn Java_com_krishna_zevu_core_RustBridge_nativeCheckPositive(
    _env: JNIEnv,
    _class: JClass,
    val: JFloat,
) -> JBoolean {
    if val.is_finite() && val > 0.0 {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}
