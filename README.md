<p align="center">
  <img src="docs/images/hero-banner.jpg" alt="SpecLab — Android Hardware Diagnostics & Engineering Studio" width="100%">
</p>

<h1 align="center">SpecLab</h1>

<p align="center">
  <strong>Privacy-first, offline hardware diagnostics, benchmarking, RF analysis &amp; Linux terminal studio for Android.</strong>
</p>

<p align="center">
  <a href="https://github.com/suryaavx/SpecLab/releases"><img src="https://img.shields.io/badge/Version-v2.2.1%20(Build%2054)-0D9488?style=flat-square" alt="Version v2.2.1 Build 54"></a>
  <img src="https://img.shields.io/badge/Android-5.0%2B%20(API%2021%E2%80%9334)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 5.0+">
  <img src="https://img.shields.io/badge/Java%20%2B%20Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Java + Kotlin">
  <img src="https://img.shields.io/badge/Modules-45-38BDF8?style=flat-square" alt="45 Modules">
  <img src="https://img.shields.io/badge/Languages-18%20(incl.%20RTL)-6366F1?style=flat-square" alt="18 Languages">
  <img src="https://img.shields.io/badge/Tracking-Zero%20SDKs-10B981?style=flat-square" alt="Zero Tracking">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License"></a>
</p>

<p align="center">
  <a href="#screenshots">Screenshots</a> •
  <a href="#highlights">Highlights</a> •
  <a href="#45-diagnostic-modules">Modules</a> •
  <a href="#offline-databases--calibration-assets">Offline Assets</a> •
  <a href="#installation">Install</a> •
  <a href="#building-from-source">Build</a> •
  <a href="#documentation">Docs</a>
</p>

---

**SpecLab** (`com.speclab.app`) is an all-in-one Android hardware inspection, stress-testing, network/RF diagnostics, calibration, and developer studio. Everything runs locally on your device with **no ads, no analytics, and no account required**—complete with bundled offline hardware registries, 4K optical/OLED charts, lossless audio reference tracks, and a built-in **Alpine Linux + BusyBox terminal**.

| Spec | Value |
| :--- | :--- |
| **Package ID** | `com.speclab.app` |
| **Latest Release** | `v2.2.1` (Build `54`) |
| **Compatibility** | Android 5.0 Lollipop+ (`minSdk 21`, `targetSdk 34`) |
| **Tech Stack** | Pure Java (`14` files) + Kotlin (`49` files) — zero heavy third-party frameworks |
| **Diagnostic Suite** | **45** built-in modules (44 tool cards + featured Linux Terminal) |
| **Localization** | **18** languages including Arabic (automatic RTL layout) |
| **Telemetry & Ads** | **0** ad SDKs, **0** analytics trackers, 100% on-device diagnostics |
| **Codebase License** | [MIT License](LICENSE) |

---

<p align="center">
  <img src="docs/images/capabilities-grid.jpg" alt="SpecLab Capabilities — Linux Terminal, Silicon Inspection, RF & Network Analysis, 3D GPU & Calibration" width="100%">
</p>

## Highlights

- **Deep Hardware Telemetry** — Live CPU clock, RAM, battery, thermal zones, GPU, storage, camera/lens array, media/DRM (`Widevine`), USB OTG, Bluetooth, and full sensor inspection with exportable JSON/TXT reports.
- **Built-in Linux Terminal** — Edge-to-edge Termux-style emulator powered by bundled `arm64-v8a` BusyBox `1.37.0`, Alpine Linux `3.21.3` minirootfs, and `apk.static`—with multi-session drawer, 8 color schemes, 2-row extra keys, tab completion, persistent history, search, wake lock, and transcript export.
- **Studio Calibration & 3D GPU Bench** — OpenGL ES 3D GPU benchmark with 2K PBR textures, 10 lossless PCM calibration `.wav` tracks, and 6 true 4K optical & OLED test charts.
- **RF, Cellular & Network Lab** — Thread-safe Speed Test with live throughput graph & ping/jitter/loss history, Wi-Fi/5G tower inspection, LAN host/TCP port scanner, Wake-on-LAN, GNSS skyplot, BLE radar, TLS cert inspection, and 4G/5G NR band atlas.
- **Used-Phone Buyer Mode & Health Score** — Guided PASS/FAIL hardware integrity inspection, dead-pixel/burn-in/touch-Hz checks, speaker/mic/haptic/biometric tests, and charging curve logging.
- **Home-Screen Widgets & Shortcuts** — Quick Lab Dock widget, live Battery & Thermal pill widget, Quick Settings tile, floating performance HUD overlay, and long-press app shortcuts.
- **Smart Auto-Updater** — Optional GitHub Releases checker with cached offline fallback, styled Markdown release notes, direct `.apk` and auto-extracting `*-APK.zip` downloads, integrity checks, and seamless Android 8+ install resume.

