# Privacy Policy — SpecLab

**Effective Date:** December 2026 · **Applies to:** SpecLab `v2.0.0.0` (`com.speclab.app`)

SpecLab is built on a **local-first, zero-collection** principle. We do not operate user accounts, cloud databases, advertising networks, or behavioral analytics.

---

## 1. Data Collection & Storage

- **No Personal Data Collected**: SpecLab does not collect, transmit, sell, or share personal information, device identifiers, location history, or diagnostic logs with the developer or any third party.
- **Local Preferences Only**: Theme, accent color, language, selected legal region, and cached update metadata are stored exclusively in Android `SharedPreferences` on your device.
- **User-Controlled Exports**: PDF, TXT, JSON diagnostic reports, QR codes, and extracted APKs are written locally and shared only when you explicitly invoke the Android Share sheet.

---

## 2. Optional Permissions & Purpose Notice

All runtime permissions are strictly **opt-in** and can be denied or revoked at any time in Android Settings:

| Permission | Used By | Purpose |
|---|---|---|
| `ACCESS_FINE_LOCATION` | RF & Signal, GPS Speedometer, Wi-Fi Analyzer | Read nearby Wi-Fi BSSIDs/channels, 5G/LTE cell towers, and GNSS satellite skyplot |
| `BLUETOOTH_SCAN` (Android 12+) | Bluetooth & BLE Radar | Scan nearby BLE peripherals and RSSI signal levels |
| `NEARBY_WIFI_DEVICES` (Android 13+) | Wi-Fi 6/7 Analyzer | Discover nearby Wi-Fi access points without coarse location |
| `READ_PHONE_STATE` | Cellular & Dual-SIM Radio | Inspect 5G NSA/SA status, LTE bands, and carrier radio telemetry |
| `CAMERA` | Display & Camera2 Inspector, Loupe, Morse Flash | Query Camera2 sensor capabilities, live viewfinder loupe, and rear LED torch |
| `RECORD_AUDIO` | Audio Lab | Measure ambient dB SPL and real-time FFT spectrum locally in memory |
| `ACTIVITY_RECOGNITION` (Android 10+) | Motion Lab | Read hardware step counter sensor |
| `POST_NOTIFICATIONS` (Android 13+) | Live Monitor & Charge Alarm | Show persistent telemetry notification or battery charge limit alert |
| `REQUEST_INSTALL_PACKAGES` | GitHub Auto-Updater | Hand off a user-approved SpecLab release APK to Android's package installer |

---

## 3. Regional Privacy Rights

SpecLab's onboarding wizard lets you select your country/region and review the applicable framework:

- **European Union, EEA & UK (GDPR / UK GDPR)**: No personal data is transferred outside your device. You may exercise erasure or restriction at any time by revoking permissions, clearing app data, or uninstalling SpecLab.
- **India (DPDP Act)**: Every hardware permission is opt-in with clear purpose notice; zero personal data is shared with any Data Fiduciary or Data Processor.
- **United States (CCPA / CPRA)**: SpecLab does not sell, share, or monetize personal information or precise geolocation.
- **Brazil (LGPD), Canada (PIPEDA), Australia (Privacy Act), Japan (APPI) & Global**: All telemetry, cryptographic vault operations, and offline hardware databases execute strictly on-device.

---

## 4. Network Requests Disclosure

When your device is online, SpecLab contacts `api.github.com/repos/suryaavx/SpecLab/releases` to check whether a newer APK release is available. Other network calls (Speed Test, HTTPS/TLS Certificate Inspector, LAN/WoL) execute **only** when you manually trigger those tools.
