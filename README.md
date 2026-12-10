# SpecLab

**A complete Android hardware information, diagnostics, monitoring, and testing suite**

![SpecLab](img/Screenshot_2026-12-10-14-24-46-638_com.speclab.app.jpg)

SpecLab is a dependency-light Android application for inspecting device specifications, monitoring live performance, testing hardware, running benchmarks, checking network conditions, inspecting NFC tags, and exporting reports. The app uses a modern programmatic UI built with Java and Kotlin and does not depend on an application framework or third-party UI library.

- **Package:** `com.speclab.app`
- **Version:** `1.0.0.0`
- **Min Android:** 5.0 (API 21)
- **Target Android:** 14 / 15+ (API 34)
- **Languages:** Java and Kotlin
- **Dependencies:** Android SDK and Kotlin standard library

---

## Screenshots

### Live overview

The overview combines live CPU, RAM, battery, temperature, storage, Android, and display telemetry with a health score and pinned battery history.

![SpecLab live overview](img/Screenshot_2026-12-10-14-24-46-638_com.speclab.app.jpg)

### Hardware diagnostics

The Tests tab provides display, touch, audio, vibration, camera, biometric, charging, sensor, connectivity, benchmark, stress, and battery-drain checks.

![SpecLab diagnostics](img/Screenshot_2026-12-10-14-24-55-277_com.speclab.app.jpg)

### Smart tools

Buyer inspection, battery wear tracking, sensor logging, spec sharing, health scoring, and SoC comparisons are available from the Smart tools section.

![SpecLab smart tools](img/Screenshot_2026-12-10-14-24-56-969_com.speclab.app.jpg)

### Appearance settings

SpecLab includes Neon Dark, AMOLED, Light, and Midnight themes, eight accent colors, text sizing, and three switchable launcher icons.

![SpecLab appearance settings](img/Screenshot_2026-12-10-14-24-58-808_com.speclab.app.jpg)

---

## Feature Overview

### Live device monitoring

- Real-time CPU frequency and percentage
- CPU temperature monitoring with battery-temperature fallback
- RAM usage and available memory
- Battery level and temperature
- Storage usage
- Display refresh rate
- Android and build information
- Live telemetry graphing
- Configurable refresh interval
- Optional live system overlay
- Quick Settings tile
- Home screen widget
- Thermal and notification alerts

### Complete specifications

The All Specs view groups detailed information into:

- CPU, SoC, ABI, clusters, and governor
- GPU renderer, vendor, OpenGL ES, Vulkan, and driver
- Thermal zones and CPU power state
- Operating system, security patch, bootloader, and partitions
- RAM, internal storage, and mount information
- Display size, resolution, density, refresh rate, HDR, and wide gamut
- Battery health and charging details
- USB and audio capabilities
- Sensors, cameras, network radios, codecs, and DRM
- Installed applications and package details
- Kernel and Project Treble partitions

### Diagnostics and tests

- Dead-pixel and color-cycle test
- Multi-touch and touch-sampling test
- Touch ghosting and latency diagnostics
- Burn-in and color accuracy test
- Brightness and PWM flicker check
- Speaker tone sweep
- Microphone level test
- Vibration motor test
- Flashlight toggle and flashlight patterns
- Fingerprint and face biometric availability
- Headphone and audio output checks
- Charging port and power-draw check
- Live accelerometer, gyroscope, compass, proximity, and light sensors
- Wi-Fi, Bluetooth, GPS, and NFC readiness
- CPU single-core, multi-core, GPU, RAM, and storage benchmarks
- CPU stress and thermal-throttling analysis
- Battery-drain monitoring
- Stereo audio balance and sweep
- Per-lens camera inspection
- Random 4K storage read/write test
- Wi-Fi ping and signal heatmap
- Bluetooth BLE RSSI scanner
- Refurbished/part-integrity hints

### Smart tools

- Health score based on temperature, storage, RAM, and battery status
- Guided used-phone buyer inspection
- Daily battery wear tracking
- Five-second accelerometer CSV logger
- Compact spec badge and text share payload
- Side-by-side SoC ranking and comparison
- Power-draw estimate and charge-time guidance
- Configurable battery charge alarms
- Boot history and system startup diagnostics
- Sensor toolbox, compass, level, lux, ruler, and unit conversion
- Hardware field notes

