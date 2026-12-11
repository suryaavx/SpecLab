# SpecLab

SpecLab is an Android device information and diagnostics app. It brings hardware specifications, live system telemetry, device health checks, and practical hardware tests together in one interface.

## Screenshots

<p align="center">
  <img src="img/Screenshot_2026-12-10-14-24-46-638_com.speclab.app.jpg" alt="SpecLab overview with live CPU, RAM, battery, and system information" width="220">
  <img src="img/Screenshot_2026-12-10-14-24-55-277_com.speclab.app.jpg" alt="SpecLab display, touch, and hardware component diagnostics" width="220">
</p>
<p align="center">
  <img src="img/Screenshot_2026-12-10-14-24-56-969_com.speclab.app.jpg" alt="SpecLab device health score, buyer inspection, battery tracker, and sensor logger" width="220">
  <img src="img/Screenshot_2026-12-10-14-24-58-808_com.speclab.app.jpg" alt="SpecLab appearance settings with themes, accent colors, and launcher icon options" width="220">
</p>

## Features

- **Device information and live telemetry** — explore device specifications and monitor CPU, memory, battery, and thermal readings.
- **Diagnostics and hardware tests** — check display pixels, touch input, color and brightness, speakers, microphone, vibration, flashlight, biometrics, and other hardware.
- **Device health and buyer inspection** — review a phone health summary and run a guided inspection when checking a used device.
- **Smart tools** — track battery wear and record sensor samples for sharing and analysis.
- **Personalization** — choose a theme, accent color, text size, and app launcher icon.
- **More device utilities** — includes speed-test, NFC, performance, privacy, and developer tools.

## Project details

- **Package ID:** `com.speclab.app`
- **Version:** `1.0.0.0`
- **Platform:** Android 5.0+ (minimum SDK 21; target SDK 34)
- **Languages:** Java and Kotlin
- **Dependencies:** Android SDK and Kotlin standard library

## Build

Run `./build.sh` with `ANDROID_SDK_ROOT` and `KOTLIN_HOME` configured. The build requires Android SDK 34, Android build-tools 34, JDK 17, and Kotlin 1.9 or later.

## Project structure

- `AndroidManifest.xml` — app components, permissions, launcher aliases, Quick Settings tile, widget, NFC dispatch, and file sharing.
- `src/com/speclab/app/` — Java UI, hardware collection, diagnostics, tools, display test, overlay, widget, tile, and supporting components.
- `src/com/speclab/app/kt/` — Kotlin modules for device information, speed tests, NFC, battery, hardware, diagnostics, performance, privacy, utilities, and developer tools.
- `res/` — app resources, layouts, strings, styles, shortcuts, and launcher icons.
- `img/` — application screenshots used in this README.
