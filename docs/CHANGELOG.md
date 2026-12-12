# Changelog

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
