# SpecLab (v1.0.0.0) — Android Hardware Info, Diagnostics, NFC & Speed Test Suite

- **Package ID:** `com.speclab.app`
- **Language:** Java + Kotlin hybrid (zero external dependencies beyond Android SDK + `kotlin-stdlib`)
- **Min SDK:** Android 5.0 Lollipop (API 21)
- **Target SDK:** Android 14 / 15+ (API 34)

## Project Structure
- `AndroidManifest.xml` — Permissions, switchable launcher aliases, Quick Settings tile, widget, NFC singleTop dispatch, and FileProvider.
- `src/com/speclab/app/` — Core Java UI (`MainActivity.java`, `UiKit.java`, `HardwareCollector.java`, `TestsController.java`, `ToolsController.java`, `DisplayTestActivity.java`, `OverlayService.java`, widget/tile/receiver/provider).
- `src/com/speclab/app/kt/` — Kotlin modules (`DeepDeviceInfoKt.kt`, `SpeedTestKt.kt`, `NfcToolsKt.kt`, `BatteryProKt.kt`, `AdvancedHardwareKt.kt`, `AdvancedTestsKt.kt`, `SmartToolsKt.kt`, `DiagnosticsV4Kt.kt`, `PerformanceV4Kt.kt`, `PrivacySecurityV4Kt.kt`, `UtilitiesV4Kt.kt`, `DeveloperExtrasKt.kt`).
- `res/` — Vector-rendered Spec Gauge icons across `mdpi`–`xxxhdpi` (Neon, Minimal, Classic), layouts, strings, styles, and shortcuts.

## Building from Command Line
Run `./build.sh` with `ANDROID_SDK_ROOT` and `KOTLIN_HOME` set (requires Android SDK 34, build-tools 34, JDK 17, and Kotlin 1.9+).
