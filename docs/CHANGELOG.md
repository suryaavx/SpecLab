# Changelog — SpecLab

All notable changes to **SpecLab** (`com.speclab.app`) are documented here.

---

## `v2.2.1` (Build 54) — Speed Test Thread-Safety, Minimal Terminal UI & Copy Fixes

- **Speed Test Stability & Performance (`SpeedTestKt.kt`)**: Added `@Volatile` shared metrics, `curveLock` synchronization around graph buffers, `safeNum()` guards against NaN/infinite values, cached static IP/network/history data to prevent 300ms UI-thread stalls, and `UiKit.isActivityAlive` checks.
- **Minimal Terminal UI (`LinuxTerminalActivity.kt`)**: Refined to a pure edge-to-edge black canvas with a compact single-line header bar, seamless inline shell prompt, 2-row Termux extra keys bar, and slide-out drawer for sessions and options.
- **HUD Error Handling (`FloatingHudService.kt`)**: Wrapped `startService` in `try/catch` with a toast fallback when the overlay service cannot be started.
- **Copy & Label Cleanup**: Polished headings and labels across `MainActivity.java`, `OverlayService.java`, `CameraFpsLabKt.kt`, `CryptoVaultLabKt.kt`, `InfoTabsProKt.kt`, `MegaToolsV3Kt.kt`, `QrLightLabKt.kt`, `ScreenOledLabKt.kt`, and `StudioCalibrationKt.kt`.
- **Preserved During Import**: Kept the 12 Auto-Updater localization keys in `AppStringsKt.kt`, `All (45)` fallback filter label in `ToolsController.java`, and all bundled binary/media assets.

---

## `v2.2.1` (Build 53) — Terminal Overhaul, Markdown Release Notes & Theme-Aware Dialogs

- **Linux Terminal Overhaul (`LinuxTerminalActivity.kt`)**: Added slide-out navigation drawer with session management and renaming, theme picker, quick commands sheet, symbol strip, search bar with highlighting, optional wake lock (`WAKE_LOCK` permission), transcript copy/share/save, persistent command history, tab completion, Termux-style API builtins, SpecLab builtins, and expanded ANSI/SGR rendering.
- **Auto-Updater Polish (`AutoUpdaterKt.kt`)**: Added styled Markdown rendering for GitHub release notes (headings, bullets, bold, inline code) up to 4,000 chars, `safeOpenUrl`, `AtomicBoolean` cancellation, `UiKit.isActivityAlive` guards, `HttpURLConnection.disconnect()` cleanup in `finally` blocks, and transparent dialog window backgrounds.
- **Theme-Aware Dialogs & Dynamic Versioning (`UiKit.java`, `MainActivity.java`, `HardwareCollector.java`, `TestsController.java`, Kotlin modules)**:
  - Added `UiKit.dialogBuilder`, `UiKit.isActivityAlive`, `UiKit.appVersionName`, and `UiKit.appVersionShort`.
  - Migrated `AlertDialog.Builder` usages across 14+ Java/Kotlin files to `UiKit.dialogBuilder` for consistent light/dark dialog theming.
  - Replaced hardcoded version strings in `MainActivity`, `HardwareCollector`, `BenchHistoryKt`, and `AutoUpdaterKt` with dynamic package version helpers.
  - Fixed unsafe `!!` assertions in `InfoTabsProKt`, `PrivacySecurityV4Kt`, and `RfSignalLabKt`, and guarded `Integer.parseInt` in `MainActivity`.
- **Preserved During Import**: Kept the 12 Auto-Updater localization keys in `AppStringsKt.kt` and `All (45)` fallback filter label in `ToolsController.java`.

---

## `v2.2.0.0` (Build 50) — 18 Languages, Streamlined Onboarding & Live-Tick Polish

- **18-Language Localization (`OnboardingLangKt.kt`, `AppStringsKt.kt`)**: Expanded interface localization from 8 to 18 languages (added Telugu, Kannada, Malayalam, Bengali, Marathi, Portuguese, Italian, Russian, Korean, and Chinese) with theme-aware searchable language and country pickers.
- **Streamlined Onboarding (`OnboardingLangKt.kt`)**: Replaced the multi-step wizard with a single Country/Region and Terms screen; runtime permissions are now requested on demand by individual tools.
- **Navigation, Live-Tick & Motion Polish (`MainActivity.java`, `UiKit.java`, `MotionKitKt.kt`, `SpecLabDockWidgetProvider.java`)**:
  - Handled `open_tab` (`1`, `2`, `battery`, `terminal`) in `onNewIntent` for reliable widget and shortcut deep links.
  - Added `UiKit.isLiveTick` to suppress entrance animations during live telemetry refreshes.
  - Refreshed both home-screen widgets on `onPause()`, removed duplicate Smooth Animations toggle, and passed `EXTRA_MODE = "pixels"` explicitly from the dock widget.
