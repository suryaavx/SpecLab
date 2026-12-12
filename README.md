# SpecLab

Lightweight offline Android app for checking hardware specs, live CPU/battery stats, and 26 built-in diagnostic tools.

## About the Project

SpecLab was built to give Android users, repair technicians, and buyers a single fast tool to inspect real hardware without ads, sign-ins, or bloated SDKs. Everything is written directly against the Android SDK in Java and Kotlin with zero third-party analytics or ad libraries, keeping the signed APK around 1 MB.

All readings, benchmarks, and exported reports run locally on your device.

## Screenshots

<p align="center">
  <img src="docs/screenshots/Screenshot_2026-12-10-14-24-46-638_com.speclab.app.jpg" alt="SpecLab overview with live CPU, RAM, battery, and system information" width="220">
  <img src="docs/screenshots/Screenshot_2026-12-10-14-24-55-277_com.speclab.app.jpg" alt="SpecLab display, touch, and hardware component diagnostics" width="220">
</p>
<p align="center">
  <img src="docs/screenshots/Screenshot_2026-12-10-14-24-56-969_com.speclab.app.jpg" alt="SpecLab device health score, buyer inspection, battery tracker, and sensor logger" width="220">
  <img src="docs/screenshots/Screenshot_2026-12-10-14-24-58-808_com.speclab.app.jpg" alt="SpecLab appearance settings with themes, accent colors, and launcher icon options" width="220">
</p>

## Download

