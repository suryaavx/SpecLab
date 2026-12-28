# Security Policy — SpecLab

**Current Supported Release:** `v2.2.1` (Build `54`, `com.speclab.app`)

| Version | Supported |
| :--- | :---: |
| `2.2.x` | ✅ |
| `< 2.2.0` | ❌ |

---

## 1. Security Architecture & Trust Model

SpecLab is engineered as an **offline-first, zero-telemetry** Android diagnostics suite:

- **Zero Third-Party Trackers:** No advertising SDKs, crash-reporting clouds, analytics beacons, or account/login servers are compiled into the APK.
- **No Automatic Backups (`allowBackup="false"`):** Local preferences, benchmark logs, and Linux Terminal workspace state are excluded from automatic cloud and ADB backups.
- **APK Signing Verification:** Official releases are signed with Android APK Signature Scheme **v1 + v2 + v3**:
  - **Signer DN:** `CN=DeviceLens, OU=Mobile, O=DeviceLens, L=Chennai, ST=TN, C=IN`
  - **SHA-256 Digest:** `4fbc65a5ad1892e63584f4161edfcc918c0a0a820a10cfb92cec413138d10f21`
- **Scoped Content Providers:** `ReportContentProvider` (`com.speclab.app.reports`) and `ApkFileProvider` (`com.speclab.app.apkprovider`) both run with `exported="false"`, temporary URI grants, null-context guards, and canonical-path boundary checks to prevent path traversal—never exposing raw `file://` URIs.
- **On-Device Cryptography:** Crypto & Vault operations (AES-256-GCM, SHA-256/SHA-512, password entropy, certificate inspection) execute strictly on-device via Android Keystore / StrongBox APIs.
- **Secretless CI Builds:** GitHub Actions uses least-privilege permissions (`contents: read` for builds, `contents: write` only for tagged releases), contains zero hardcoded keystore passwords, and passes signing credentials via `env:` rather than CLI arguments.

---

## 2. Transparent Network Usage

Core hardware diagnostics, ~60 MB of offline databases, calibration tracks, 4K charts, 2K PBR textures, and the bundled Alpine Linux rootfs work **100% offline**. Network access (`android.permission.INTERNET`) is used only for:

| Feature | Trigger | Endpoint / Destination |
| :--- | :--- | :--- |
| **GitHub Auto-Updater** | App launch (optional) & manual *Check Updates* | `https://api.github.com/repos/suryaavx/SpecLab/releases` and GitHub release asset CDNs |
| **Speed Test** | User taps *Start* | User-initiated HTTPS throughput & latency endpoints |
| **HTTPS & TLS Cert Lab** | User enters a URL and taps *Inspect* | Only the host explicitly entered by the user |
| **LAN / Port / WoL Tools** | User taps *Scan* or *Send Magic Packet* | Local subnet (`RFC 1918`) only |

### Auto-Updater Integrity Safeguards
- Enforces **HTTPS-only** connections and **host validation** (`github.com`, `*.github.com`, `*.githubusercontent.com`) on both the initial download URL and every HTTP redirect (up to 6 hops).
- Validates URLs opened externally (`safeOpenUrl`) to allow only `https://` links.
- Protects ZIP extraction (`*-APK.zip`) with **canonical-path containment** (anti Zip Slip) and a **250 MB size ceiling** (anti zip bomb) for both downloads and extracted APKs.
- Verifies ZIP/APK magic header (`PK\x03\x04`) and minimum payload size (`> 1 MB`) before launching Android's package installer.
- Android OS enforces cryptographic signature matching (`4fbc65a5...`) before allowing any in-place upgrade over an existing installation.

---

## 3. Root, Linux Terminal & Hardware Stress Boundaries

- **Root Lab & APK Manager** invoke `su` only when the user explicitly taps a root action. SpecLab never executes background root commands.
- **Linux Terminal** runs unprivileged inside the app's sandbox using bundled `arm64-v8a` BusyBox `1.37.0`, Alpine Linux `3.21.3` minirootfs, and `apk.static`. It does not grant root privileges unless you explicitly run privileged commands on a rooted device.
- **Thermal / CPU / GPU Stress Tests** and **USB-C OTG Raw Flasher** require explicit user confirmation and show live telemetry so runs can be stopped immediately.

---

## 4. Reporting a Vulnerability

If you discover a security vulnerability (e.g., `ContentProvider` exposure, updater bypass, Zip Slip, command injection in shell wrappers, or cryptographic flaw):

1. **Do not** open a public GitHub issue containing exploit details.
2. Submit a private report via **[GitHub Security Advisories](https://github.com/suryaavx/SpecLab/security/advisories/new)**.
3. Include the SpecLab version (`Settings → About`), Android version/device model, minimal reproduction steps, and expected impact.

We aim to acknowledge reports within **72 hours** and release a verified patch as soon as possible.