---

## Screenshots

<table align="center">
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/Screenshot_2026-12-10-14-24-46-638_com.speclab.app.jpg" alt="SpecLab Live Telemetry Overview" width="210">
      <br><sub><b>Live Telemetry</b><br>CPU, RAM, battery &amp; live graph</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/Screenshot_2026-12-10-14-24-55-277_com.speclab.app.jpg" alt="SpecLab Display & Hardware Tests" width="210">
      <br><sub><b>Diagnostics &amp; Tests</b><br>Display, touch Hz, audio &amp; haptics</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/Screenshot_2026-12-10-14-24-56-969_com.speclab.app.jpg" alt="SpecLab Health Score & Buyer Mode" width="210">
      <br><sub><b>Health &amp; Buyer Mode</b><br>Wear tracker, CSV logger &amp; verdict</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/Screenshot_2026-12-10-14-24-58-808_com.speclab.app.jpg" alt="SpecLab Appearance & Theme Settings" width="210">
      <br><sub><b>Appearance &amp; Icons</b><br>4 themes, accents &amp; icon switcher</sub>
    </td>
  </tr>
</table>

---

## Themes, Accents & Switchable Launcher Icons

Customize SpecLab live from **Settings → Appearance & Themes** without reinstalling:

- **4 Themes:** **Obsidian** (`#0B0E13`), **AMOLED** (`#000000`), **Light** (`#F6F4EF`), and **Midnight** (`#0F172A`)
- **Theme-Aware Dialogs:** Consistent Material light/dark styling across all dialogs (`UiKit.dialogBuilder`)
- **3 Switchable Launcher Icons** (via Android activity aliases):

<table align="center">
  <tr>
    <td align="center" width="160">
      <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="Neon Launcher Icon" width="76">
      <br><sub><b>Neon</b> (Default)</sub>
    </td>
    <td align="center" width="160">
      <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_minimal.png" alt="Minimal Launcher Icon" width="76">
      <br><sub><b>Minimal</b></sub>
    </td>
    <td align="center" width="160">
      <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_classic.png" alt="Classic Launcher Icon" width="76">
      <br><sub><b>Classic</b></sub>
    </td>
  </tr>
</table>

---

## 4K Display & Optical Calibration Charts

Preview of the bundled ultra-high-resolution calibration targets shipped directly inside the APK for offline OLED, color accuracy, and lens sharpness checks (shown here as lightweight previews; originals in [`app/src/main/assets/calibration/`](app/src/main/assets/calibration/)):

<table align="center">
  <tr>
    <td align="center" width="33%">
      <img src="docs/images/preview_colorchecker.png" alt="4K ColorChecker 24-Patch Chart" width="260">
      <br><sub><b>ColorChecker 24</b><br><code>chart_4k_colorchecker.png</code></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/preview_sfr_resolution.png" alt="4K SFR Resolution Star Chart" width="260">
      <br><sub><b>SFR Resolution Star</b><br><code>chart_4k_sfr_resolution.png</code></sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/images/preview_color_gamut.png" alt="4K OLED Color Gamut Ramp" width="260">
      <br><sub><b>OLED Color Gamut</b><br><code>oled_4k_color_gamut.png</code></sub>
    </td>
  </tr>
</table>

---

## 45 Diagnostic Modules

Every tool includes a bespoke vector icon (`ToolIconsKt.kt`) and an in-app engineering guide (`ToolGuidesKt.kt`).

<details open>
<summary><b>Featured &amp; Core Engineering</b></summary>

