param(
    [string]$NdkDir = "",
    [string]$OutJniLibs = "..\app\src\main\jniLibs",
    [string[]]$Targets = @("aarch64-linux-android", "armv7-linux-androideabi", "x86_64-linux-android")
)

$ErrorActionPreference = "Stop"

# Locate cargo & rustc
$cargo = if (Get-Command cargo -ErrorAction SilentlyContinue) { "cargo" } else { "$env:USERPROFILE\.cargo\bin\cargo.exe" }
if (-not (Test-Path $cargo) -and $cargo -ne "cargo") {
    throw "cargo not found. Install Rust from https://rustup.rs"
}

# Locate Android NDK
if ([string]::IsNullOrWhiteSpace($NdkDir)) {
    $sdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { "$env:LOCALAPPDATA\Android\Sdk" }
    $ndkParent = Join-Path $sdkRoot "ndk"
    if (Test-Path $ndkParent) {
        $latest = Get-ChildItem $ndkParent -Directory | Sort-Object Name -Descending | Select-Object -First 1
        if ($latest) { $NdkDir = $latest.FullName }
    }
}
if (-not (Test-Path $NdkDir)) {
    throw "Android NDK not found at '$NdkDir'. Install ndk/27.0.12077973 via Android SDK Manager or android sdk install."
}

$toolchainBin = Join-Path $NdkDir "toolchains\llvm\prebuilt\windows-x86_64\bin"
if (-not (Test-Path $toolchainBin)) {
    # Fallback for Linux/macOS prebuilt naming if run elsewhere
    $toolchainBin = (Get-ChildItem (Join-Path $NdkDir "toolchains\llvm\prebuilt") -Directory | Select-Object -First 1).FullName + "\bin"
}

$env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER = Join-Path $toolchainBin "aarch64-linux-android29-clang.cmd"
$env:CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER = Join-Path $toolchainBin "armv7a-linux-androideabi29-clang.cmd"
$env:CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER = Join-Path $toolchainBin "x86_64-linux-android29-clang.cmd"
$env:CC_aarch64_linux_android = $env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER
$env:CC_armv7_linux_androideabi = $env:CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER
$env:CC_x86_64_linux_android = $env:CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER
$env:CARGO_TARGET_AARCH64_LINUX_ANDROID_AR = Join-Path $toolchainBin "llvm-ar.exe"
$env:CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_AR = Join-Path $toolchainBin "llvm-ar.exe"
$env:CARGO_TARGET_X86_64_LINUX_ANDROID_AR = Join-Path $toolchainBin "llvm-ar.exe"

# 16KB ELF page-size alignment for Android 15/16 compatibility
$env:RUSTFLAGS = "-C link-arg=-Wl,-z,max-page-size=16384"

Push-Location $PSScriptRoot
try {
    foreach ($target in $Targets) {
        $abi = switch ($target) {
            "aarch64-linux-android" { "arm64-v8a" }
            "armv7-linux-androideabi" { "armeabi-v7a" }
            "x86_64-linux-android" { "x86_64" }
            default { throw "Unsupported target: $target" }
        }
        Write-Host "==> Building Rust core for $target ($abi)..." -ForegroundColor Cyan
        & $cargo build --release --target $target
        if ($LASTEXITCODE -ne 0) {
            throw "Cargo build failed for $target"
        }
        $srcSo = Join-Path $PSScriptRoot "target\$target\release\libzevu_core.so"
        $destDir = Join-Path $PSScriptRoot (Join-Path $OutJniLibs $abi)
        New-Item -ItemType Directory -Force -Path $destDir | Out-Null
        Copy-Item $srcSo (Join-Path $destDir "libzevu_core.so") -Force
        Write-Host "    Copied to $destDir\libzevu_core.so" -ForegroundColor Green
    }
} finally {
    Pop-Location
}