### Speed test

- Download and upload throughput
- Ping, jitter, and packet-loss estimates
- ISP and public-IP metadata
- Cloudflare and Google connectivity probes
- Streaming, gaming, and video-call quality grades
- Local speed-test history
- Copyable text report

### NFC tools

- NFC hardware and radio status
- Host Card Emulation detection
- NDEF tag inspection
- Text, URL, Wi-Fi, phone, and app payload writing
- Tag cloning
- Tag erase support
- Read-only tag locking
- MIFARE Classic and MIFARE Ultralight details
- Recent tag scan history
- NFC foreground dispatch handling

### Privacy and security

- Android security patch age
- Wi-Fi network safety check
- Permission risk audit
- Camera, microphone, and background-location watch
- Sideloaded and unknown-source app detection
- Safe/privacy mode
- Report and network privacy controls

### Performance and utilities

- Game-mode FPS, temperature, and throttling monitor
- Pinned battery graph for the overview
- Startup application view
- Storage and cache cleanup actions
- Honest RAM guide
- DNS lookup
- Ping and local network port scan
- Flashlight SOS/pattern controls
- Developer commands and alert configuration

### Appearance and personalization

- Neon Dark
- AMOLED Black
- Clean Light
- Midnight Slate
- Cyan, Emerald, Orange, Violet, Rose, Gold, Sky, and Lime accents
- Small, Normal, and Large text
- Compact UI mode
- Celsius/Fahrenheit switching
- Three launcher styles: Neon, Minimal, and Classic
- Auto-refresh and startup-tab preferences
- Keep-screen-on option

---

## Project Structure

```text
SpecLab/
├── AndroidManifest.xml
├── build.sh
├── README.md
├── img/
│   ├── Screenshot_2026-12-10-14-24-46-638_com.speclab.app.jpg
│   ├── Screenshot_2026-12-10-14-24-55-277_com.speclab.app.jpg
│   ├── Screenshot_2026-12-10-14-24-56-969_com.speclab.app.jpg
│   └── Screenshot_2026-12-10-14-24-58-808_com.speclab.app.jpg
├── res/
│   ├── layout/                         # Home-screen widget layout
│   ├── mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/
│   │   ├── ic_launcher.png
│   │   ├── ic_launcher_minimal.png
│   │   └── ic_launcher_classic.png
│   ├── values/                         # Strings, colors, and styles
│   ├── values-es/                      # Spanish resources
│   ├── values-hi/                      # Hindi resources
│   └── xml/                            # App shortcuts and widget metadata
└── src/com/speclab/app/
    ├── MainActivity.java               # App shell, tabs, telemetry, settings
    ├── HardwareCollector.java          # Hardware, system, network, export APIs
    ├── UiKit.java                      # Themes, cards, gauges, charts, widgets
    ├── TestsController.java            # Display and component test controllers
    ├── ToolsController.java            # Smart tools and tool sub-navigation
    ├── DisplayTestActivity.java       # Full-screen display tests
    ├── OverlayService.java             # Floating overlay and notification monitor
    ├── DeviceLensTileService.java      # Quick Settings tile
    ├── DeviceLensWidgetProvider.java   # Home screen widget
    ├── HealthSummaryReceiver.java      # Periodic health summary
    ├── ReportContentProvider.java      # Secure report sharing
    └── kt/
        ├── AdvancedHardwareKt.kt       # Thermal, codec, DRM, USB, audio
        ├── AdvancedTestsKt.kt          # Camera, storage, network tests
        ├── BatteryProKt.kt             # Battery power and longevity tools
        ├── DeepDeviceInfoKt.kt         # Complete specification views
        ├── DeveloperExtrasKt.kt        # Developer tools and alerts
        ├── DiagnosticsV4Kt.kt          # Touch, charging, BLE, boot diagnostics
        ├── NfcToolsKt.kt               # NFC read/write/clone/erase/lock
        ├── PerformanceV4Kt.kt          # Game, startup, and storage monitoring
        ├── PrivacySecurityV4Kt.kt      # Security and permission analysis
        ├── SmartToolsKt.kt             # Health, buyer, CSV, QR/spec tools
        ├── SpeedTestKt.kt              # Network throughput and quality test
        └── UtilitiesV4Kt.kt            # Sensors, ruler, network, converter tools
```