Get the latest signed APK from the [Releases](https://github.com/suryaavx/SpecLab/releases) page.

- **Package ID:** `com.speclab.app`
- **Version:** `1.2.1.0` (`versionCode: 27`)
- **Minimum Android:** Android 5.0+ (API 21, target SDK 34)
- **Signer SHA-256:** `4fbc65a5ad1892e63584f4161edfcc918c0a0a820a10cfb92cec413138d10f21`

## What's Inside

- **Live Telemetry & Auto-Scaled Graphs:** Per-core CPU frequencies, expanded SoC thermal zones, RAM usage, battery temperature, and a live Watts + Temperature charging curve.
- **Deep Hardware Specs & Export:** CPU cluster topology, L1–L3 caches, 4 KB/16 KB kernel page size, GPU/Vulkan/OpenGL ES, Widevine DRM/codecs, Camera2 sensor optics (RAW/OIS/focal length), Battery cycle count & power draw, Dual-SIM 5G/LTE radio info, and exportable PDF/TXT/JSON reports.
- **Interactive Hardware Tests:** Dead-pixel check, multi-touch test, speakers, microphone, vibration, flashlight, sensors, and biometrics.
- **26 Built-in Tool Modules (with `? Guide` on every tool):**
  - *Core & Hardware:* **Screen & OLED Lab** (edge-to-edge 1%–75% gray uniformity, RGB/dead-pixel, color banding, sharpness grid, pixel refresher, white point split, live touch sampling Hz & multi-touch, Choreographer FPS meter), **Benchmark Suite** (offline CPU/Crypto/RAM benchmark with thermal delta), Motion Lab, Display & Cam, Media & DRM, USB & Gamepad, Storage & Hash, Thermal Stress, Audio Lab, NFC Tools.
  - *Network & RF:* **Upgraded Speed Test** (Quick/Standard/Heavy payloads, peak Mbps, loaded-latency Bufferbloat grade, DNS & TLS handshake timing, 1 GB transfer ETAs, IPv6 & 4-way DNS latency matrix), RF & Signal, Net & WoL, GPS Speed & Pin.
  - *Root & System:* **Root Lab** (Magisk/KernelSU/APatch & module inspector, SELinux Enforcing/Permissive toggle, Soft Reboot/SystemUI/Recovery/Fastboot/EDL power menu, CPU governor, RAM cache drop, TCP BBR, 120 Hz lock, charging pause, Wireless ADB, boot/init_boot partition backup, live `getprop` search, shell console, and app freezer), Dev & RF Kit, Pro System, Power Tools, Performance, Privacy Audit.
  - *Utilities:* Crypto & Vault, QR & Light Lab, Offline DB, Field Tools, Smart & Buyer Mode, Utilities & Dev.
- **First-Launch Setup & Languages:** Full-screen onboarding with 8 languages (English, தமிழ், हिन्दी, Español, Français, Deutsch, 日本語, العربية), searchable list of all countries with automatic regional privacy framework mapping, explicit Terms & Conditions, and opt-in App Permissions.
- **Appearance & Updates:** Clean Light mode by default, Dark/AMOLED themes, accent colors, text scaling, alternate launcher icons, and a manual **Check Updates** button in Settings.

## Permissions Explained

SpecLab works without granting every permission. Runtime permissions are strictly opt-in—you only need to allow the ones for the hardware tests you want to use:

| Permission | Why it's used | Required? |
| --- | --- | --- |
| **Location (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`)** | GPS speedometer/skyplot, Wi-Fi channel scanning, and 5G/LTE cell tower details (required by Android OS for radio scans) | Optional |
| **Nearby Wi-Fi (`NEARBY_WIFI_DEVICES`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`)** | Wi-Fi 6/7 channel analyzer and local network/Wake-on-LAN tools | Optional |
| **Bluetooth (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`)** | BLE device and beacon scanner | Optional |
| **Phone State (`READ_PHONE_STATE`)** | Dual-SIM 5G NSA/SA, LTE band, and live signal dBm readings | Optional |
| **Camera (`CAMERA`)** | Camera sensor/lens inspector, loupe, flashlight/Morse test, and QR scanner | Optional |
| **Microphone (`RECORD_AUDIO`)** | Live dB sound level meter and audio frequency spectrum | Optional |
| **Motion (`ACTIVITY_RECOGNITION`)** | Hardware step counter in Motion Lab | Optional |
| **Notifications (`POST_NOTIFICATIONS`)** | Live telemetry monitor and battery charge-limit alerts | Optional |
| **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)** | Optional floating FPS/CPU/temp overlay | Optional |
| **Installed Apps (`QUERY_ALL_PACKAGES`)** | Apps inspector and local Privacy Audit permission scanner | Standard |
| **Internet (`INTERNET`, `ACCESS_NETWORK_STATE`)** | Used only when you manually run Speed Test, DNS/Ping, Wake-on-LAN, or Check Updates | Standard |
| **NFC, Biometrics & Vibrate (`NFC`, `USE_BIOMETRIC`, `VIBRATE`)** | NFC tag reader/writer, fingerprint/biometric check, and haptic test | Standard |

## Privacy & Safety Notes

- **100% Local Processing:** No user accounts, no cloud sync, no ad SDKs, and no background data collection. See [docs/PRIVACY.md](docs/PRIVACY.md) for full regional disclosures (EU/EEA/UK GDPR, India DPDP Act, US CCPA/CPRA, and Rest of the World).
- **Stress & Root Tools:** Thermal/CPU stress tests generate heat and drain battery—stop if the phone gets warm. Optional Root/SU actions require confirmation and are used at your own discretion.

## Build from Source

SpecLab builds directly with the Android SDK and `kotlinc` (no Gradle wrapper needed).

**Requirements:** Android SDK 34, Android Build-Tools 34, JDK 17+, Kotlin 1.9+, and Python 3.

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
export KOTLIN_HOME=/path/to/kotlinc
./scripts/build.sh
```

## Project Structure

```text
SpecLab/
├── .github/
│   ├── ISSUE_TEMPLATE/         # Bug report & feature request forms
│   └── workflows/build.yml     # GitHub Actions CI build
├── app/src/main/
│   ├── AndroidManifest.xml     # App components, permissions, widgets & tiles
│   ├── java/com/speclab/app/   # Java core UI, collectors, tests & tool hub
│   ├── kotlin/com/speclab/app/kt/ # 34 Kotlin diagnostic & utility modules
│   └── res/                    # Layouts, adaptive icons, styles & XML configs
├── docs/
│   ├── CHANGELOG.md            # Version history
│   ├── PRIVACY.md              # Regional privacy disclosures
│   ├── SECURITY.md             # Vulnerability reporting & APK SHA-256
│   └── screenshots/            # README screenshots
├── scripts/
│   └── build.sh                # Standalone SDK + kotlinc build script
├── LICENSE                     # MIT License
└── README.md
```

## License

Licensed under the [MIT License](LICENSE).
