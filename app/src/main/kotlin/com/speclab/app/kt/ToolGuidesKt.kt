package com.speclab.app.kt

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.speclab.app.UiKit

object ToolGuidesKt {

    data class ToolGuide(
        val title: String,
        val purpose: String,
        val howToUse: String,
        val metrics: String,
        val notes: String
    )

    private val guides: List<ToolGuide> = listOf(
        ToolGuide(
            "Speed Test",
            "Measures real-world Download & Upload throughput, idle Ping/Jitter/Packet Loss, Loaded Latency (Bufferbloat), DNS & TLS handshake timing, and multi-DNS server latency.",
            "1. Pick a payload size (Quick 8 MB, Standard 20 MB, or Heavy 40 MB).\n2. Tap 'Start Detailed Speed Test' and keep the screen awake until all phases finish.\n3. Tap 'Copy Report' to share full metrics or review past runs in History.",
            "• Download/Upload: 25+ Mbps handles 4K streaming; 10+ Mbps upload keeps HD video calls smooth.\n• Ping & Jitter: <35 ms ping and <10 ms jitter is ideal for gaming.\n• Bufferbloat (+ms): <20 ms increase under load = Grade A+/A; >100 ms indicates router queuing lag.",
            "Requires active internet (Wi-Fi or 5G/LTE). Uses your chosen payload size (~8–40 MB) of data per run."
        ),
        ToolGuide(
            "NFC Tools",
            "Reads, inspects, writes NDEF text/URL records, clones payloads, and checks lock status on ISO-14443A/B, MIFARE, and NTAG NFC tags.",
            "1. Enable NFC in Android Settings.\n2. Open NFC Tools and hold a tag flat against the back of your phone (usually near the camera or center).\n3. Inspect UID/tech/NDEF data or enter text/URL and tap Write before tapping the tag again.",
            "• UID: Unique hardware serial of the tag.\n• NDEF Capacity: Total writable bytes (e.g., 144 B on NTAG213, 504 B on NTAG215).\n• Lock Status: Permanent lock makes a tag read-only forever—use with caution.",
            "Requires NFC hardware enabled. Encrypted transit/bank cards expose only public header info."
        ),
        ToolGuide(
            "RF & Signal Lab",
            "Monitors live 5G NR / 4G LTE cellular radio metrics, Wi-Fi 2.4/5/6 GHz channels & interference, local LAN sweep, and GNSS satellite skyplot.",
            "1. Grant Location, Nearby Wi-Fi, and Phone State permissions when prompted.\n2. Switch between Cellular, Wi-Fi Channel, LAN, and GNSS panels to inspect live RF readings.",
            "• Cellular RSRP: -70 to -85 dBm = Excellent; -85 to -100 dBm = Good; below -110 dBm = Weak.\n• Wi-Fi RSSI: -30 to -60 dBm = Strong; below -75 dBm = Poor.\n• GNSS SNR: 30+ dB-Hz indicates solid satellite lock.",
            "Android requires Location permission to read Wi-Fi BSSIDs and cell tower IDs. All scans stay local."
        ),
        ToolGuide(
            "Motion Lab",
            "Visualizes live accelerometer G-force, seismometer micro-vibrations, gyroscope rotation, magnetometer heading, barometer pressure/altitude, and hardware step counter.",
            "1. Place the phone flat on a stable surface for Seismometer or Level calibration.\n2. Walk or move the device to observe real-time G-force peaks and step counts.",
            "• Resting Gravity: ~9.81 m/s² (1.0 G).\n• Barometer: Sea-level standard is ~1013.25 hPa; ~1 hPa drop ≈ 8.4 m altitude gain.",
            "Step counter requires Activity Recognition permission on Android 10+. Barometer requires a pressure sensor."
        ),
        ToolGuide(
            "Display & Cam Lab",
            "Inspects live display refresh cadence, Camera2 sensor capabilities, aperture/focal lengths, and color sampling.",
            "1. Open the module to view real-time camera sensor specs and display mode telemetry.\n2. Launch interactive camera or loupe tests directly from the controls.",
            "• Camera2 Level: LEVEL_3 / FULL supports manual exposure & RAW; LIMITED/LEGACY restricts manual controls.\n• Refresh Rate: Verify dynamic LTPO drops (e.g., 60/90/120 Hz).",
            "Camera preview/loupe requires Camera permission. No photos are uploaded or stored remotely."
        ),
        ToolGuide(
            "Net & WoL Lab",
            "Provides Wake-on-LAN (magic packet) sender, SSL/TLS certificate inspector, CIDR subnet calculator, and TCP port/host diagnostics.",
            "1. For Wake-on-LAN, enter your PC's MAC address (XX:XX:XX:XX:XX:XX) and broadcast IP, then tap Send.\n2. For SSL/CIDR tools, enter any domain or IP/prefix and tap Run.",
            "• SSL Expiry: Highlights days remaining until certificate expiration and issuer chain.\n• CIDR: Displays network address, broadcast address, usable host range, and subnet mask.",
            "Wake-on-LAN requires both phone and target PC on the same LAN and WoL enabled in PC BIOS/NIC."
        ),
        ToolGuide(
            "Media & DRM Lab",
            "Checks Widevine DRM security level (L1 vs L3), ClearKey/PlayReady support, hardware video/audio codecs (AV1, HEVC, VP9, Dolby), and Bluetooth audio capabilities.",
            "1. Open Media & DRM to automatically enumerate hardware MediaCodec decoders/encoders and Widevine CDM properties.",
            "• Widevine L1: Required for HD/4K playback on Netflix/Prime/Disney+.\n• Widevine L3: Software-only DRM (usually capped at 480p/540p).\n• Hardware Codecs: Look for 'c2.mtk', 'c2.qti', or 'c2.exynos' for hardware-accelerated decoding.",
            "100% offline inspection. No media files or accounts are accessed."
        ),
        ToolGuide(
            "USB & Gamepad Lab",
            "Inspects USB-C OTG peripherals, flashes bootable Linux .ISO / raw .IMG files to USB drives via SCSI Bulk-Only Transport, flashes another Android device over OTG Fastboot, tests gamepads, and profiles USB chargers.",
            "1. For Bootable USB OS Flash: Plug in a USB flash drive via OTG, pick a Linux .iso or raw .img, tap Grant USB Perm, verify SHA-256, and tap Flash to USB.\n2. For OTG Fastboot: Connect a second Android phone in Fastboot mode via USB-C to USB-C, tap Fastboot Info, pick a .img, enter the partition name (e.g. boot/init_boot), and tap Flash Partition.\n3. For Gamepad: Tap Start Live Capture and move sticks/triggers.",
            "• USB Flasher: Supports hybrid Linux ISOs (Ubuntu, Debian, Kali, Fedora, Raspberry Pi OS) & raw .img files. Standard Windows 10/11 ISOs are not raw-bootable.\n• Analog Stick Center: Resting X/Y near 0.00 (>0.10 indicates drift).",
            "Flashing erases the target USB drive or overwrites the target phone's partition—keep the USB cable steady until 100% complete. A phone cannot flash itself over USB."
        ),
        ToolGuide(
            "Storage & Hash Lab",
            "Benchmarks internal UFS/eMMC sequential read/write speed, computes SHA-256 / SHA-1 / MD5 file hashes, and inspects filesystem mount points.",
            "1. Tap Run Storage Benchmark to test sequential write and read speeds using a temporary cache file (auto-deleted).\n2. Pick any local file to verify its SHA-256/MD5 checksum against official release hashes.",
            "• UFS 4.0: 2500–4000+ MB/s read.\n• UFS 3.1: 1500–2200 MB/s read.\n• UFS 2.2: 500–1000 MB/s read.\n• eMMC 5.1: 150–300 MB/s read.",
            "Benchmark writes and immediately removes a temporary test file inside app cache—safe for normal use."
        ),
        ToolGuide(
            "Dev & RF Kit",
            "Quick shortcuts to hidden Android engineering/testing menus (*#*#4636#*#*), live logcat reader, and RF/modem diagnostic helpers.",
            "1. Tap any shortcut to open hidden Android Phone Info, Usage Stats, or Wi-Fi Info screens.\n2. Use Logcat viewer to inspect recent app/system logs.",
            "• Phone Info (4636): Lets you inspect NR/LTE band lock state and IMS/VoLTE/VoNR registration.",
            "Some OEM ROMs restrict hidden engineering activities on non-rooted devices."
        ),
        ToolGuide(
            "Thermal Stress Lab",
            "Runs controlled multi-thread CPU load to measure thermal throttling behavior, peak SoC temperature, and sustained clock stability.",
            "1. Tap Start Thermal Stress and observe live CPU MHz, SoC temperature (°C), and throttle percentage over 1–5 minutes.\n2. Tap Stop immediately if the device feels uncomfortably hot.",
            "• Stability >85%: Excellent sustained cooling.\n• 70–85%: Normal passive throttling.\n• <65%: Heavy thermal throttling.\n• Safe Battery Temp: Keep below 45 °C.",
            "Generates heat and uses battery quickly. Do not leave running unattended or while charging."
        ),
        ToolGuide(
            "GPS Speed & Pin Lab",
            "Real-time GPS speedometer (km/h & mph), 0–60 / 0–100 km/h acceleration timer, altitude, bearing, and offline GPS coordinate pin saver.",
            "1. Grant Fine Location permission and move outdoors for an unobstructed sky view.\n2. Tap Save Pin to store offline coordinates or arm the acceleration timer.",
            "• Accuracy: <5 m is strong GPS lock; >20 m means indoor/multipath interference.",
            "Never operate the app while driving—use only as a passenger or mounted hands-free."
        ),
        ToolGuide(
            "Crypto & Vault Lab",
            "Local AES-256-GCM text encryption/decryption, Android Keystore / StrongBox hardware audit, password entropy generator, and X.509 certificate tools.",
            "1. Enter plaintext and a passphrase to encrypt locally with AES-256-GCM.\n2. Copy the Base64 ciphertext; decrypt later using the exact same passphrase.",
            "• StrongBox: Dedicated tamper-resistant security chip.\n• TEE: Trusted Execution Environment inside main SoC.",
            "Passphrases are never stored—if you forget your passphrase, encrypted text cannot be recovered."
        ),
        ToolGuide(
            "QR & Light Lab",
            "Generates offline QR codes (text, Wi-Fi credentials, URLs), measures ambient light in Lux, and runs an LED flashlight Morse code transmitter.",
            "1. Type text or Wi-Fi details to render a scannable QR code offline.\n2. Use Lux Meter to compare room/lamp brightness or enter a message to flash in Morse code.",
            "• Lux Reference: Dim room ~50 lx, Office ~300–500 lx, Overcast outdoor ~1000+ lx, Direct sunlight 30,000+ lx.",
            "Flashlight Morse requires Camera/Flash hardware. Avoid pointing LED directly into eyes."
        ),
        ToolGuide(
            "Audio Lab",
            "Live microphone decibel (dB SPL estimate) sound meter, frequency tone generator (20 Hz–20 kHz), stereo L/R speaker check, and water-eject low-frequency pulse.",
            "1. Grant Microphone permission for the live dB meter.\n2. Lower phone volume before playing high-frequency sine waves or running Water Eject.",
            "• Noise Reference: Quiet room ~30–40 dB, Conversation ~60 dB, Busy traffic ~80 dB, >85 dB prolonged can harm hearing.",
            "Protect your ears and speakers: never play full-volume high-frequency tones through earphones."
        ),
        ToolGuide(
            "Root Lab",
            "Comprehensive root & kernel toolkit: Magisk/KernelSU/APatch & module inspector, SELinux Enforcing/Permissive switcher, advanced power menu (Soft Reboot/SystemUI/Recovery/Fastboot/EDL), CPU governor/RAM cache/TCP BBR/120 Hz/charging-pause tweaks, Wireless ADB, boot partition backup, live getprop search, shell console, and app freezer.",
            "1. Tap 'Test Live SU' to verify root access (uid=0).\n2. Use 'List Modules' to inspect /data/adb/modules or 'Backup boot/init_boot.img' before flashing.\n3. Non-rooted users can still inspect Bootloader/Treble/Play Integrity, search getprop, run standard sh commands, and copy ADB debloat commands.",
            "• Verified Boot GREEN + Locked Bootloader + release-keys = clean stock integrity.\n• SELinux Enforcing is standard security mode; Permissive is for temporary debugging only.",
            "Root commands can reboot or modify system state. Every destructive action requires confirmation; runtime kernel tweaks reset on reboot."
        ),
        ToolGuide(
            "Pro System Lab",
            "Inspects Private DNS configuration, ADB debugging state, /proc kernel tables (interrupts, vmstat, uptime, loadavg), and developer system info.",
            "1. Open Pro System to read live kernel counters and networking/DNS settings.\n2. Tap refresh or copy any diagnostic dump.",
            "• Load Average: Values lower than your CPU core count indicate healthy headroom.",
            "Read-only system diagnostics; works on stock non-rooted Android devices."
        ),
        ToolGuide(
            "Offline DB",
            "Built-in offline reference library for mobile SoC specs, 5G NR / LTE ARFCN frequency lookup, HTTP/port numbers, and quick hash/unit helpers.",
            "1. Browse or filter the offline reference tables—no internet connection required.",
            "• ARFCN / Band lookup converts channel numbers into MHz downlink/uplink frequencies.",
            "100% offline reference database bundled inside the APK."
        ),
        ToolGuide(
            "Field Tools",
            "Pocket utility kit: magnetic metal/EMF detector, dual-axis bubble level, camera magnifier loupe, and quick field utilities.",
            "1. For Metal Detector, wave the back/top of the phone near ferrous objects and watch microTesla (µT) spikes.\n2. Lay the phone flat for Bubble Level.",
            "• Earth's baseline magnetic field is ~25–65 µT; readings >100 µT indicate nearby metal or magnets.",
            "Strong magnets near the phone can temporarily uncalibrate the compass—wave in a figure-8 to recalibrate."
        ),
        ToolGuide(
            "Power Tools",
            "APK extractor for installed apps, USB-OTG power/device quick checks, and power-user shortcuts.",
            "1. Browse installed apps and tap Extract to save a backup copy of an app's base APK locally.",
            "• Split APKs: Modern Play Store apps may use base + split APKs; base APK is exported for inspection.",
            "Exports stay strictly on local storage."
        ),
        ToolGuide(
            "Smart & Buyer Mode",
            "Computes an overall 0–100 Phone Health Score, runs a guided used-phone Buyer Inspection checklist, and logs battery wear snapshots.",
            "1. When buying a used phone, step through each hardware check (display, touch, speakers, mics, cameras, battery, IMEI/lock checks).\n2. Review the final pass/fail summary.",
            "• Health Score 85–100: Excellent condition.\n• 70–84: Minor wear or missing checks.\n• <70: Inspect flagged items closely before buying.",
            "Logs are stored locally in app preferences."
        ),
        ToolGuide(
            "Performance Lab",
            "Monitors live frame pacing, app cache footprint, memory headroom, and quick performance telemetry.",
            "1. Open Performance Lab to inspect real-time RAM pressure, thermal headroom, and FPS stability.",
            "• Target frame time: 16.67 ms for 60 Hz, 11.11 ms for 90 Hz, 8.33 ms for 120 Hz.",
            "Safe, read-only performance diagnostics."
        ),
        ToolGuide(
            "Privacy Audit",
            "Scans installed apps for sensitive permissions (Camera, Mic, Location, SMS, Accessibility, Overlay), checks security patch age, and flags high-risk combinations.",
            "1. Open Privacy Audit to run a local scan across installed packages.\n2. Tap any flagged app to review or revoke permissions in Android Settings.",
            "• Security Patch: Patches older than 6 months may miss recent Android CVE fixes.",
            "Uses QUERY_ALL_PACKAGES strictly on-device—your app list is never transmitted anywhere."
        ),
        ToolGuide(
            "Utilities & Dev",
            "On-screen physical ruler (mm/inch), SOS flashlight beacon, floating live FPS/CPU/temp overlay toggle, and JSON/PDF/TXT report exporter.",
            "1. Enable Display Over Other Apps permission to use the floating telemetry overlay while gaming.\n2. Tap Export to save a full device specification report.",
            "• Ruler calibration uses your display's exact hardware xdpi/ydpi.",
            "Floating overlay requires SYSTEM_ALERT_WINDOW permission."
        ),
        ToolGuide(
            "Screen & OLED Lab",
            "Tests real-time Touch Sampling Rate (Hz), live Choreographer FPS & frame-time jitter, OLED burn-in & dark-gray uniformity patterns, and HDR/Wide-Gamut display specs.",
            "1. Drag your finger rapidly inside the Touch Rate Pad to measure real touch sampling Hz.\n2. Tap 'Start FPS Meter' to measure frame-time stability.\n3. Tap 'OLED Uniformity / Burn-In Check' to cycle full-screen 5%/10%/50% gray and RGB panels (tap anywhere to advance).",
            "• Touch Sampling: Standard screens run 60–120 Hz; gaming/flagship OLEDs reach 240–480+ Hz.\n• 5% Gray Test: Reveals OLED green/pink tint, vertical banding, or status-bar burn-in.",
            "100% offline. Set screen brightness to ~30% in a dim room for the most accurate 5% gray OLED uniformity check."
        ),
        ToolGuide(
            "Benchmark Suite",
            "Offline 4-stage hardware benchmark measuring Single-Core Integer, Multi-Core Floating-Point, SHA-256 Crypto throughput (MB/s), and Memory Copy bandwidth (MB/s) with live thermal delta.",
            "1. Close background games/downloads and ensure battery is above 20%.\n2. Tap 'Run Full Benchmark' and keep the screen on (~8–12 seconds).\n3. Compare your SpecLab Score against the built-in tier chart or copy the report.",
            "• Thermal Delta: <4 °C rise = cool run; >8 °C indicates heavy heat output.\n• SpecLab Score: <3,000 Entry · 3,000–6,000 Midrange · 6,000–10,000 Upper-Mid · 10,000+ Flagship.",
            "Runs intensive CPU/RAM math for ~10 seconds—repeatable and 100% offline."
        )
    )

