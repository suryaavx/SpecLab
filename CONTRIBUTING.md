# Contributing to SpecLab

Thank you for helping improve **SpecLab**! Whether you're fixing a bug, adding a new diagnostic tool, improving translations across our 18 languages, or refining docs, contributions are welcome.

## Ways to Contribute

- **Bug Reports:** Open an issue using the [Bug Report template](.github/ISSUE_TEMPLATE/bug_report.yml). Include your SpecLab version (`Settings → About`), Android version, device model, and reproduction steps.
- **Feature Requests:** Suggest new hardware diagnostics, offline database updates, or UI improvements via the [Feature Request template](.github/ISSUE_TEMPLATE/feature_request.yml).
- **Translations:** Help improve existing translations in [`AppStringsKt.kt`](app/src/main/kotlin/com/speclab/app/kt/AppStringsKt.kt) and [`OnboardingLangKt.kt`](app/src/main/kotlin/com/speclab/app/kt/OnboardingLangKt.kt) (keep every key used by `AppStringsKt.tr(...)` intact).
- **Code & Fixes:** Fork the repository, create a focused branch, test your build, and open a pull request.

## Local Setup & Build

SpecLab builds with zero Gradle overhead via [`scripts/build.sh`](scripts/build.sh):

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
export KOTLIN_HOME=/path/to/kotlinc
chmod +x scripts/build.sh
./scripts/build.sh
```

Required tools:
- JDK 17
- Kotlin `1.9.25` (`kotlinc` + `kotlin-stdlib.jar`)
- Android SDK Platform 34 & Build Tools 34
- Python 3

## Guidelines

1. **Privacy & Offline-First:** Do not introduce ad SDKs, analytics trackers, or unnecessary background network calls.
2. **Security:** Use HTTPS-only connections, validate file paths canonically in providers/extractors, and never commit keystores, passwords, or secrets.
3. **Theme & RTL Compatibility:** Use `UiKit.dialogBuilder(activity)` instead of raw `AlertDialog.Builder`, respect all 4 themes (`Obsidian`, `AMOLED`, `Light`, `Midnight`), and ensure layouts behave properly in Arabic RTL.
4. **Focused PRs:** Keep pull requests scoped to a single fix or feature and verify `./scripts/build.sh` completes cleanly.

## Security Issues

Please **do not** open public issues for security vulnerabilities. Report them privately via **[GitHub Security Advisories](https://github.com/suryaavx/SpecLab/security/advisories/new)** as described in [docs/SECURITY.md](docs/SECURITY.md).