---

## Architecture

SpecLab uses an Activity + controller + Kotlin extension-module layout:

1. **`MainActivity`** owns the application shell, bottom navigation, top tabs, live refresh loop, preferences, permissions, and settings.
2. **Java controllers** separate tests and tools into `TestsController` and `ToolsController`.
3. **`HardwareCollector`** centralizes Android and Linux/proc/sys reads, export generation, and hardware metadata.
4. **`UiKit`** provides the visual language: theme colors, cards, buttons, gauges, gradients, badges, and telemetry graphs.
5. **Kotlin modules** provide specialized feature areas while remaining callable from Java.
6. **Android components** add native integration through services, receivers, a widget, a Quick Settings tile, activity aliases, and app shortcuts.

All views are constructed programmatically, so no XML layout inflation is used for the main application UI.

---

## Build Requirements

- Linux or macOS
- JDK 11 or JDK 17
- Android SDK Platform 34
- Android Build Tools `34.0.0` or compatible
- Kotlin compiler 1.9+
- An Android device or emulator running API 21+

### Build variables

The build script uses these environment variables:

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
export KOTLIN_HOME=/path/to/kotlinc
```

The default SDK and compiler locations are:

- `/tmp/android-sdk`
- `/tmp/kotlinc`

### Build

```bash
chmod +x build.sh
./build.sh
```

The unsigned APK is created at:

```text
build/SpecLab-unsigned.apk
```

The APK must be signed before installation:

```bash
apksigner sign \
  --ks your-keystore.jks \
  --out SpecLab.apk \
  build/SpecLab-unsigned.apk
```

Install on a connected device:

```bash
adb install -r SpecLab.apk
```

---

## Permissions

SpecLab requests permissions only for features that need device APIs. Many diagnostics remain available if optional hardware or a permission is absent.

| Permission / capability | Purpose |
|---|---|
| Internet, Wi-Fi, network state | Speed test and network diagnostics |
| Location | Wi-Fi/Bluetooth/network information |
| Bluetooth / nearby devices | Bluetooth and BLE checks |
| NFC | Tag read, write, clone, and erase tools |
| Camera | Camera/lens and flashlight checks |
| Microphone | Microphone level test |
| Biometrics/fingerprint | Biometric hardware check |
| Notification and foreground service | Alerts and monitoring services |
| Overlay permission | Floating live telemetry overlay |
| Package visibility | Installed-app and permission audits |

Runtime permissions are requested only when the corresponding feature is used.

---

## Privacy and Data

- Device measurements and preferences are stored locally on the device.
- Reports may contain device model, Android version, hardware values, battery status, network details, and app inventory.
- Export sharing is user-initiated through Android share or file-provider flows.
- Network tests contact configured public endpoints to measure connectivity.
- The app does not include a third-party analytics SDK.
- Sensitive output can be limited through the privacy-safe settings exposed in the app.

Review exported reports before sharing. Some Linux `sys`, SELinux, OEM, or manufacturer restrictions prevent raw CPU, thermal, battery, and sensor values from being exposed.

---

## Hardware Variability

SpecLab uses manufacturer-dependent Android APIs and Linux system files where no stable Android API exists. Therefore, some values may:

- Be unavailable on devices with restricted `/sys` access
- Differ from values shown by OEM diagnostics
- Require OEM-specific permissions or paths
- Be estimates rather than hardware-certified measurements
- Vary by Android version and device policy

Benchmarks and health scores are intended for comparative diagnostics and education, not as hardware certification.

---

## Quick Actions

- **App shortcuts:** Benchmarks, Display Test, and Buyer Mode
- **Home widget:** CPU, RAM, battery, and temperature snapshot
- **Quick Settings tile:** Open SpecLab monitor
- **Floating overlay:** Live CPU, FPS, frequency, and temperature
- **Export formats:** PDF, TXT, JSON, and shareable sensor CSV
