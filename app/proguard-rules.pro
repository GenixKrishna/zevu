# Keep Rust JNI bridge class and all native entrypoints
-keep class com.krishna.zevu.core.RustBridge { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep ZXing QR writer
-keep class com.google.zxing.** { *; }
