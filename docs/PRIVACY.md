# Privacy Policy — SpecLab

**Effective Date:** December 2026 · **Applies to:** SpecLab `v2.2.1` (Build `54`, `com.speclab.app`)

SpecLab is built on a **local-first, zero-collection** principle. We do not operate user accounts, cloud databases, advertising networks, or behavioral analytics.

---

## 1. Data Collection & Storage

- **No Personal Data Collected:** SpecLab does not collect, transmit, sell, or share personal information, device identifiers, location history, or diagnostic logs with the developer or any third party.
- **On-Device Storage Only (`allowBackup="false"`):** Theme, accent color, language, selected country/region, benchmark history, terminal history, and cached update metadata are stored strictly on your device and excluded from automatic cloud/ADB backups.
- **User-Controlled Exports:** PDF, TXT, JSON reports, benchmark spec cards, terminal transcripts, QR codes, and extracted APKs are written locally and shared only when you explicitly invoke the Android Share sheet.

---

## 2. Optional On-Demand Permissions

SpecLab's streamlined onboarding asks only for your country/region and Terms acceptance. Runtime permissions are requested **strictly on demand** when you open a feature that needs them and can be revoked anytime in Android Settings:

| Permission | Used By | Purpose |
| :--- | :--- | :--- |
| `ACCESS_FINE_LOCATION` / `COARSE_LOCATION` | RF & Signal, GPS Speedometer, Wi-Fi Analyzer | Read nearby Wi-Fi BSSIDs/channels, 5G/LTE cell towers, and GNSS satellite skyplot |
| `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` | Bluetooth & BLE Radar | Scan nearby BLE peripherals, PHY capabilities, and RSSI levels |
| `NEARBY_WIFI_DEVICES` | Wi-Fi Analyzer | Discover nearby Wi-Fi access points on Android 13+ |
| `READ_PHONE_STATE` | Cellular & Dual-SIM Radio | Inspect 5G NSA/SA status, LTE bands, and carrier radio telemetry |
| `CAMERA` | Camera Inspector, Loupe, Torch | Query Camera2 sensor capabilities, live viewfinder loupe, and rear LED torch |
| `RECORD_AUDIO` | Audio Lab | Measure ambient dB SPL and real-time FFT spectrum locally in memory |
| `NFC` | NFC Tools | Read, write, clone, and lock NFC tags |
| `ACTIVITY_RECOGNITION` | Motion Lab | Read hardware step counter sensor on Android 10+ |
| `USE_BIOMETRIC` / `USE_FINGERPRINT` | Biometric Check | Test local biometric hardware availability |
| `WAKE_LOCK` | Linux Terminal | Optional user-toggled keep-awake mode during long terminal commands |
| `POST_NOTIFICATIONS` | Live Monitor & Charge Alarm | Persistent telemetry notification and battery charge target alerts |
| `SYSTEM_ALERT_WINDOW` | Floating Perf HUD | Optional user-enabled on-screen FPS/temp/watt overlay pill |
| `QUERY_ALL_PACKAGES` | Apps Inspector & Root APK Manager | List installed apps locally for inspection, signature checks, and APK backup |
| `REQUEST_INSTALL_PACKAGES` | GitHub Auto-Updater | Hand off a user-approved SpecLab release APK to Android's package installer |

---

## 3. Regional Privacy Rights

SpecLab lets you select your country/region in onboarding or **Settings → Language & Region**:

- **European Union, EEA & UK (GDPR / UK GDPR):** No personal data leaves your device. Clear data or uninstall at any time to erase all local state.
- **India (DPDP Act):** Every permission is opt-in with clear purpose notice; zero personal data is shared with any Data Fiduciary or Data Processor.
- **United States (CCPA / CPRA):** SpecLab does not sell, share, or monetize personal information or precise geolocation.
- **Brazil (LGPD), Canada (PIPEDA), Australia (Privacy Act), Japan (APPI) & Global:** All diagnostics, crypto vault operations, terminal sessions, and offline databases run strictly on-device.

---

## 4. Network Requests Disclosure

When online and auto-check is enabled (toggleable in **Settings**), SpecLab checks `https://api.github.com/repos/suryaavx/SpecLab/releases` for newer releases over HTTPS. All other network features (**Speed Test**, **HTTPS/TLS Cert Lab**, **LAN/Port Scanner**, **Wake-on-LAN**) execute **only** when you manually trigger them.
