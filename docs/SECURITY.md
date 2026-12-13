# Security Policy — SpecLab

**Current Supported Release:** `v2.0.0.0` (Build 43, `com.speclab.app`)

---

## 1. Security Architecture & Trust Model

SpecLab is engineered as an **offline-first, zero-telemetry** Android diagnostics suite:

- **Zero Third-Party Trackers**: No advertising SDKs, crash-reporting clouds, analytics beacons, or account/login servers are compiled into the APK.
- **APK Signing Verification**: Official releases are signed with Android APK Signature Scheme **v1 + v2 + v3** using a persistent release keystore:
  - **Signer DN:** `CN=DeviceLens, OU=Mobile, O=DeviceLens, L=Chennai, ST=TN, C=IN`
  - **SHA-256 Digest:** `4fbc65a5ad1892e63584f4161edfcc918c0a0a820a10cfb92cec413138d10f21`
- **Scoped File Sharing (`ApkFileProvider`)**: APK extraction, report exports (PDF/TXT/JSON), and downloaded release updates are served strictly through a private `FileProvider` (`com.speclab.app.fileprovider`) with `exported="false"` and temporary URI grants—never `file://` URIs.
- **On-Device Cryptography**: The Crypto & StrongBox Vault performs AES-256-GCM encryption/decryption and SHA-256/SHA-512 hashing strictly on-device via Android Keystore / StrongBox APIs.

---

## 2. Transparent Network Usage

Core hardware diagnostics, all 53.7 MB of offline databases, 48 kHz WAV tracks, and 4K optical charts work **100% offline**. Network access (`android.permission.INTERNET`) is used only in these transparent cases:

| Feature | Trigger | Endpoint / Destination |
|---|---|---|
| **GitHub Auto-Updater** | App launch & manual *Check for Updates* | `https://api.github.com/repos/suryaavx/SpecLab/releases` and GitHub release asset CDN |
| **Speed Test Pro** | User taps *Start Speed Test* | User-initiated bandwidth/latency test endpoints |
| **HTTPS & TLS Cert Lab** | User enters a URL and taps *Inspect* | Only the host explicitly entered by the user |
| **LAN / Port / WoL Tools** | User taps *Scan* or *Send Magic Packet* | Local subnet (`RFC 1918`) only |

### Auto-Updater Integrity Safeguards
- Downloads strictly over **HTTPS** from official `suryaavx/SpecLab` GitHub Release assets (`.apk` or `*-APK.zip`).
- Validates ZIP/APK magic header (`PK\x03\x04`) and minimum payload size before invoking Android's system package installer (`ACTION_INSTALL_PACKAGE`).
- Android OS enforces cryptographic signature matching (`4fbc65a5...`) before allowing any in-place upgrade over an existing installation.

---

## 3. Root, ADB & Hardware Stress Boundaries

- **Root Lab & Root APK Manager** invoke `su` only when the user explicitly taps a root action (Freeze, Unfreeze, Force-Stop, Clear Data, Split Backup, Kernel Tweak). SpecLab never runs background root commands.
- **Thermal / CPU / GPU Stress Tests** and **USB-C OTG Raw Flasher** require explicit user confirmation and display live thermal/progress telemetry so users can abort immediately.

---

## 4. Reporting a Vulnerability

If you discover a security issue (e.g., unsafe `FileProvider` exposure, command injection in Root/ADB shell wrappers, updater validation bypass, or cryptographic flaw):

1. **Do not** open a public GitHub issue with exploit details.
2. Report privately via **[GitHub Security Advisories](https://github.com/suryaavx/SpecLab/security/advisories/new)** on `suryaavx/SpecLab`.
3. Include the SpecLab version (`Settings → About`), Android version/device model, reproduction steps, and potential impact.

We aim to acknowledge reports within **72 hours** and ship a verified fix in the next release build.
