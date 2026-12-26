# SpecLab

**Offline hardware diagnostics and engineering studio for Android**

![Android](https://img.shields.io/badge/Android-5.0%2B-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Java%20%2B%20Kotlin-7F52FF)
![License](https://img.shields.io/badge/License-MIT-blue)
![Version](https://img.shields.io/badge/Version-v2.2.0.0-0D9488)

SpecLab is a privacy-focused Android suite for hardware inspection, device benchmarking, network and RF analysis, storage checks, and developer utilities. It runs locally, uses no ad or analytics SDKs, and includes offline engineering reference data and calibration assets.

- **Package:** `com.speclab.app`
- **Version:** `2.2.0.0`
- **Build:** `50`
- **Minimum Android:** 5.0 (API 21)
- **Target Android:** API 34
- **Architecture:** Java and Kotlin

## Screenshots

<p align="center">
  <img src="docs/screenshots/Screenshot_2026-12-10-14-24-46-638_com.speclab.app.jpg" alt="SpecLab overview" width="220">
  <img src="docs/screenshots/Screenshot_2026-12-10-14-24-55-277_com.speclab.app.jpg" alt="SpecLab display and hardware diagnostics" width="220">
</p>
<p align="center">
  <img src="docs/screenshots/Screenshot_2026-12-10-14-24-56-969_com.speclab.app.jpg" alt="SpecLab health and diagnostics" width="220">
  <img src="docs/screenshots/Screenshot_2026-12-10-14-24-58-808_com.speclab.app.jpg" alt="SpecLab appearance settings" width="220">
</p>

## What's in v2.2.0.0

### Studio experience

- Warm **Studio Paper** and dark **Obsidian Studio** themes, with AMOLED and Midnight options
- Emerald-teal and warm-coral accents
- 22 dp cards, capsule actions, docked navigation, and alternate launcher icons
- Eighteen interface languages, including Arabic with automatic RTL layout
- Tool modules with unique icons and in-app guides
- Linux Terminal with an Alpine Linux ARM64 root filesystem and bundled BusyBox/APK tools
- Quick Lab Dock and Battery & Thermal home-screen widgets

### Hardware and diagnostics

- CPU, RAM, GPU, battery, thermal, storage, camera, media, and sensor inspection
- 3D GPU benchmark, frame pacing, thermal stress, and benchmark history
- OLED/display charts, audio calibration, NFC, USB OTG, gamepad, and motion tools
- Screen, touch, microphone, speaker, flashlight, vibration, and biometric tests
- Additional motion, battery, thermal, and benchmark tools

### Network and RF

- Speed test, Wi-Fi and cellular RF analysis, GNSS skyplot, and GPS tools
- LAN discovery, TCP port scanning, Wake-on-LAN, DNS, TLS certificate, and Bluetooth LE tools
- 4G/5G band, MCC/MNC, IANA port, and hardware registry lookups

### Offline references

The app packages offline reference and calibration assets, plus an Alpine Linux ARM64 root filesystem:

- MAC OUI, USB vendor/product, PCI-SIG, IANA port, Bluetooth SIG, and MCC/MNC databases
- A 64-chip SoC catalog
- 10 lossless 48 kHz PCM calibration tracks
- Six optical and OLED test charts
- 2K PBR textures for the 3D GPU benchmark

### Privacy and updates

- All diagnostics and reports run locally
- No ad or analytics SDK
- Optional GitHub release checks with cached fallback
- APK and ZIP release support with integrity and signature checks
- Installation resumes after Android 8+ install permissions are granted

## Module groups

| Category | Modules |
| --- | --- |
| **Hardware & silicon** | Chip/ISA, cache/RAM, 3D GPU, OLED, optical charts, camera, media/DRM, audio/DAC, motion, thermal, storage, USB OTG, NFC, and electronics tools |
| **Network & RF** | Speed test, Wi-Fi/cellular/GNSS, band atlas, LAN scanner, Bluetooth/BLE, Wake-on-LAN, TLS, and GPS tools |
| **System & developer** | Root/APK manager, system properties, ADB, logcat, kernel/thermal zones, power controls, privacy audit, and floating performance HUD |
| **Offline utilities** | Hardware registries, crypto/StrongBox, QR/light, field tools, health/buyer mode, and general developer utilities |

## Installation

Download the latest release from [GitHub Releases](https://github.com/suryaavx/SpecLab/releases).

1. Download `SpecLab-v2.2.0.0.apk`, or extract the APK from `SpecLab-v2.2.0.0-APK.zip`.
2. On Android, enable **Install unknown apps** for the app used to open the APK.
3. Open the APK and complete installation.

To verify the release APK:

```bash
apksigner verify --print-certs SpecLab-v2.2.0.0.apk
```

Release certificate SHA-256:

```text
4fbc65a5ad1892e63584f4161edfcc918c0a0a820a10cfb92cec413138d10f21
```

## Permissions

Permissions are requested only for features that need them. Granting a permission does not enable background collection or cloud uploads.

| Permission group | Used for |
| --- | --- |
| Location, Wi-Fi, Bluetooth | RF scans, Wi-Fi channels, BLE discovery, GPS, and network tools |
| Phone state | Mobile signal, SIM, network, and radio details |
| Camera, microphone | Camera/lens inspection, loupe, audio level, and QR/light tools |
| NFC | NFC tag inspection and record operations |
| Activity recognition | Motion and step tools |
| Notifications, overlay | Monitoring, alerts, and the optional floating HUD |
| Installed apps | App and APK inspection |
| Internet/network state | Manual network tests and release updates |
| Install packages | Optional in-app APK installation |

## Building from source

### Requirements

- Android SDK Platform 34
- Android Build Tools 34
- JDK 17
- Kotlin 1.9.25
- Python 3

Set the SDK and Kotlin locations, then run the standalone build script:

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
export KOTLIN_HOME=/path/to/kotlinc
chmod +x scripts/build.sh
./scripts/build.sh
```

The script creates `SpecLab-v2.2.0.0.apk` in the repository root. If no signing keystore is present, it produces an unsigned aligned APK.

To build through GitHub Actions, see [`.github/workflows/build.yml`](.github/workflows/build.yml). The standalone script is [`scripts/build.sh`](scripts/build.sh).

## Project layout

```text
SpecLab/
├── app/src/main/
│   ├── assets/                 # Offline databases and calibration assets
│   ├── jniLibs/arm64-v8a/      # Bundled ARM64 terminal utilities
│   ├── java/com/speclab/app/   # Java UI, collection, and core components
│   ├── kotlin/com/speclab/app/ # Kotlin diagnostics and tool modules
│   └── AndroidManifest.xml
├── docs/
│   ├── screenshots/            # README screenshots
│   ├── CHANGELOG.md
│   ├── PRIVACY.md
│   └── SECURITY.md
├── scripts/build.sh
├── .github/workflows/build.yml
└── README.md
```

## Documentation

- [Changelog](docs/CHANGELOG.md)
- [Privacy policy](docs/PRIVACY.md)
- [Security policy](docs/SECURITY.md)
- [License](LICENSE)
