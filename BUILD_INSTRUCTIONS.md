# ZEVU Build Instructions

## Prerequisites

- **JDK 17** (`JAVA_HOME` configured)
- **Android SDK** with Platform 35, Build-Tools 35.0.0, and **NDK 27.0.12077973**
- **Rust stable** (`rustup`) with Android targets:
  ```powershell
  rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
  ```

## 1. Run Rust Core Unit Tests

```powershell
cd rust-core
cargo test --lib
```

## 2. Compile Native Rust `.so` Libraries

The build script compiles `libzevu_core.so` for `arm64-v8a`, `armeabi-v7a`, and `x86_64` with **16 KB ELF page-size alignment** (`-Wl,-z,max-page-size=16384`) for Android 15/16 compatibility:

```powershell
.\rust-core\build-android.ps1
```

Outputs are copied into `app/src/main/jniLibs/<abi>/libzevu_core.so`.

## 3. Run Android Unit Tests & Build APK

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease
```

The generated APK is written to:
`app\build\outputs\apk\release\app-release.apk`

## 4. Release Signing (Optional Custom Keystore)

To sign with your own production keystore instead of the generated ZEVU keystore, create `keystore.properties` in the project root:

```properties
storeFile=zevu-release.jks
storePassword=YOUR_PASSWORD
keyAlias=zevu
keyPassword=YOUR_KEY_PASSWORD
```

## 5. Install on Device via ADB

```powershell
adb install -r ZEVU.apk
adb shell am start -n com.krishna.zevu/.ui.MainActivity
```