- **Linux Terminal Hardening (`LinuxTerminalActivity.kt`)**: Enabled `fitsSystemWindows`, guarded against duplicate shell launches, closed `stdin` on restart, and filtered invalid/reserved shell names when generating BusyBox wrapper functions.
- **Fixes Applied During Import**: Restored 12 missing Auto-Updater localization keys in `AppStringsKt.kt`, updated `HardwareCollector.java` report header to `v2.2.0.0`, and aligned `ToolsController.java` fallback filter label to `All (45)`.

---

## `v2.0.0.0` (Build 43) — Studio Redesign, 44 Modules & Auto-Updater

### Welcome Screen & Settings Polish (Build 43)
- **Welcome Wizard Overhaul (`OnboardingLangKt.kt`)**:
  - Updated Step 0 highlights to reflect all **44 Built-in Studio Modules**, 53.7 MB offline databases & studio calibration assets, 8 languages + Arabic RTL, and GitHub Release auto-updates.
  - Fixed Welcome dialog theme and status-bar icon contrast in both **Studio Light** and **Dark/AMOLED/Midnight** modes.
  - Upgraded footer controls to high-contrast capsule action buttons (`Get Started →`, `Continue →`, `Agree →`, `Finish ✓`) with proper dark-mode text contrast.
  - Preserved accepted Terms state when re-opening *Welcome & Terms* from Settings.
  - Applied live RTL/LTR layout direction immediately when switching to or from Arabic in Step 1 and Settings.
- **Settings UI Fixes (`MainActivity.java`, `OnboardingLangKt.kt`)**:
  - Fixed doubled country label in Legal Region (`🇮🇳 India • DPDP Act` instead of `🇮🇳 India (India (DPDP Act))`).
  - Fixed truncated button label (`Welcome & Terms` instead of `Welcome / Terms /...`).
  - Aligned Appearance theme previews (`Obsidian`, `Studio Light`) and default Accent swatch (`Teal` `#0D9488`) with the Studio palette.

### Core `v2.0.0.0` Release Features
- **Complete Studio UI Redesign**: Warm *Studio Paper* (`#F6F4EF`) light theme and *Obsidian Studio* (`#0B0E13`) dark theme, Emerald-Teal & Warm Coral default accents, `22dp` Studio cards with dot-accent headers, capsule buttons, and a centered docked bottom navigation bar.
- **44 Built-In Modules + 44 Unique Bespoke Vector Icons (`ToolIconsKt.kt`)**:
  - Added **Pro Tools** (Chip & ISA Decoder, Cache & RAM Latency, LAN & Port Scanner, Bluetooth & BLE Radar) and **Mega Studio Tools** (PCI/BT/IANA Registry DB, 5G/4G RF Band Atlas, Hi-Res 48 kHz DAC Lab, 4K Optical & OLED Charts, Electronics & RC Calc, APK & Binary Hex Lab with App Picker & Offset Pagination, Kernel & Thermal Zones, HTTPS & TLS Cert Lab).
  - Completed **44 in-app Tool Guides** (`ToolGuidesKt.kt`).
- **53.7 MB Offline Databases & Calibration Assets**:
  - 40,680 MAC OUI entries, 25K+ USB IDs, 1.7 MB PCI-SIG IDs, 1.16 MB IANA ports, 64-chip SoC catalog, Bluetooth SIG Company IDs, 4G/5G NR RF bands, and MCC/MNC tables.
  - 10 lossless 48 kHz PCM `.wav` reference tracks, 6 true 4K optical/OLED `.png` charts, and 2K PBR textures for 3D GPU Bench.
- **Completed Root APK Manager (`RootLabKt.kt`)**: Installed App Picker, one-tap APK extraction + Share, Freeze/Unfreeze/Force-Stop, Clear Data, Split APK backup, and ADB command copy.
- **Proactive GitHub Auto-Updater (`AutoUpdaterKt.kt`)**: Automatic launch check with offline cache fallback, `/releases` fallback if `/latest` 404s, direct `.apk` and auto-extracting `*-APK.zip` support, APK magic/size verification, live MB/s progress, auto-resume install after Android 8+ permission, localized Update Reminder popup, and persistent top Update Banner.
- **Full 8-Language Localization & RTL**: English, Tamil, Hindi, Spanish, French, German, Japanese, and Arabic (RTL).
