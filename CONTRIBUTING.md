# Contributing to ZEVU

Thank you for your interest in contributing to **ZEVU — Dynamic Island for Android** (Made by Krishna).

## Workflow

1. Fork the repository and create a feature branch from `main`.
2. Make focused, well-structured changes following existing Kotlin/Compose and Rust conventions.
3. Never commit keystores (`*.jks`, `keystore.properties`), `local.properties`, or personal data.
4. Ensure Rust compiles cleanly for Android ABIs (`.\rust-core\build-android.ps1`) and Android unit tests pass (`.\gradlew.bat testDebugUnitTest`).
5. Open a pull request against `main` describing your changes and test environment.

## Privacy Principles

ZEVU is 100% offline and local-first. Contributions must **not** add `INTERNET` permission, analytics/tracking SDKs, or unnecessary access to contacts, SMS, call logs, or location.