| Module | What It Does |
| :--- | :--- |
| **Linux Terminal** | Termux-style emulator with BusyBox `1.37.0`, Alpine `3.21.3` rootfs, `apk.static`, multi-session drawer, 8 themes, extra keys, tab completion, history &amp; wake lock |
| **3D GPU Benchmark** | OpenGL ES benchmark with 2K PBR silicon albedo/normal textures |
| **Chip &amp; ISA Decoder** | 64-chip SoC database, ARMv9 ISA features &amp; CPU mitigations |
| **Cache &amp; RAM Latency** | L1 / L2 / L3 / DRAM pointer-chase latency measurement (ns) |
| **Benchmark Suite** | CPU, crypto &amp; RAM benchmarks |
| **Bench History &amp; Card** | Run diffs, shareable PNG spec card &amp; CSV export |
| **Thermal Stress** | CPU throttling &amp; live thermal map |
| **Kernel &amp; Thermal Zones** | All thermal zones &amp; `/proc/meminfo` inspection |
| **Studio Calibration** | Lossless calibration WAV tracks &amp; 4K OLED patterns |
| **Screen &amp; OLED Lab** | Touch Hz, FPS &amp; OLED burn-in/uniformity checks |
| **4K Optical &amp; OLED Charts** | ISO-12233/SFR, ColorChecker &amp; 10-bit HDR banding charts |
| **Hi-Res 48 kHz DAC Lab** | 6 lossless 48 kHz reference WAVs &amp; DAC capabilities |
| **Audio Lab** | dB meter, water-eject sweep &amp; tone generator |
| **Floating Perf HUD** | Live FPS, temperature &amp; wattage overlay pill |
| **Charge &amp; Health Log** | Charging curve &amp; mAh wear tracking |

</details>

<details>
<summary><b>Hardware, Storage, USB &amp; Sensors</b></summary>

| Module | What It Does |
| :--- | :--- |
| **Display &amp; Cam** | Live FPS, camera lenses &amp; color picker (HEX/RGB/HSV) |
| **Media &amp; DRM** | Widevine L1/L3, video/audio codecs &amp; Bluetooth codecs |
| **Motion Lab** | Seismometer, G-force &amp; barometer telemetry |
| **USB &amp; Gamepad** | OTG flash, Fastboot, sticks &amp; cable diagnostics |
| **Storage &amp; Hash** | UFS read/write speed, hashes &amp; mount points |
| **NFC Tools** | Read, write, clone &amp; permanent lock tags |
| **Smart &amp; Buyer** | Health score &amp; guided used-phone buyer inspection |
| **Field Tools** | Metal detector, spirit level, camera loupe &amp; QR tools |
| **GPS Speed &amp; Pin** | Speedometer, 0–100 timing &amp; coordinate pinning |

</details>

<details>
<summary><b>Network, RF &amp; Wireless</b></summary>

| Module | What It Does |
| :--- | :--- |
| **Speed Test** | Thread-safe Mbps throughput test, live curve, ping/jitter/loss, ISP &amp; history |
| **RF &amp; Signal** | Wi-Fi, 5G tower, LAN &amp; GNSS skyplot |
| **LAN &amp; Port Scanner** | `/24` subnet host discovery &amp; TCP port scanning |
| **Bluetooth &amp; BLE Radar** | BLE 5.x PHY, Coded PHY &amp; paired devices |
| **Net &amp; WoL** | Wake-on-LAN, SSL &amp; CIDR calculator |
| **HTTPS &amp; TLS Cert Lab** | TLS cipher suite, certificate expiry &amp; TTFB inspection |
| **5G/4G RF Band Atlas** | `n1`–`n261`, `B1`–`B41` &amp; MCC/MNC reference tables |
| **RF &amp; Electronics Calc** | Ohm's law, dBm, mW &amp; FSPL path loss calculators |

</details>

<details>
<summary><b>System, Root, Security &amp; Offline Databases</b></summary>

| Module | What It Does |
| :--- | :--- |
| **Root Lab** | SU check, modules, kernel, ADB, APK manager &amp; tweaks |
| **Pro System** | Private DNS, ADB helpers &amp; `/proc` browser |
| **Dev &amp; RF Kit** | Hidden system menus, logcat &amp; RF shortcuts |
| **Power Tools** | APK extractor &amp; USB-OTG helpers |
| **Performance** | Game FPS, cache info &amp; pinning tools |
| **Privacy Audit** | Security patch status &amp; permission audit |
| **Crypto &amp; Vault** | StrongBox, AES-GCM, password entropy &amp; certs |
| **APK &amp; Binary Hex Lab** | SHA-256, magic bytes &amp; paginated hex dump |
| **Hardware DB (65K)** | Offline 40K+ MAC OUI, 25K+ USB IDs &amp; SoC catalog |
| **PCI, BT &amp; IANA DB** | PCI-SIG vendors, IANA ports &amp; Bluetooth SIG IDs |
| **Offline DB** | SoC lookup, ARFCN calculator &amp; hash tools |
| **QR &amp; Light Lab** | Offline QR generator, lux meter &amp; Morse code |
| **Utilities &amp; Dev** | Ruler, SOS strobe, report export &amp; logs |

