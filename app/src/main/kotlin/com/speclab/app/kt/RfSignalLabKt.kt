package com.speclab.app.kt

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.SignalStrength
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.speclab.app.UiKit
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object RfSignalLabKt {
    private val handler = Handler(Looper.getMainLooper())
    private val lanRunning = AtomicBoolean(false)
    private var activeGnssCallback: Any? = null
    private var activeLocListener: LocationListener? = null
    private var activeLocMgr: LocationManager? = null
    private var activeWifiReceiver: BroadcastReceiver? = null
    private var activeWifiCallback: Any? = null
    private var activeWifiMgr: WifiManager? = null
    private var activeAppCtx: Context? = null
    private var activeTelMgr: TelephonyManager? = null
    private var activeTelCallback: Any? = null

    @JvmStatic
    fun stopAll() {
        lanRunning.set(false)
        try {
            if (Build.VERSION.SDK_INT >= 24 && activeGnssCallback != null) {
                activeLocMgr?.unregisterGnssStatusCallback(activeGnssCallback as GnssStatus.Callback)
            }
            if (activeLocListener != null) {
                activeLocMgr?.removeUpdates(activeLocListener!!)
            }
        } catch (_: Throwable) {}
        activeGnssCallback = null
        activeLocListener = null
        unregisterWifiListeners()
        unregisterTelephonyCallback()
    }

    private fun unregisterWifiListeners() {
        try {
            if (activeWifiReceiver != null) {
                activeAppCtx?.unregisterReceiver(activeWifiReceiver)
            }
        } catch (_: Throwable) {}
        activeWifiReceiver = null
        try {
            if (Build.VERSION.SDK_INT >= 30 && activeWifiCallback != null) {
                activeWifiMgr?.unregisterScanResultsCallback(activeWifiCallback as WifiManager.ScanResultsCallback)
            }
        } catch (_: Throwable) {}
        activeWifiCallback = null
    }

    private fun unregisterTelephonyCallback() {
        try {
            if (Build.VERSION.SDK_INT >= 31 && activeTelCallback != null) {
                activeTelMgr?.unregisterTelephonyCallback(activeTelCallback as TelephonyCallback)
            }
        } catch (_: Throwable) {}
        activeTelCallback = null
    }

    @JvmStatic
    fun buildRfSignalView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)

        // 0. RF PRE-FLIGHT STATUS & ONE-TAP PERMISSIONS BAR
        val preCard = UiKit.card(activity, accent)
        preCard.addView(UiKit.cardTitle(activity, "RF RADIO & PERMISSIONS STATUS", accent))
        val preBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        preCard.addView(preBox)
        fun refreshPreflight() {
            preBox.removeAllViews()
            val wm = activity.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val wifiOn = wm?.isWifiEnabled == true
            val locOn = isLocationServiceEnabled(activity)
            val missing = getMissingRfPermissions(activity)
            preBox.addView(UiKit.kvRow(activity, "Wi-Fi Radio", if (wifiOn) "ON" else "OFF (Turn on for Wi-Fi/LAN)", if (wifiOn) UiKit.green() else UiKit.amber()))
            preBox.addView(UiKit.kvRow(activity, "System Location (GPS)", if (locOn) "ON" else "OFF (Required by Android RF APIs)", if (locOn) UiKit.green() else UiKit.amber()))
            preBox.addView(UiKit.kvRow(activity, "RF Permissions", if (missing.isEmpty()) "All Granted" else "${missing.size} Missing — Tap Grant", if (missing.isEmpty()) UiKit.green() else UiKit.red()))
        }
        refreshPreflight()
        preCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Grant All RF Perms", accent) {
                val missing = getMissingRfPermissions(activity)
                if (missing.isNotEmpty() && Build.VERSION.SDK_INT >= 23) {
                    activity.requestPermissions(missing.toTypedArray(), 210)
                }
                refreshPreflight()
            },
            UiKit.neonButton(activity, "Wi-Fi", UiKit.textSecondary(activity)) {
                try { activity.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) } catch (_: Throwable) {}
            },
            UiKit.neonButton(activity, "GPS", UiKit.textSecondary(activity)) {
                try { activity.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } catch (_: Throwable) {}
            }
        ))
        root.addView(preCard)

        // 1. WI-FI CHANNEL ANALYZER & CONGESTION GRAPH
        val wifiCard = UiKit.card(activity, accent)
        wifiCard.addView(UiKit.cardTitle(activity, "WI-FI CHANNEL ANALYZER", accent))
        val chanGraph = WifiChannelChartView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 130)).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        val wifiOut = TextView(activity).apply {
            text = "Tap Scan to analyze nearby 2.4 / 5 / 6 GHz channels and find the least congested channel."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        wifiCard.addView(chanGraph)
        wifiCard.addView(wifiOut)
        wifiCard.addView(UiKit.neonButton(activity, "Scan Wi-Fi Channels", accent) {
            refreshPreflight()
            scanWifiChannels(activity, chanGraph, wifiOut)
        })
        root.addView(wifiCard)

        // 2. LIVE CELLULAR TOWER & 5G SIGNAL MONITOR (DUAL-SIM + TELEPHONY CALLBACK)
        val cellCard = UiKit.card(activity, sec)
        cellCard.addView(UiKit.cardTitle(activity, "CELLULAR TOWER & 5G SIGNAL MONITOR", sec))
        val cellBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        cellCard.addView(cellBox)
        populateCellInfo(activity, cellBox)
        cellCard.addView(UiKit.neonButton(activity, "Refresh Live 5G / Cell Monitor", sec) {
            refreshPreflight()
            populateCellInfo(activity, cellBox)
        })
        root.addView(cellCard)

        // 3. LAN DEVICE SCANNER (WIFI SUBNET + CELLULAR LINK INFO)
        val lanCard = UiKit.card(activity, UiKit.green())
        lanCard.addView(UiKit.cardTitle(activity, "LAN DEVICE SCANNER & LINK INSPECTOR", UiKit.green()))
        val lanOut = TextView(activity).apply {
            text = "Sweeps your local Wi-Fi /24 subnet for active devices & open ports (or shows active 5G/Cellular IP & DNS when on mobile data)."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        lanCard.addView(lanOut)
        lateinit var lanBtn: TextView
        lanBtn = UiKit.neonButton(activity, "Scan Local Network", UiKit.green()) {
            refreshPreflight()
            if (lanRunning.get()) {
                lanRunning.set(false)
                lanBtn.text = "Scan Local Network"
            } else {
                runLanScan(activity, lanOut, lanBtn)
            }
        }
        lanCard.addView(lanBtn)
        root.addView(lanCard)

        // 4. GPS / GNSS SATELLITE SKYPLOT
        val gnssCard = UiKit.card(activity, UiKit.amber())
        gnssCard.addView(UiKit.cardTitle(activity, "GPS / GNSS SATELLITE SKYPLOT", UiKit.amber()))
        val skyplot = GnssSkyplotView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 200)).apply {
                bottomMargin = UiKit.dp(activity, 8)
            }
        }
        val gnssOut = TextView(activity).apply {
            text = "Tap Start GNSS Skyplot to track GPS, GLONASS, Galileo, BeiDou & NavIC satellites."
            textSize = 12f
            setTextColor(UiKit.textSecondary(activity))
            setPadding(0, 0, 0, UiKit.dp(activity, 6))
        }
        gnssCard.addView(skyplot)
        gnssCard.addView(gnssOut)
        gnssCard.addView(UiKit.neonButton(activity, "Start Live GNSS Skyplot", UiKit.amber()) {
            refreshPreflight()
            startGnssSkyplot(activity, skyplot, gnssOut)
        })
        root.addView(gnssCard)

        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { stopAll() }
        })
        return root
    }

    private fun getMissingRfPermissions(activity: Activity): List<String> {
        if (Build.VERSION.SDK_INT < 23) return emptyList()
        val list = ArrayList<String>()
        if (activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            list.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (activity.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            list.add(Manifest.permission.READ_PHONE_STATE)
        }
        if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
            list.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        return list
    }

    private fun hasLocationPerm(activity: Activity): Boolean {
        return Build.VERSION.SDK_INT < 23 ||
            activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    private fun isLocationServiceEnabled(ctx: Context): Boolean {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= 28) {
            lm.isLocationEnabled
        } else {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    @SuppressLint("MissingPermission")
    private fun scanWifiChannels(activity: Activity, chart: WifiChannelChartView, out: TextView) {
        val needed = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 23 && activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        if (needed.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= 23) activity.requestPermissions(needed.toTypedArray(), 202)
            out.text = "Grant Location & Nearby Wi-Fi permissions, then tap Scan again."
            out.setTextColor(UiKit.amber())
            return
        }

        val appCtx = activity.applicationContext
        val wm = appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wm == null) {
            out.text = "Wi-Fi service unavailable on this device."
            out.setTextColor(UiKit.red())
            return
        }

        if (!wm.isWifiEnabled) {
            out.text = "Wi-Fi is OFF — Tap 'Wi-Fi' in the status card above to turn it ON, then scan again."
            out.setTextColor(UiKit.amber())
            return
        }

        if (!isLocationServiceEnabled(activity)) {
            out.text = "System Location (GPS) is OFF — Tap 'GPS' above to enable Location so Android returns nearby Wi-Fi APs."
            out.setTextColor(UiKit.amber())
            return
        }

        unregisterWifiListeners()
        activeAppCtx = appCtx
        activeWifiMgr = wm

        fun renderResults(results: List<ScanResult>, statusPrefix: String) {
            val chCounts = IntArray(15)
            val chPeak = IntArray(15) { -100 }
            val fiveGhz = ArrayList<String>()
            val sorted = results.sortedByDescending { it.level }
            for (r in sorted) {
                val f = r.frequency
                val ch = freqToChannel(f)
                if (f in 2400..2500 && ch in 1..14) {
                    chCounts[ch]++
                    if (r.level > chPeak[ch]) chPeak[ch] = r.level
                } else if (f > 4900) {
                    fiveGhz.add("Ch $ch (${r.level} dBm)")
                }
            }

            @Suppress("DEPRECATION")
            val connInfo = try { wm.connectionInfo } catch (_: Throwable) { null }
            val connectedValid = connInfo != null && connInfo.rssi > -120 && connInfo.frequency > 2000

            if (results.isEmpty() && connectedValid && connInfo != null) {
                val cf = connInfo.frequency
                val cch = freqToChannel(cf)
                if (cf in 2400..2500 && cch in 1..14) {
                    chCounts[cch] = 1
                    chPeak[cch] = connInfo.rssi
                }
                chart.setData(chCounts, chPeak)
                val band = if (cf > 5900) "6 GHz" else if (cf > 4900) "5 GHz" else "2.4 GHz"
                val ssid = connInfo.ssid?.replace("\"", "") ?: "Connected AP"
                out.text = "$statusPrefix\nConnected Wi-Fi: $ssid • Ch $cch ($band, $cf MHz) • ${connInfo.rssi} dBm • ${connInfo.linkSpeed} Mbps"
                out.setTextColor(UiKit.textPrimary(activity))
                return
            }

            chart.setData(chCounts, chPeak)
            if (results.isEmpty()) {
                out.text = "$statusPrefix — No nearby APs returned. Ensure Wi-Fi & Location are ON (Android limits scans to 4 per 2 min)."
                out.setTextColor(UiKit.amber())
                return
            }

            val candidates = listOf(1, 6, 11)
            val best24 = candidates.minByOrNull { c ->
                val overlap = ((c - 2)..(c + 2)).filter { it in 1..13 }.sumOf { chCounts[it] }
                overlap * 10 + (chPeak[c] + 100) / 10
            } ?: 1

            val sb = StringBuilder()
            sb.append("$statusPrefix • Found ${results.size} APs • Best 2.4 GHz: Ch $best24\n")
            if (fiveGhz.isNotEmpty()) sb.append("5/6 GHz APs: ${fiveGhz.size} (${fiveGhz.take(4).joinToString(", ")})\n")
            sb.append("\nStrongest Networks:\n")
            for (r in sorted.take(7)) {
                val ssid = extractSsid(r)
                val band = if (r.frequency > 5900) "6G" else if (r.frequency > 4900) "5G" else "2.4G"
                sb.append("• $ssid — Ch ${freqToChannel(r.frequency)} ($band) • ${r.level} dBm\n")
            }
            out.text = sb.toString().trim()
            out.setTextColor(UiKit.textPrimary(activity))
        }

        val cached = try { wm.scanResults ?: emptyList() } catch (_: Throwable) { emptyList() }
        if (cached.isNotEmpty()) {
            renderResults(cached, "Scanning fresh APs (showing cached)")
        } else {
            out.text = "Scanning nearby Wi-Fi channels (2–3s)..."
            out.setTextColor(UiKit.accentPrimary(activity))
        }

        val delivered = AtomicBoolean(false)
        val finishScan = Runnable {
            if (delivered.compareAndSet(false, true)) {
                unregisterWifiListeners()
                val fresh = try { wm.scanResults ?: emptyList() } catch (_: Throwable) { emptyList() }
                handler.post { renderResults(fresh, "Live Scan Complete") }
            }
        }

        if (Build.VERSION.SDK_INT >= 30) {
            try {
                val cb = object : WifiManager.ScanResultsCallback() {
                    override fun onScanResultsAvailable() { finishScan.run() }
                }
                activeWifiCallback = cb
                wm.registerScanResultsCallback(activity.mainExecutor, cb)
            } catch (_: Throwable) {}
        }

        try {
            val rx = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) { finishScan.run() }
            }
            activeWifiReceiver = rx
            val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            if (Build.VERSION.SDK_INT >= 33) appCtx.registerReceiver(rx, filter, Context.RECEIVER_EXPORTED)
            else appCtx.registerReceiver(rx, filter)
        } catch (_: Throwable) {}

        @Suppress("DEPRECATION")
        val started = try { wm.startScan() } catch (_: Throwable) { false }
        handler.postDelayed({
            if (delivered.compareAndSet(false, true)) {
                unregisterWifiListeners()
                val fresh = try { wm.scanResults ?: emptyList() } catch (_: Throwable) { emptyList() }
                renderResults(fresh, if (started) "Scan Complete" else "Cached Scan (OS throttled)")
            }
        }, 3500L)
    }

    @Suppress("DEPRECATION")
    private fun extractSsid(r: ScanResult): String {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                val s = r.wifiSsid?.toString()?.replace("\"", "")
                if (!s.isNullOrEmpty()) return s
            } catch (_: Throwable) {}
        }
        return if (r.SSID.isNullOrEmpty()) "<Hidden>" else r.SSID
    }

    private fun freqToChannel(freq: Int): Int {
        return when {
            freq == 2484 -> 14
            freq in 2412..2472 -> (freq - 2407) / 5
            freq in 5170..5885 -> (freq - 5000) / 5
            freq in 5955..7115 -> (freq - 5950) / 5
            else -> 0
        }
    }

    @SuppressLint("MissingPermission")
    private fun populateCellInfo(activity: Activity, box: LinearLayout) {
        unregisterTelephonyCallback()
        box.removeAllViews()
        try {
            val baseTm = activity.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            if (baseTm == null) {
                box.addView(UiKit.kvRow(activity, "Cellular", "No Telephony Service"))
                return
            }

            // Dual-SIM fix: bind to active default DATA SIM subscription on API 24+!
            val tm = if (Build.VERSION.SDK_INT >= 24) {
                val dataSubId = SubscriptionManager.getDefaultDataSubscriptionId()
                if (dataSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                    try { baseTm.createForSubscriptionId(dataSubId) } catch (_: Throwable) { baseTm }
                } else baseTm
            } else baseTm

            activeTelMgr = tm
            box.addView(UiKit.kvRow(activity, "Operator", tm.networkOperatorName.ifEmpty { baseTm.networkOperatorName.ifEmpty { "Unknown / No SIM" } }))
            box.addView(UiKit.kvRow(activity, "Country ISO", tm.networkCountryIso.uppercase(Locale.US).ifEmpty { "N/A" }))

            val liveNetBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            val liveSigBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            val liveTowerBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            box.addView(liveNetBox)
            box.addView(liveSigBox)
            box.addView(liveTowerBox)

            val hasPhoneState = Build.VERSION.SDK_INT < 23 ||
                activity.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

            fun renderNetType(overrideType: Int = -1) {
                liveNetBox.removeAllViews()
                if (!hasPhoneState) {
                    liveNetBox.addView(UiKit.kvRow(activity, "Radio Generation", "Grant Phone permission for 5G/LTE mode", UiKit.amber()))
                    return
                }
                val netType = if (Build.VERSION.SDK_INT >= 24) tm.dataNetworkType else @Suppress("DEPRECATION") tm.networkType
                val label = when {
                    Build.VERSION.SDK_INT >= 30 && overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA -> "5G NR (NSA)"
                    Build.VERSION.SDK_INT >= 30 && overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED -> "5G NR Advanced (SA/mmWave)"
                    netType == TelephonyManager.NETWORK_TYPE_NR -> "5G NR (Standalone)"
                    netType == TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
                    netType == TelephonyManager.NETWORK_TYPE_HSPAP || netType == TelephonyManager.NETWORK_TYPE_HSPA || netType == TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS / HSPA"
                    netType == TelephonyManager.NETWORK_TYPE_EDGE || netType == TelephonyManager.NETWORK_TYPE_GPRS -> "2G GSM / EDGE"
                    else -> "Active Cellular ($netType)"
                }
                val is5g = label.startsWith("5G")
                liveNetBox.addView(UiKit.kvRow(activity, "Radio Generation", label, if (is5g) UiKit.green() else UiKit.accentPrimary(activity)))
            }

            fun renderSignalStrength(ss: SignalStrength?) {
                liveSigBox.removeAllViews()
                if (Build.VERSION.SDK_INT >= 29 && ss != null) {
                    val list = ss.cellSignalStrengths
                    if (!list.isNullOrEmpty()) {
                        for (s in list) {
                            when (s) {
                                is CellSignalStrengthNr -> {
                                    liveSigBox.addView(UiKit.kvRow(activity, "5G NR Signal", "${s.dbm} dBm  (Bars: ${s.level}/4)", UiKit.green()))
                                    liveSigBox.addView(UiKit.kvRow(activity, "SS-RSRP / RSRQ / SINR", "${fmtMetric(s.ssRsrp)} / ${fmtMetric(s.ssRsrq)} / ${fmtMetric(s.ssSinr)}"))
                                }
                                is CellSignalStrengthLte -> {
                                    liveSigBox.addView(UiKit.kvRow(activity, "4G LTE Signal", "${s.dbm} dBm  (Bars: ${s.level}/4)", UiKit.accentPrimary(activity)))
                                    liveSigBox.addView(UiKit.kvRow(activity, "RSRP / RSRQ / RSSNR", "${fmtMetric(s.rsrp)} / ${fmtMetric(s.rsrq)} / ${fmtMetric(s.rssnr)}"))
                                }
                                else -> {
                                    liveSigBox.addView(UiKit.kvRow(activity, "Cellular Signal", "${s.dbm} dBm  (Bars: ${s.level}/4)"))
                                }
                            }
                        }
                        return
                    }
                }
                liveSigBox.addView(UiKit.kvRow(activity, "Live Signal", "Listening for modem signal callback...", UiKit.textSecondary(activity)))
            }

            fun renderCellList(list: List<CellInfo>?) {
                liveTowerBox.removeAllViews()
                val reg = list?.firstOrNull { it.isRegistered } ?: list?.firstOrNull()
                if (reg == null) {
                    val hint = if (!hasLocationPerm(activity)) "Grant Location permission for Cell ID / PCI"
                        else if (!isLocationServiceEnabled(activity)) "Enable GPS/Location for Cell ID / PCI / ARFCN"
                        else "Tower identity hidden by modem"
                    liveTowerBox.addView(UiKit.kvRow(activity, "Tower Identity", hint, UiKit.amber()))
                    return
                }
                if (Build.VERSION.SDK_INT >= 29 && reg is CellInfoNr) {
                    val id = reg.cellIdentity as? android.telephony.CellIdentityNr
                    if (id != null) {
                        liveTowerBox.addView(UiKit.kvRow(activity, "5G NCI / PCI / TAC", "${fmtLong(id.nci)} / ${fmtMetric(id.pci)} / ${fmtMetric(id.tac)}"))
                        liveTowerBox.addView(UiKit.kvRow(activity, "NR-ARFCN", fmtMetric(id.nrarfcn)))
                    }
                } else if (reg is CellInfoLte) {
                    val id = reg.cellIdentity
                    liveTowerBox.addView(UiKit.kvRow(activity, "LTE CI / PCI / TAC", "${fmtMetric(id.ci)} / ${fmtMetric(id.pci)} / ${fmtMetric(id.tac)}"))
                    if (Build.VERSION.SDK_INT >= 24) liveTowerBox.addView(UiKit.kvRow(activity, "EARFCN", fmtMetric(id.earfcn)))
                } else if (reg is CellInfoWcdma) {
                    liveTowerBox.addView(UiKit.kvRow(activity, "3G CID / LAC", "${fmtMetric(reg.cellIdentity.cid)} / ${fmtMetric(reg.cellIdentity.lac)}"))
                } else if (reg is CellInfoGsm) {
                    liveTowerBox.addView(UiKit.kvRow(activity, "2G CID / LAC", "${fmtMetric(reg.cellIdentity.cid)} / ${fmtMetric(reg.cellIdentity.lac)}"))
                }
                liveTowerBox.addView(UiKit.kvRow(activity, "Neighbor Cells", "${max(0, (list?.size ?: 1) - 1)}"))
            }

            renderNetType()
            if (Build.VERSION.SDK_INT >= 28) {
                renderSignalStrength(try { tm.signalStrength ?: baseTm.signalStrength } catch (_: Throwable) { null })
            }

            // Register live TelephonyCallback (API 31+) for real-time 5G NSA/SA + dBm stream!
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    val cb = object : TelephonyCallback(),
                        TelephonyCallback.SignalStrengthsListener,
                        TelephonyCallback.DisplayInfoListener {
                        override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                            handler.post { renderSignalStrength(signalStrength) }
                        }
                        override fun onDisplayInfoChanged(displayInfo: TelephonyDisplayInfo) {
                            handler.post { renderNetType(displayInfo.overrideNetworkType) }
                        }
                    }
                    activeTelCallback = cb
                    tm.registerTelephonyCallback(activity.mainExecutor, cb)
                } catch (_: Throwable) {}
            }

            // Cell tower IDs (requires Location permission + Location ON)
            if (hasLocationPerm(activity) && isLocationServiceEnabled(activity)) {
                val cached = try { tm.allCellInfo?.takeIf { it.isNotEmpty() } ?: baseTm.allCellInfo } catch (_: Throwable) { null }
                renderCellList(cached)
                if (Build.VERSION.SDK_INT >= 29) {
                    try {
                        tm.requestCellInfoUpdate(activity.mainExecutor, object : TelephonyManager.CellInfoCallback() {
                            override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                                if (cellInfo.isNotEmpty()) handler.post { renderCellList(cellInfo) }
                            }
                        })
                    } catch (_: Throwable) {}
                }
            } else {
                renderCellList(null)
            }
        } catch (e: Throwable) {
            box.addView(UiKit.kvRow(activity, "Error", e.message ?: "Unavailable", UiKit.red()))
        }
    }

    private fun fmtMetric(v: Int): String = if (v == Int.MAX_VALUE || v == Int.MIN_VALUE) "N/A" else "$v"
    private fun fmtLong(v: Long): String = if (v == Long.MAX_VALUE || v == Long.MIN_VALUE) "N/A" else "$v"

    private fun isOnWifi(ctx: Context): Boolean {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            if (Build.VERSION.SDK_INT >= 23) {
                val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            } else {
                @Suppress("DEPRECATION")
                cm.activeNetworkInfo?.type == ConnectivityManager.TYPE_WIFI
            }
        } catch (_: Throwable) { false }
    }

    private fun runLanScan(activity: Activity, out: TextView, btn: TextView) {
        if (!isOnWifi(activity)) {
            // Even on 5G/Mobile data, show useful live link IP + DNS info instead of a dead error!
            val cm = activity.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val lp = if (Build.VERSION.SDK_INT >= 23) cm?.getLinkProperties(cm.activeNetwork) else null
            val iface = lp?.interfaceName ?: "cellular"
            val addrs = lp?.linkAddresses?.mapNotNull { it.address?.hostAddress }?.take(3)?.joinToString(", ") ?: "N/A"
            val dns = lp?.dnsServers?.mapNotNull { it.hostAddress }?.take(3)?.joinToString(", ") ?: "N/A"
            out.text = "Currently on Mobile Data (Not Wi-Fi LAN)\n• Interface: $iface\n• Device IP(s): $addrs\n• Carrier DNS: $dns\n\nConnect to Wi-Fi to run a full /24 LAN device sweep."
            out.setTextColor(UiKit.textPrimary(activity))
            return
        }
        val localIp = findLocalIpv4()
        if (localIp == null) {
            out.text = "No active local IPv4 address found on Wi-Fi."
            out.setTextColor(UiKit.amber())
            return
        }
        val prefix = localIp.substringBeforeLast(".")
        lanRunning.set(true)
        btn.text = "Stop LAN Scan"
        out.text = "Scanning $prefix.1 – $prefix.254 (this device: $localIp)..."
        out.setTextColor(UiKit.accentPrimary(activity))

        Thread {
            val found = CopyOnWriteArrayList<String>()
            val pool = Executors.newFixedThreadPool(24)
            val portsToCheck = intArrayOf(80, 443, 22, 5555)
            try {
                for (host in 1..254) {
                    if (!lanRunning.get()) break
                    val ip = "$prefix.$host"
                    pool.submit {
                        if (!lanRunning.get()) return@submit
                        try {
                            val t0 = System.currentTimeMillis()
                            val addr = InetAddress.getByName(ip)
                            var alive = addr.isReachable(280)
                            val openPorts = ArrayList<Int>()
                            for (p in portsToCheck) {
                                try {
                                    Socket().use { s ->
                                        s.connect(InetSocketAddress(ip, p), 140)
                                        alive = true
                                        openPorts.add(p)
                                    }
                                } catch (_: Throwable) {}
                            }
                            if (alive) {
                                val ms = max(1L, System.currentTimeMillis() - t0)
                                val tag = if (ip == localIp) " (This Phone)" else ""
                                val pStr = if (openPorts.isEmpty()) "" else "  [Ports: ${openPorts.joinToString(",")}]"
                                found.add(String.format(Locale.US, "• %s%s — %d ms%s", ip, tag, ms, pStr))
                                handler.post {
                                    out.text = "Found ${found.size} device(s) on $prefix.0/24:\n" + found.sorted().joinToString("\n")
                                    out.setTextColor(UiKit.textPrimary(activity))
                                }
                            }
                        } catch (_: Throwable) {}
                    }
                }
                pool.shutdown()
                pool.awaitTermination(12, TimeUnit.SECONDS)
                handler.post {
                    if (found.isEmpty()) {
                        out.text = "Scan complete on $prefix.0/24 — Only this device ($localIp) responded."
                    } else {
                        out.text = "Scan complete — ${found.size} active device(s) on $prefix.0/24:\n" + found.sorted().joinToString("\n")
                    }
                }
            } catch (e: Throwable) {
                handler.post { out.text = "LAN scan error: ${e.message}" }
            } finally {
                pool.shutdownNow()
                lanRunning.set(false)
                handler.post { btn.text = "Scan Local Network" }
            }
        }.start()
    }

    private fun findLocalIpv4(): String? {
        try {
            val en = NetworkInterface.getNetworkInterfaces() ?: return null
            while (en.hasMoreElements()) {
                val ni = en.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                val name = ni.name.lowercase(Locale.US)
                if (!name.startsWith("wlan") && !name.startsWith("wifi") && !name.startsWith("eth")) continue
                val addrs = ni.inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (a is Inet4Address && !a.isLoopbackAddress && a.isSiteLocalAddress) {
                        return a.hostAddress
                    }
                }
            }
        } catch (_: Throwable) {}
        return null
    }

    @SuppressLint("MissingPermission")
    private fun startGnssSkyplot(activity: Activity, skyplot: GnssSkyplotView, out: TextView) {
        if (!hasLocationPerm(activity)) {
            if (Build.VERSION.SDK_INT >= 23) activity.requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 203)
            out.text = "Grant Fine Location permission to view live GNSS satellites."
            out.setTextColor(UiKit.amber())
            return
        }
        if (!isLocationServiceEnabled(activity)) {
            out.text = "System Location (GPS) is OFF — Tap 'GPS' in the top card to enable it."
            out.setTextColor(UiKit.amber())
            return
        }
        // Stop only previous GNSS listener (keep cellular callback alive)
        try {
            if (Build.VERSION.SDK_INT >= 24 && activeGnssCallback != null) {
                activeLocMgr?.unregisterGnssStatusCallback(activeGnssCallback as GnssStatus.Callback)
            }
            if (activeLocListener != null) activeLocMgr?.removeUpdates(activeLocListener!!)
        } catch (_: Throwable) {}

        try {
            val lm = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (lm == null) { out.text = "Location service unavailable."; return }
            activeLocMgr = lm

            // Show immediate last-known location so indoors isn't blank
            val lastLoc = try {
                lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            } catch (_: Throwable) { null }

            var lastFixText = if (lastLoc != null) {
                String.format(Locale.US, "Last Fix: %.5f, %.5f (±%.0fm)", lastLoc.latitude, lastLoc.longitude, lastLoc.accuracy)
            } else {
                "Acquiring GPS/Network fix..."
            }

            val locListener = object : LocationListener {
                override fun onLocationChanged(loc: Location) {
                    lastFixText = String.format(
                        Locale.US,
                        "Live Fix: %.5f, %.5f  |  ±%.1fm  |  Alt: %.0fm  |  %.1f km/h",
                        loc.latitude, loc.longitude, loc.accuracy, loc.altitude, loc.speed * 3.6f
                    )
                    handler.post {
                        out.text = lastFixText
                        out.setTextColor(UiKit.textPrimary(activity))
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            }
            activeLocListener = locListener
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1500L, 0f, locListener, Looper.getMainLooper())
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000L, 0f, locListener, Looper.getMainLooper())
            }

            if (Build.VERSION.SDK_INT >= 24) {
                val cb = object : GnssStatus.Callback() {
                    override fun onSatelliteStatusChanged(status: GnssStatus) {
                        val sats = ArrayList<SatPoint>()
                        var used = 0
                        for (i in 0 until status.satelliteCount) {
                            val inFix = status.usedInFix(i)
                            if (inFix) used++
                            sats.add(SatPoint(
                                status.getAzimuthDegrees(i),
                                status.getElevationDegrees(i),
                                status.getCn0DbHz(i),
                                status.getConstellationType(i),
                                inFix
                            ))
                        }
                        handler.post {
                            skyplot.setSatellites(sats)
                            out.text = "Satellites Visible: ${sats.size}  |  Used in Fix: $used\n$lastFixText"
                            out.setTextColor(UiKit.textPrimary(activity))
                        }
                    }
                }
                activeGnssCallback = cb
                if (Build.VERSION.SDK_INT >= 30) {
                    lm.registerGnssStatusCallback(activity.mainExecutor, cb)
                } else {
                    @Suppress("DEPRECATION")
                    lm.registerGnssStatusCallback(cb, handler)
                }
                out.text = "GNSS active — listening for satellites...\n$lastFixText"
                out.setTextColor(UiKit.accentPrimary(activity))
            } else {
                out.text = "GNSS Skyplot requires Android 7.0+ (API 24).\n$lastFixText"
            }
        } catch (e: Throwable) {
            out.text = "GNSS error: ${e.message}"
        }
    }

    private data class SatPoint(val az: Float, val el: Float, val cn0: Float, val type: Int, val used: Boolean)

    private class WifiChannelChartView(ctx: Context) : View(ctx) {
        private var counts = IntArray(15)
        private var peaks = IntArray(15) { -100 }
        private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.textSecondary(ctx)
            textSize = UiKit.dp(ctx, 9).toFloat()
            textAlign = Paint.Align.CENTER
        }
        fun setData(c: IntArray, p: IntArray) { counts = c; peaks = p; invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val baseH = h - UiKit.dp(context, 18)
            val slot = w / 13f
            for (ch in 1..13) {
                val x = (ch - 1) * slot
                val c = counts[ch]
                val col = when {
                    c == 0 -> UiKit.dividerColor(context)
                    c <= 2 -> UiKit.green()
                    c <= 4 -> UiKit.amber()
                    else -> UiKit.red()
                }
                val norm = if (c == 0) 0.08f else ((peaks[ch] + 100f) / 70f).coerceIn(0.2f, 1f)
                val bh = baseH * norm
                barPaint.color = col
                canvas.drawRoundRect(RectF(x + 4f, baseH - bh, x + slot - 4f, baseH), 6f, 6f, barPaint)
                canvas.drawText("$ch", x + slot / 2f, h - 4f, txtPaint)
                if (c > 0) canvas.drawText("$c", x + slot / 2f, max(18f, baseH - bh - 4f), txtPaint)
            }
        }
    }

    private class GnssSkyplotView(ctx: Context) : View(ctx) {
        private var sats: List<SatPoint> = emptyList()
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = UiKit.borderColor(ctx)
            strokeWidth = 2f
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = UiKit.textSecondary(ctx)
            textSize = UiKit.dp(ctx, 10).toFloat()
            textAlign = Paint.Align.CENTER
        }
        fun setSatellites(list: List<SatPoint>) { sats = list; invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = min(cx, cy) - UiKit.dp(context, 16)
            if (r <= 10f) return
            canvas.drawCircle(cx, cy, r, ringPaint)
            canvas.drawCircle(cx, cy, r * 0.66f, ringPaint)
            canvas.drawCircle(cx, cy, r * 0.33f, ringPaint)
            canvas.drawLine(cx - r, cy, cx + r, cy, ringPaint)
            canvas.drawLine(cx, cy - r, cx, cy + r, ringPaint)
            canvas.drawText("N", cx, cy - r - 4f, lblPaint)
            canvas.drawText("S", cx, cy + r + UiKit.dp(context, 11), lblPaint)
            canvas.drawText("W", cx - r - UiKit.dp(context, 9), cy + 4f, lblPaint)
            canvas.drawText("E", cx + r + UiKit.dp(context, 9), cy + 4f, lblPaint)

            for (s in sats) {
                val dist = r * ((90f - s.el.coerceIn(0f, 90f)) / 90f)
                val rad = Math.toRadians(s.az.toDouble())
                val px = cx + (dist * sin(rad)).toFloat()
                val py = cy - (dist * cos(rad)).toFloat()
                dotPaint.color = if (s.used) UiKit.green() else if (s.cn0 > 20f) UiKit.amber() else UiKit.accentSecondary(context)
                canvas.drawCircle(px, py, UiKit.dp(context, if (s.used) 5 else 3).toFloat(), dotPaint)
            }
        }
    }
}
