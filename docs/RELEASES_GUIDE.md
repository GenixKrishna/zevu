# ZEVU Release Automation Guide

ZEVU ships with two automated GitHub Actions workflows inside `.github/workflows/`:

1. **`ci-dev-build.yml`** — Runs on every push/PR to `main`. Compiles the Rust core (`arm64-v8a`, `armeabi-v7a`, `x86_64`), runs Rust unit tests, Android unit tests, Android lint, builds a testing APK, generates `SHA256SUMS.txt`, and uploads it as a downloadable **workflow artifact**.
2. **`release.yml`** — Triggers automatically whenever a version tag like `v1.1.0` is pushed. Builds `ZEVU.apk`, verifies metadata, 16 KB alignment, and signature, generates `SHA256SUMS.txt`, and publishes a **GitHub Release** with both files attached.

## Configuring Production Release Signing Secrets

To produce officially release-signed APKs in GitHub Actions (**never** commit `.jks` or passwords):

1. Base64-encode your keystore locally:
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("zevu-release.jks")) | Set-Clipboard
   ```
2. Open your GitHub repository → **Settings → Secrets and variables → Actions → New repository secret**, and add:
   - `ANDROID_KEYSTORE_BASE64` — Base64 contents of `zevu-release.jks`
   - `ANDROID_STORE_PASSWORD` — Keystore password
   - `ANDROID_KEY_ALIAS` — Key alias (e.g. `zevu`)
   - `ANDROID_KEY_PASSWORD` — Key password

If those secrets are absent, the workflow clearly labels the release notes as a testing build signed with the fallback debug keystore instead of claiming production signing.

## Triggering a New Release

```powershell
git tag v1.1.0
git push origin v1.1.0
```

Download the published `ZEVU.apk` and `SHA256SUMS.txt` from the repository's **Releases** page.