</details>

---

## Offline Databases & Calibration Assets

SpecLab bundles **~60 MB** of offline reference data, calibration media, 3D PBR textures, and native Linux tools inside the APK so diagnostics work completely offline:

| Asset Group | Path | Size | Contents |
| :--- | :--- | :---: | :--- |
| **Offline Databases** | `app/src/main/assets/databases/` | `4.8 MB` | `40,680` MAC OUI entries, `25,708` USB ID lines, `43,939` PCI-SIG lines, `15,594` IANA port rows, `64` SoCs, `28` RF band entries, `48` BT SIG IDs, `44` MCC/MNC rows |
| **Calibration Suite** | `app/src/main/assets/calibration/` | `41 MB` | 10 lossless PCM `.wav` tracks (THD, IMD, pink noise, sweeps, binaural, sub-bass, transients) + 6 true 4K optical/OLED `.png` charts |
| **3D GPU Textures** | `app/src/main/assets/gpu_bench/` | `5.6 MB` | 2K PBR silicon albedo &amp; normal maps (`pbr_silicon_albedo_2k.png`, `pbr_silicon_normal_2k.png`) |
| **Alpine Linux RootFS** | `app/src/main/assets/linux/` | `3.7 MB` | `alpine-minirootfs-aarch64.tar.gz` |
| **ARM64 Native Tools** | `app/src/main/jniLibs/arm64-v8a/` | `5.3 MB` | `libbusybox.so` (`1.1 MB`) &amp; `libapk.so` (`4.3 MB`) |

---

## 18 Supported Languages

Switch languages instantly in **Settings → Language & Region** using the theme-aware searchable picker (Arabic switches the entire UI to RTL automatically):

| | | | | | |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `en` English | `ta` தமிழ் | `hi` हिन्दी | `te` తెలుగు | `kn` ಕನ್ನಡ | `ml` മലയാളം |
| `bn` বাংলা | `mr` मराठी | `es` Español | `fr` Français | `de` Deutsch | `pt` Português |
| `it` Italiano | `ru` Русский | `ja` 日本語 | `ko` 한국어 | `zh` 中文 | `ar` العربية *(RTL)* |

---

## What's New in v2.2.1 (Build 54)

- **Speed Test Thread-Safety &amp; Performance:** `@Volatile` shared metrics, `curveLock` synchronization around throughput buffers, `safeNum()` guards against NaN/infinite values, and cached IP/network/history data to keep 300 ms UI ticks smooth.
- **Minimal Edge-to-Edge Linux Terminal:** Pure black canvas, compact single-line header bar, seamless inline shell prompt, 2-row Termux extra keys bar, slide-out session drawer, theme picker, search, wake lock (`WAKE_LOCK`), tab completion, persistent history, and Termux/SpecLab builtins.
- **Auto-Updater Polish:** Styled Markdown release notes (up to 4,000 chars), safe URL launching, `AtomicBoolean` cancellation, lifecycle guards (`UiKit.isActivityAlive`), and proper connection cleanup.
- **Theme-Aware Dialogs &amp; Stability:** Migrated `AlertDialog.Builder` calls across 14+ files to `UiKit.dialogBuilder`, replaced hardcoded version labels with `UiKit.appVersionName` / `appVersionShort`, wrapped overlay service launch in `try/catch`, and removed unsafe `!!` assertions.

See the full release history in [docs/CHANGELOG.md](docs/CHANGELOG.md).

---

## Installation

