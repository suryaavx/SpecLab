package com.speclab.app.kt

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.UiKit
import org.json.JSONArray
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object ProToolsV2Kt {

    // =========================================================================
    // 1. CHIP & ISA SILICON DECODER (Auto-matches 64-Chip DB + ARMv8/v9 SIMD)
    // =========================================================================

    @JvmStatic
    fun buildChipIsaDecoderView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        val socModel = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE
        val socMfg = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MANUFACTURER else Build.MANUFACTURER
        val cpuInfoTxt = try { File("/proc/cpuinfo").readText() } catch (_: Throwable) { "" }
        val featuresLine = cpuInfoTxt.lines().firstOrNull { it.startsWith("Features") }?.substringAfter(":")?.trim() ?: ""
        val feats = featuresLine.split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()

        // Try matching against our 64-chip offline catalog
        var matched: Map<String, String>? = null
        try {
            val arr = JSONArray(activity.assets.open("databases/soc_catalog.json").bufferedReader().use { it.readText() })
            val needles = listOf(socModel, Build.HARDWARE, Build.BOARD, Build.DEVICE).map { it.lowercase(Locale.US) }
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val code = o.optString("codename").lowercase(Locale.US)
                val name = o.optString("name").lowercase(Locale.US)
                if (needles.any { n -> n.isNotEmpty() && (n.contains(code) || code.contains(n) || name.contains(n)) }) {
                    val m = LinkedHashMap<String, String>()
                    val keys = o.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        m[k] = o.optString(k)
                    }
                    matched = m
                    break
                }
            }
        } catch (_: Throwable) {}

        val hero = UiKit.card(activity, accent)
        hero.addView(UiKit.cardTitle(activity, "SILICON & CHIP DECODER", accent))
        hero.addView(UiKit.buttonRow(activity,
            UiKit.kpiTile(activity, "Detected SoC", matched?.get("name") ?: socModel, accent),
            UiKit.kpiTile(activity, "Process Node", matched?.get("node") ?: (Build.SUPPORTED_ABIS.firstOrNull() ?: "ARM64"), green)
        ))
        hero.addView(UiKit.kvRow(activity, "SoC Manufacturer", socMfg))
        hero.addView(UiKit.kvRow(activity, "Codename / Board", "$socModel  •  ${Build.BOARD}"))
        hero.addView(UiKit.kvRow(activity, "ABI Architecture", Build.SUPPORTED_ABIS.joinToString(", ")))
        if (matched != null) {
            hero.addView(UiKit.kvRow(activity, "CPU Architecture", matched["cpu"] ?: "—", accent))
            hero.addView(UiKit.kvRow(activity, "GPU Silicon", matched["gpu"] ?: "—", sec))
            hero.addView(UiKit.kvRow(activity, "AI / NPU Engine", matched["npu"] ?: "—", green))
            hero.addView(UiKit.kvRow(activity, "Memory Support", matched["memory"] ?: "—"))
            hero.addView(UiKit.kvRow(activity, "Storage Standard", matched["storage"] ?: "—"))
            hero.addView(UiKit.kvRow(activity, "5G / Wi-Fi Modem", matched["modem"] ?: "—"))
            hero.addView(UiKit.kvRow(activity, "Camera ISP", matched["isp"] ?: "—"))
            hero.addView(UiKit.kvRow(activity, "Silicon Tier", "${matched["tier"]} (Ref ~${matched["score"]} pts)", green))
        } else {
            hero.addView(UiKit.kvRow(activity, "Catalog Match", "Use Hardware DB (65K) → SoC Catalog to browse all 64 reference chips.", amber))
        }
        root.addView(hero)

        // ARMv8 / ARMv9 Instruction Set Extensions Card
        val isaCard = UiKit.card(activity, sec)
        isaCard.addView(UiKit.cardTitle(activity, "ARMv8 / ARMv9 ISA & HARDWARE CRYPTO FLAGS (${feats.size})", sec))
        val checks = listOf(
            "NEON / ASIMD Vector" to (feats.contains("asimd") || feats.contains("neon")),
            "Hardware AES Crypto" to feats.contains("aes"),
            "SHA-1 / SHA-256 Accel" to (feats.contains("sha1") || feats.contains("sha2")),
            "SHA-3 / SHA-512 (ARMv8.2+)" to (feats.contains("sha3") || feats.contains("sha512")),
            "CRC32 Hardware" to feats.contains("crc32"),
            "LSE Atomics (ARMv8.1+)" to feats.contains("atomics"),
            "DotProd AI (ASIMDDP)" to feats.contains("asimddp"),
            "FP16 Half-Precision" to (feats.contains("fphp") || feats.contains("asimdhp")),
            "BF16 Brain Float (ARMv8.6)" to feats.contains("bf16"),
            "I8MM Matrix Mul (ARMv8.6)" to feats.contains("i8mm"),
            "SVE / SVE2 Scalable Vector" to (feats.contains("sve") || feats.contains("sve2")),
            "Pointer Auth / BTI (PAC)" to (feats.contains("paca") || feats.contains("bti"))
        )
        for ((label, ok) in checks) {
            isaCard.addView(UiKit.kvRow(activity, label, if (ok) "SUPPORTED" else "Not Detected", if (ok) green else UiKit.textSecondary(activity)))
        }
        root.addView(isaCard)

        // Kernel CPU Security Mitigations
        val vulnCard = UiKit.card(activity, green)
        vulnCard.addView(UiKit.cardTitle(activity, "CPU HARDWARE SECURITY MITIGATIONS", green))
        val vulnDir = File("/sys/devices/system/cpu/vulnerabilities")
        val vFiles = try { vulnDir.listFiles()?.sortedBy { it.name } } catch (_: Throwable) { null }
        if (!vFiles.isNullOrEmpty()) {
            for (vf in vFiles.take(12)) {
                val txt = try { vf.readText().trim() } catch (_: Throwable) { "Restricted" }
                val safe = txt.contains("Not affected", true) || txt.contains("Mitigation", true)
                vulnCard.addView(UiKit.kvRow(activity, vf.name, txt, if (safe) green else amber))
            }
        } else {
            vulnCard.addView(UiKit.kvRow(activity, "Sysfs Vulnerabilities", "Protected by Android SELinux (normal on unrooted devices)"))
        }
        root.addView(vulnCard)

        return root
    }

    // =========================================================================
    // 2. L1 / L2 / L3 / RAM MEMORY LATENCY BENCHMARK (Pointer-Chasing ns/hop)
    // =========================================================================

    @JvmStatic
    fun buildCacheLatencyLabView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        val card = UiKit.card(activity, accent)
        card.addView(UiKit.cardTitle(activity, "CPU CACHE (L1/L2/L3) & DRAM LATENCY LAB", accent))
        val statusTv = TextView(activity).apply {
            text = "Measures true random pointer-chasing access latency (ns/hop) from 16 KB (L1 cache) up to 32 MB (Main LPDDR RAM)."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        card.addView(statusTv)

        val resBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        card.addView(resBox)

        val busy = AtomicBoolean(false)
        fun runLatencyTest() {
            if (!busy.compareAndSet(false, true)) return
            statusTv.text = "Running pointer-chasing latency sweep (16 KB → 32 MB)..."
            statusTv.setTextColor(amber)
            Thread {
                try {
                    val sizesKb = intArrayOf(16, 64, 256, 1024, 4096, 16384, 32768)
                    val labels = arrayOf("16 KB (L1)", "64 KB (L1/L2)", "256 KB (L2)", "1 MB (L2/L3)", "4 MB (L3)", "16 MB (SLC/RAM)", "32 MB (DRAM)")
                    val nsList = ArrayList<Float>()
                    val bwList = ArrayList<Float>()

                    for (kb in sizesKb) {
                        val ints = (kb * 1024) / 4
                        val arr = IntArray(ints)
                        // Pseudo-random stride-64 (cache-line) cyclic permutation
                        val stride = 16 // 64 bytes
                        val blocks = (ints / stride).coerceAtLeast(16)
                        val order = IntArray(blocks) { it }
                        var seed = 1234567
                        for (i in blocks - 1 downTo 1) {
                            seed = seed * 1664525 + 1013904223
                            val j = (seed ushr 1) % (i + 1)
                            val tmp = order[i]; order[i] = order[j]; order[j] = tmp
                        }
                        for (i in 0 until blocks) {
                            arr[order[i] * stride] = order[(i + 1) % blocks] * stride
                        }

                        var idx = 0
                        val hops = if (kb <= 1024) 1_200_000 else 500_000
                        val t0 = System.nanoTime()
                        for (h in 0 until hops) {
                            idx = arr[idx]
                        }
                        val elapsedNs = (System.nanoTime() - t0).coerceAtLeast(1L)
                        if (idx == -1) nsList.add(0f) // prevent DCE
                        val nsPerHop = (elapsedNs.toDouble() / hops).toFloat()
                        nsList.add(nsPerHop)
                        bwList.add((64_000f / nsPerHop.coerceAtLeast(0.5f)).coerceAtMost(99999f))
                    }

                    activity.runOnUiThread {
                        resBox.removeAllViews()
                        resBox.addView(UiKit.buttonRow(activity,
                            UiKit.kpiTile(activity, "L1 (16 KB)", String.format(Locale.US, "%.1f ns", nsList[0]), green),
                            UiKit.kpiTile(activity, "DRAM (32 MB)", String.format(Locale.US, "%.1f ns", nsList.last()), accent)
                        ))

                        val maxNs = (nsList.maxOrNull() ?: 80f) * 1.15f
                        val g = UiKit.TelemetryGraphView(activity).apply {
                            setLabels("Est. Speed", "Access Latency (ns)")
                            setUnits("", " ns")
                            setClampBounds(0f, (bwList.maxOrNull() ?: 1000f) * 1.15f, 0f, maxNs)
                            setXLabels("16 KB", "1 MB", "32 MB")
                            setAnimateReveal(true)
                            setHistory(bwList, nsList)
                            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 170))
                            lp.topMargin = UiKit.dp(activity, 6)
                            lp.bottomMargin = UiKit.dp(activity, 6)
                            layoutParams = lp
                        }
                        resBox.addView(g)

                        val bars = ArrayList<UiKit.BenchBarChartView.BarItem>()
                        for (i in labels.indices) {
                            val col = if (nsList[i] < 12f) green else if (nsList[i] < 45f) accent else amber
                            bars.add(UiKit.BenchBarChartView.BarItem(
                                labels[i],
                                String.format(Locale.US, "%.1f ns/hop", nsList[i]),
                                "",
                                (nsList[i] / maxNs).coerceIn(0.06f, 1f),
                                col
                            ))
                        }
                        val bc = UiKit.BenchBarChartView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        }
                        bc.setItems(bars)
                        resBox.addView(bc)

                        statusTv.text = "Completed 7-tier cache & DRAM latency sweep!"
                        statusTv.setTextColor(green)
                    }
                } catch (t: Throwable) {
                    activity.runOnUiThread {
                        statusTv.text = "Latency test error: ${t.message}"
                        statusTv.setTextColor(UiKit.red())
                    }
                } finally {
                    busy.set(false)
                }
            }.start()
        }

        card.addView(UiKit.neonButton(activity, "Run L1 → DRAM Latency Sweep", accent) { runLatencyTest() })
        root.addView(card)
        return root
    }

    // =========================================================================
    // 3. LAN SUBNET & TCP PORT SCANNER
    // =========================================================================

    @JvmStatic
    fun buildLanPortScannerView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        val card = UiKit.card(activity, accent)
        card.addView(UiKit.cardTitle(activity, "LAN SUBNET & TCP PORT SCANNER", accent))
        val statusTv = TextView(activity).apply {
            text = "Discovers active hosts on your Wi-Fi /24 subnet and checks common TCP ports (SSH 22, DNS 53, HTTP 80, HTTPS 443, SMB 445, ADB 5555, 8080)."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        card.addView(statusTv)

        val outBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        card.addView(outBox)

        val scanning = AtomicBoolean(false)
        fun runLanScan() {
            if (!scanning.compareAndSet(false, true)) return
            outBox.removeAllViews()
            statusTv.text = "Scanning local Wi-Fi subnet..."
            statusTv.setTextColor(amber)

            Thread {
                try {
                    val wm = activity.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    @Suppress("DEPRECATION")
                    val ipInt = wm?.connectionInfo?.ipAddress ?: 0
                    if (ipInt == 0) {
                        activity.runOnUiThread {
                            statusTv.text = "Connect to a Wi-Fi network first to scan the local LAN."
                            statusTv.setTextColor(UiKit.red())
                        }
                        return@Thread
                    }
                    val prefix = "${ipInt and 0xFF}.${(ipInt shr 8) and 0xFF}.${(ipInt shr 16) and 0xFF}"
                    val myIp = "$prefix.${(ipInt shr 24) and 0xFF}"
                    val found = java.util.Collections.synchronizedList(ArrayList<Pair<String, String>>())
                    val ports = intArrayOf(22, 53, 80, 443, 445, 5555, 8080)
                    val pool = Executors.newFixedThreadPool(24)

                    for (host in 1..254) {
                        val ip = "$prefix.$host"
                        pool.execute {
                            try {
                                val reach = InetAddress.getByName(ip).isReachable(260)
                                val open = ArrayList<Int>()
                                if (reach || host == 1 || ip == myIp) {
                                    for (p in ports) {
                                        try {
                                            Socket().use { s ->
                                                s.connect(InetSocketAddress(ip, p), 180)
                                                open.add(p)
                                            }
                                        } catch (_: Throwable) {}
                                    }
                                    val tag = if (ip == myIp) "This Device" else if (host == 1) "Gateway/Router" else "Active Host"
                                    val portStr = if (open.isEmpty()) "ICMP Alive" else "Open: ${open.joinToString(",")}"
                                    found.add(ip to "$tag • $portStr")
                                }
                            } catch (_: Throwable) {}
                        }
                    }
                    pool.shutdown()
                    pool.awaitTermination(12, TimeUnit.SECONDS)
                    pool.shutdownNow()

                    val sorted = found.sortedBy { it.first.substringAfterLast('.').toIntOrNull() ?: 999 }
                    activity.runOnUiThread {
                        outBox.removeAllViews()
                        outBox.addView(UiKit.kvRow(activity, "Local IP / Subnet", "$myIp  ($prefix.0/24)", accent))
                        for ((ip, desc) in sorted) {
                            outBox.addView(UiKit.kvRow(activity, ip, desc, if (desc.contains("Open:")) green else UiKit.textPrimary(activity)))
                        }
                        statusTv.text = "Scan complete — ${sorted.size} active host(s) found on $prefix.0/24"
                        statusTv.setTextColor(green)
                    }
                } catch (t: Throwable) {
                    activity.runOnUiThread {
                        statusTv.text = "LAN scan error: ${t.message}"
                        statusTv.setTextColor(UiKit.red())
                    }
                } finally {
                    scanning.set(false)
                }
            }.start()
        }

        card.addView(UiKit.neonButton(activity, "Scan Local Wi-Fi LAN & Ports", accent) { runLanScan() })
        root.addView(card)
        return root
    }

    // =========================================================================
    // 4. BLUETOOTH & BLE CAPABILITY RADAR
    // =========================================================================

    @JvmStatic
    fun buildBluetoothRadarView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()

        val bm = activity.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = bm?.adapter

        val card = UiKit.card(activity, accent)
        card.addView(UiKit.cardTitle(activity, "BLUETOOTH & BLE RADIO CAPABILITIES", accent))
        if (adapter == null) {
            card.addView(UiKit.kvRow(activity, "Status", "No Bluetooth hardware detected"))
        } else {
            card.addView(UiKit.kvRow(activity, "Bluetooth State", if (adapter.isEnabled) "ENABLED" else "OFF", if (adapter.isEnabled) green else UiKit.amber()))
            if (Build.VERSION.SDK_INT >= 26) {
                card.addView(UiKit.kvRow(activity, "BLE 2M High-Speed PHY", if (adapter.isLe2MPhySupported) "Supported" else "No", if (adapter.isLe2MPhySupported) green else UiKit.textSecondary(activity)))
                card.addView(UiKit.kvRow(activity, "BLE Coded Long-Range PHY", if (adapter.isLeCodedPhySupported) "Supported" else "No", if (adapter.isLeCodedPhySupported) green else UiKit.textSecondary(activity)))
                card.addView(UiKit.kvRow(activity, "BLE Extended Advertising", if (adapter.isLeExtendedAdvertisingSupported) "Supported" else "No"))
                card.addView(UiKit.kvRow(activity, "BLE Periodic Advertising", if (adapter.isLePeriodicAdvertisingSupported) "Supported" else "No"))
            }
            card.addView(UiKit.kvRow(activity, "Multi-Advertisement", if (adapter.isMultipleAdvertisementSupported) "Supported" else "No"))
            card.addView(UiKit.kvRow(activity, "Offloaded Scan Filtering", if (adapter.isOffloadedFilteringSupported) "Supported" else "No"))
        }
        root.addView(card)

        // Paired Devices + Offline MAC OUI Vendor Lookup
        val pCard = UiKit.card(activity, sec)
        pCard.addView(UiKit.cardTitle(activity, "PAIRED BLUETOOTH DEVICES", sec))
        try {
            val bonded = adapter?.bondedDevices
            if (bonded.isNullOrEmpty()) {
                pCard.addView(UiKit.kvRow(activity, "Paired Devices", "None found (or grant Nearby Devices permission in Settings)"))
            } else {
                for (d in bonded) {
                    val typeStr = when (d.type) {
                        BluetoothDevice.DEVICE_TYPE_CLASSIC -> "Classic"
                        BluetoothDevice.DEVICE_TYPE_LE -> "BLE"
                        BluetoothDevice.DEVICE_TYPE_DUAL -> "Dual-Mode"
                        else -> "BT"
                    }
                    pCard.addView(UiKit.kvRow(activity, d.name ?: "Unnamed Device", "$typeStr  •  ${d.address}", accent))
                }
            }
        } catch (_: SecurityException) {
            pCard.addView(UiKit.kvRow(activity, "Permission Needed", "Grant 'Nearby devices' (BLUETOOTH_CONNECT) in App Permissions to list paired devices.", UiKit.amber()))
        }
        root.addView(pCard)
        return root
    }
}