    @JvmStatic
    fun showGuide(activity: Activity, packIndex: Int) {
        val g = guides.getOrNull(packIndex) ?: return
        val accent = UiKit.accentPrimary(activity)

        val scroll = ScrollView(activity)
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiKit.dp(activity, 18)
            setPadding(p, UiKit.dp(activity, 12), p, p)
        }

        fun addSection(heading: String, body: String, color: Int) {
            box.addView(TextView(activity).apply {
                text = heading
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(color)
                setPadding(0, UiKit.dp(activity, 10), 0, UiKit.dp(activity, 4))
            })
            box.addView(TextView(activity).apply {
                text = body
                textSize = 13f
                setTextColor(UiKit.textPrimary(activity))
                setLineSpacing(0f, 1.18f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            })
        }

        addSection("WHAT IT DOES", g.purpose, accent)
        addSection("HOW TO USE", g.howToUse, UiKit.green())
        addSection("HOW TO READ METRICS", g.metrics, UiKit.accentSecondary(activity))
        addSection("REQUIREMENTS & NOTES", g.notes, UiKit.amber())

        scroll.addView(box)

        AlertDialog.Builder(activity)
            .setTitle("${g.title} Guide")
            .setView(scroll)
            .setPositiveButton("Got It", null)
            .setNeutralButton("Copy Guide") { _, _ ->
                val txt = "${g.title} Guide\n\nWhat It Does:\n${g.purpose}\n\nHow to Use:\n${g.howToUse}\n\nMetrics:\n${g.metrics}\n\nNotes:\n${g.notes}"
                val cm = activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("${g.title} Guide", txt))
                android.widget.Toast.makeText(activity, "Copied ${g.title} guide!", android.widget.Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("App Perms") { _, _ ->
                try {
                    val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    intent.data = android.net.Uri.parse("package:${activity.packageName}")
                    activity.startActivity(intent)
                } catch (_: Throwable) {}
            }
            .show()
    }
}