Download the latest APK from [**GitHub Releases**](https://github.com/suryaavx/SpecLab/releases):

1. Download `SpecLab-v2.2.1.apk`, or extract it from `SpecLab-v2.2.1-APK.zip`.
2. On Android, enable **Install unknown apps** for your browser or file manager.
3. Open the APK to install or upgrade in place (preserves your saved settings and history).

Verify the release signature with `apksigner`:

```bash
apksigner verify --print-certs SpecLab-v2.2.1.apk
```

Official release certificate SHA-256:

```text
4fbc65a5ad1892e63584f4161edfcc918c0a0a820a10cfb92cec413138d10f21
```

---

## Permissions

Runtime permissions are requested **on demand** only when you open a tool that requires them—never upfront during onboarding.

| Permission Group | Purpose |
| :--- | :--- |
| Location, Wi-Fi, Bluetooth | RF scans, Wi-Fi channels, BLE discovery, GPS &amp; LAN tools |
| Phone state | Mobile signal, SIM slot, carrier &amp; radio info |
| Camera, Microphone | Camera/lens inspection, loupe, dB meter &amp; QR/light lab |
| NFC | NFC tag read, write, clone &amp; lock operations |
| Activity recognition | Motion, step &amp; seismometer tools |
| Wake lock | Optional keep-awake toggle in the Linux Terminal |
| Notifications, Overlay | Alerts &amp; optional floating performance HUD |
| Installed apps | App inspection &amp; APK manager/extractor |
| Internet / Network state | Manual speed tests, TLS checks &amp; optional GitHub update checks |
| Install packages | Optional in-app APK update installation |

---

## Building from Source

No Gradle daemon required—SpecLab builds cleanly with standard Android SDK tools via [`scripts/build.sh`](scripts/build.sh).

### Prerequisites

- **JDK 17**
- **Kotlin `1.9.25`** compiler (`kotlinc` + `kotlin-stdlib.jar`)
- **Android SDK Platform 34** &amp; **Build Tools 34** (`aapt2`, `d8`, `zipalign`, `apksigner`)
- **Python 3**

### CLI Build

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
export KOTLIN_HOME=/path/to/kotlinc
chmod +x scripts/build.sh
./scripts/build.sh
```

The script compiles resources, links offline assets, compiles Kotlin + Java sources, converts bytecode to DEX with `d8`, bundles `arm64-v8a` native libs, zipaligns, and outputs `SpecLab-v2.2.1.apk` in the repository root (signed with `devicelens_release.jks` if present, otherwise unsigned aligned).

### GitHub Actions CI

Every push to `main` and version tag (`v*`) runs [`.github/workflows/build.yml`](.github/workflows/build.yml), uploading the `SpecLab-v2.2.1-APK` artifact and automatically attaching the APK to GitHub Releases on tag pushes.

---

## Project Structure

```text
SpecLab/
├── app/src/main/
│   ├── assets/
│   │   ├── calibration/          # 10 lossless WAV tracks + 6 4K PNG test charts
│   │   ├── databases/            # MAC OUI, USB, PCI-SIG, IANA, BT, RF, MCC/MNC, SoC JSON
│   │   ├── gpu_bench/            # 2K PBR silicon albedo & normal maps
│   │   └── linux/                # Alpine Linux 3.21.3 ARM64 minirootfs
│   ├── jniLibs/arm64-v8a/        # libbusybox.so & libapk.so
│   ├── java/com/speclab/app/     # 14 Java core files (UI, collectors, widgets, tile, services)
│   ├── kotlin/com/speclab/app/   # 49 Kotlin modules (tools, labs, terminal, updater, l10n)
│   ├── res/                      # Icons (Neon/Minimal/Classic), widget layouts, shortcuts
│   └── AndroidManifest.xml
├── docs/
│   ├── images/                   # README banners & lightweight chart previews
│   ├── screenshots/              # Real device screenshots
│   ├── CHANGELOG.md
│   ├── PRIVACY.md
│   └── SECURITY.md
├── scripts/build.sh              # Standalone no-Gradle APK build script
├── .github/
│   ├── ISSUE_TEMPLATE/           # Bug report & feature request templates
│   └── workflows/build.yml       # Automated APK build & release workflow
├── LICENSE
└── README.md
```

---

## Documentation

- [Changelog](docs/CHANGELOG.md) — release history and Build `54` changes
- [Privacy Policy](docs/PRIVACY.md) — zero-tracking, on-device data guarantees
- [Security Policy](docs/SECURITY.md) — vulnerability reporting, hardening, and APK verification
- [Contributing](CONTRIBUTING.md) — local setup, PR guidelines, and translations
- [Code of Conduct](CODE_OF_CONDUCT.md) — community standards
- [MIT License](LICENSE) — open-source licensing terms

---

<p align="center">
  <sub>Built by <a href="https://github.com/suryaavx">suryaavx</a> • Made for Android power users, hardware engineers &amp; tinkerers.</sub>
</p>
