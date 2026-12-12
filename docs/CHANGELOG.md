# Changelog

## [1.6.1.0] (Build 33)
### Fixed & Improved
- **Zero-Lag Apps & Sensors Tabs**: Moved full package scanning off the main UI thread onto a background worker with an in-memory cache (`Refresh Package Cache` button included), added a 30-app first page with 35-app increments, debounced live search (160ms), and removed heavy touch-bounce layer animations from scrollable list rows so tapping and scrolling Apps and Sensors stays responsive.
- **Even More Detailed Interactive Graphs**: Upgraded `TelemetryGraphView` with dual-series `Min / Avg / Peak / Δ Trend` telemetry headers, sample count badges (`pts`), crisp plot frame, amber peak-marker diamonds on curves, and an **interactive touch-to-inspect crosshair** so touching or dragging on any graph shows exact values for both series at that point in time.

## [1.6.0.0] (Build 32)
### Added
- **Apps Analyzer Pro (`Info → Apps`)**: Added live search (by app name or package), filter pills (`User`, `System`, `All`, `20+ Perm`, `Sideload`), sort modes (`A–Z`, `APK Size`, `Perms`, `Updated`), KPI summary (User/System counts, Total User APK size, High-Perm & Sideloaded counts), per-app APK size/SDK/installer metadata, and a tap-to-inspect **Full App Inspector** showing version code, UID, install/update timestamps, APK path, split APKs, granted vs. denied permissions, plus **Launch App**, **App Info**, and **Copy Package/Spec** actions.
- **Sensors Matrix Pro (`Info → Sensors`)**: Added category filters (`All`, `Motion`, `Position`, `Env`, `Wake-Up`), KPI summary (Total, Wake-Up, Peak Hz, Combined mA), detailed hardware specs (vendor, version, power mA, max range, resolution, FIFO events, min delay µs, reporting mode), and a tap-to-open **Live Real-Time Sensor Monitor** with live X/Y/Z values and a live telemetry graph.
- **Detailed Camera2, Network, Display & USB/Audio Info Tabs**: Added pixel pitch (µm), ISO & shutter ranges, OIS/RAW/Multi-Cam capability badges, link capacity (Mbps), active DNS/Private DNS/MTU, cellular SIM stack, Linux network interfaces, HDR luminance & all hardware display modes, and live USB OTG + `AudioDeviceInfo` hardware endpoints.

## [1.5.0.0] (Build 31)
### Added
- **Detailed Telemetry & Benchmark Graphs Everywhere**: Upgraded `TelemetryGraphView` with zero-allocation 120 Hz rendering, dashed vertical time-grid lines, explicit X-axis time labels (`-60s / -30s / Now` or elapsed `0.0s` to `totalSec`), Y-axis units (`°C`, `%`, `Mbps`, `MB/s`), live **Min / Avg / Peak** stats strip, dashed **Average** reference line, glowing endpoint dots, live value callout badges, and smooth left-to-right reveal animation.
- **Animated Benchmark Breakdown & Exact Timings (`BenchBarChartView`)**: Added GPU-animated horizontal bar charts with exact per-stage execution times (in seconds) across the **Offline Benchmark Suite** (with live 220ms CPU/thermal telemetry curve) and **UFS / Flash Storage Benchmark** (live Read vs. Write MB/s curve + exact write/read/4K timings).
- **Upgraded CPU Throttling Stress Graph & Speed Test Graph**: Added real Mbps scaling, elapsed time axes, Min/Avg/Peak headers, dashed average lines, and right-hand temperature scales.
- **Directional Zero-Lag Animations**: Added GPU-layered directional tab transitions (`animateTabSlide`) across bottom tabs and Info sub-tabs, plus sub-tab pill pop feedback — all respecting the **Smooth Animations** toggle.

## v1.4.1.0 (Build 30)
- Replaced `? Guide` with a cleaner tinted **`Guide`** pill button and added **Copy Guide** + **App Perms** quick actions inside every tool guide.
- Rebuilt app-wide animations for zero lag: GPU hardware layers (`.withLayer()`), capped entrance stagger to the top 6 visible items, `postInvalidateOnAnimation()` + detach cleanup in `RadialGaugeView`, and a **Smooth Animations** (Reduced Motion) toggle in Settings.

## v1.4.0.0 (Build 29)
- Added **Bootable USB OS Flasher** directly inside **USB & Gamepad**: raw SCSI Bulk-Only Transport (`WRITE(10)` + `READ CAPACITY(10)` + `SYNCHRONIZE CACHE`) writer for Linux hybrid `.iso` and raw `.img` files over USB-C OTG with SHA-256 verification, live MB/s progress bar, cancel control, and erase confirmation.
- Added **OTG Fastboot Flasher (Phone-to-Phone)** inside **USB & Gamepad**: queries Fastboot bootloader variables (`product`, `current-slot`, `unlocked`, `max-download-size`), flashes `.img` partitions (`boot`, `init_boot`, `recovery`, `vbmeta`, etc.), and reboots connected Android targets over USB-C OTG.

## v1.3.0.0 (Build 28)
- Upgraded full-screen Welcome Screen with live device detection pill (model, Android version, core count), v1.3 badge, 4 accent-coded feature cards reflecting all 26 modules, and spring hero animation.
- Upgraded app-wide animations: smooth interpolated RadialGaugeView arc sweeps (zero-flicker live telemetry), tactile press-bounce on all Tool Hub tiles and buttons, and staggered scale+fade card entrances tuned for 120 Hz.

## v1.2.1.0 (Build 27)
- Fixed white status-bar/cutout gap in Screen & OLED Lab on Android 15/16 using true edge-to-edge immersive fullscreen (`LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`).
- Added 6 full-screen panel tests: Gray & Uniformity (1%–75%), RGB / Dead Pixel, Color Banding, Sharpness Grid, Pixel Refresher, and White Point Split.
- Added fullscreen brightness presets (`15%–100%`), long-press HUD toggle, and multi-touch finger counter.
- Reorganized repository into standard `app/src/main/`, `docs/`, `scripts/`, and `.github/` layout.

## v1.2.0.0 (Build 26)
- Added in-app `? Guide` modals for all 26 tool modules.
- Upgraded Speed Test with payload size presets, peak Mbps, loaded-latency Bufferbloat grade, DNS/TLS handshake timing, 1 GB transfer ETAs, IPv6 status, ASN, and 4-way DNS latency matrix.
- Added two new tool modules: **Screen & OLED Lab** and **Benchmark Suite**.
- Expanded All Specs with CPU cluster topology, L1–L3 caches, 4 KB/16 KB kernel page size, Battery cycles/power, Camera2 optics, and live thermal zones.

## v1.1.0.0 (Build 25)
- Expanded Root Lab with Magisk/KernelSU module listing, SELinux Enforcing/Permissive toggle, Soft Reboot/SystemUI/EDL power actions, RAM/TCP BBR/120 Hz/charging-pause tweaks, Wireless ADB, boot partition backup, and live `getprop` search.
- Added category filter pills to the Tools Hub and a manual GitHub Update Checker in Settings.

## v1.0.0.0 (Builds 1–24)
- Initial public release with Clean Light Mode default, full-screen 4-step Welcome/Language/All-Countries/Terms/Permissions setup, accurate SoC thermal & CPU telemetry, auto-scaled live graphs, and 24 diagnostic modules.
