//! Minimal zero-dependency JNI ABI bindings verified against Android NDK r27 `jni.h`.
//! Exact JNINativeInterface slot indices:
//! - 167: NewStringUTF
//! - 169: GetStringUTFChars
//! - 170: ReleaseStringUTFChars
//! - 181: NewFloatArray
//! - 213: SetFloatArrayRegion

use std::ffi::{CStr, CString};
use std::os::raw::{c_char, c_void};
use std::ptr;

pub type JClass = *mut c_void;
pub type JString = *mut c_void;
pub type JFloatArray = *mut c_void;
pub type JBoolean = u8;
pub type JInt = i32;
pub type JLong = i64;
pub type JFloat = f32;
pub type JSize = i32;

pub const JNI_FALSE: JBoolean = 0;
pub const JNI_TRUE: JBoolean = 1;

/// Pointer to the JNINativeInterface function table (`const struct JNINativeInterface**`).
#[repr(transparent)]
#[derive(Copy, Clone)]
pub struct JNIEnv(*const *const *const c_void);

type NewStringUTFn = unsafe extern "system" fn(JNIEnv, *const c_char) -> JString;
type GetStringUTFCharsFn = unsafe extern "system" fn(JNIEnv, JString, *mut JBoolean) -> *const c_char;
type ReleaseStringUTFCharsFn = unsafe extern "system" fn(JNIEnv, JString, *const c_char);
type NewFloatArrayFn = unsafe extern "system" fn(JNIEnv, JSize) -> JFloatArray;
type SetFloatArrayRegionFn = unsafe extern "system" fn(JNIEnv, JFloatArray, JSize, JSize, *const JFloat);

impl JNIEnv {
    #[inline]
    unsafe fn slot(self, index: usize) -> *const c_void {
        let vtable = *self.0;
        *vtable.add(index)
    }

    /// Reads a Java `String` into an owned Rust `String`. Returns empty string on null/error.
    pub fn get_string(self, jstr: JString) -> String {
        if self.0.is_null() || jstr.is_null() {
            return String::new();
        }
        unsafe {
            let get_chars: GetStringUTFCharsFn = std::mem::transmute(self.slot(169));
            let release_chars: ReleaseStringUTFCharsFn = std::mem::transmute(self.slot(170));
            let ptr = get_chars(self, jstr, ptr::null_mut());
            if ptr.is_null() {
                return String::new();
            }
            let out = CStr::from_ptr(ptr).to_string_lossy().into_owned();
            release_chars(self, jstr, ptr);
            out
        }
    }

    /// Allocates a Java `String` from UTF-8 text (stripping any embedded NUL bytes safely).
    pub fn new_string(self, value: &str) -> JString {
        if self.0.is_null() {
            return ptr::null_mut();
        }
        let sanitized = if value.as_bytes().contains(&0) {
            value.replace('\0', "")
        } else {
            value.to_string()
        };
        let Ok(cstr) = CString::new(sanitized) else {
            return ptr::null_mut();
        };
        unsafe {
            let new_str: NewStringUTFn = std::mem::transmute(self.slot(167));
            new_str(self, cstr.as_ptr())
        }
    }

    /// Allocates a Java `float[]` populated with `data`.
    pub fn new_float_array(self, data: &[f32]) -> JFloatArray {
        if self.0.is_null() {
            return ptr::null_mut();
        }
        unsafe {
            let new_arr: NewFloatArrayFn = std::mem::transmute(self.slot(181));
            let set_region: SetFloatArrayRegionFn = std::mem::transmute(self.slot(213));
            let arr = new_arr(self, data.len() as JSize);
            if arr.is_null() {
                return ptr::null_mut();
            }
            set_region(self, arr, 0, data.len() as JSize, data.as_ptr());
            arr
        }
    }
}
