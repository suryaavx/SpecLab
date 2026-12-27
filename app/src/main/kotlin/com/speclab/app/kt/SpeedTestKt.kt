package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLSocketFactory
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object SpeedTestKt {

    private val running = AtomicBoolean(false)
    private val cancelled = AtomicBoolean(false)
    private val curveLock = Any()

    // Payload profile: 0=Quick (8MB), 1=Standard (20MB), 2=Heavy (40MB)
    @Volatile private var payloadMode = 1

    // Latest measured values preserved across tab switches (volatile for thread safety)
    @Volatile private var lastDownMbps = 0.0
    @Volatile private var lastPeakDownMbps = 0.0
    @Volatile private var lastUpMbps = 0.0
    @Volatile private var lastPeakUpMbps = 0.0
    @Volatile private var lastPingAvg = 0.0
    @Volatile private var lastPingMin = 0.0
    @Volatile private var lastPingMax = 0.0
    @Volatile private var lastLoadedPing = 0.0
    @Volatile private var lastJitter = 0.0
    @Volatile private var lastLossPct = 0.0
    @Volatile private var lastDnsMs = 0.0
    @Volatile private var lastTlsMs = 0.0
    @Volatile private var lastDataMb = 0.0
    @Volatile private var lastDurationSec = 0.0
    @Volatile private var lastIsp = "Tap Start to detect"
    @Volatile private var lastAsn = "—"
    @Volatile private var lastPublicIp = "—"
    @Volatile private var lastServerLoc = "Cloudflare Edge"
    @Volatile private var lastCfPing = "—"
    @Volatile private var lastGooglePing = "—"
    @Volatile private var lastQuad9Ping = "—"
    @Volatile private var lastOpenDnsPing = "—"
    @Volatile private var lastPhase = "READY"
    @Volatile private var liveGaugeMbps = 0.0
    private val downCurve = ArrayList<Float>()
    private val upCurve = ArrayList<Float>()

    private const val HIST_KEY = "speclab_speed_history"

    private fun safeNum(v: Double): Double = if (v.isFinite() && v >= 0.0) v else 0.0

    @JvmStatic
    fun buildSpeedTestView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.adaptColor(activity, UiKit.green())
        val amber = UiKit.adaptColor(activity, UiKit.amber())
        val red = UiKit.red()

        val safeMode = UiKit.prefs(activity).getBoolean("privacy_safe_mode", false)
        val dashContainer = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(dashContainer)

        // Cache static network/IP info & history so 300ms ticks never stall the UI thread
        var cachedLocalIp = getLocalIpInfo()
        var cachedNetSummary = getActiveNetworkSummary(activity)
        var cachedHistory = loadHistory(activity)
        val lastDrawMs = AtomicLong(0L)

        fun renderDashboard(refreshStatic: Boolean = false) {
            if (!UiKit.isActivityAlive(activity)) return
            if (refreshStatic) {
                cachedLocalIp = getLocalIpInfo()
                cachedNetSummary = getActiveNetworkSummary(activity)
                cachedHistory = loadHistory(activity)
            }
            dashContainer.removeAllViews()

            val dnSnap: List<Float>
            val upSnap: List<Float>
            synchronized(curveLock) {
                dnSnap = ArrayList(downCurve)
                upSnap = ArrayList(upCurve)
            }

            val downMbps = safeNum(lastDownMbps)
            val peakDownMbps = safeNum(lastPeakDownMbps)
            val upMbps = safeNum(lastUpMbps)
            val peakUpMbps = safeNum(lastPeakUpMbps)
            val gaugeMbps = safeNum(liveGaugeMbps)
            val pingAvg = safeNum(lastPingAvg)
            val pingMin = safeNum(lastPingMin)
            val pingMax = safeNum(lastPingMax)
            val loadedPing = safeNum(lastLoadedPing)
            val jitter = safeNum(lastJitter)
            val lossPct = safeNum(lastLossPct)

            // 1. Live Speedometer & Throughput Graph Card
            val hero = UiKit.card(activity, accent)
            hero.addView(UiKit.cardTitle(activity, "NETWORK SPEED TEST  •  $lastPhase", accent))

            // Payload size selector pills
            val modeLabels = arrayOf("Quick (8 MB)", "Standard (20 MB)", "Heavy (40 MB)")
            val modeRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = UiKit.dp(activity, 8)
                }
            }
            for (mIdx in modeLabels.indices) {
                val sel = payloadMode == mIdx
                val pill = TextView(activity).apply {
                    text = modeLabels[mIdx]
                    textSize = 11f
                    gravity = Gravity.CENTER
                    typeface = if (sel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    setTextColor(if (sel) (if (UiKit.isLight(activity)) Color.WHITE else Color.parseColor("#080C16")) else UiKit.textPrimary(activity))
                    setPadding(UiKit.dp(activity, 8), UiKit.dp(activity, 6), UiKit.dp(activity, 8), UiKit.dp(activity, 6))
                    background = UiKit.roundedRect(if (sel) accent else UiKit.tileColor(activity), if (sel) accent else UiKit.borderColor(activity), 12, 1, activity)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (mIdx < 2) rightMargin = UiKit.dp(activity, 6)
                    }
                    setOnClickListener {
                        if (!running.get()) {
                            payloadMode = mIdx
                            renderDashboard(false)
                        }
                    }
                }
                modeRow.addView(pill)
            }
            hero.addView(modeRow)

            // Radial Gauge
            val maxScale = when {
                gaugeMbps > 500 -> 1000f
                gaugeMbps > 200 -> 500f
                gaugeMbps > 100 -> 250f
                else -> 120f
            }
            val gaugePct = min(100f, ((gaugeMbps / maxScale) * 100.0).toFloat()).coerceIn(0f, 100f)
            val gaugeCol = when (lastPhase) {
                "DOWNLOAD" -> accent
                "UPLOAD" -> green
                "PING & JITTER", "DNS & TLS" -> amber
                else -> accent
            }
            val gaugeVal = String.format(Locale.US, "%.1f", gaugeMbps)
            val gaugeSub = when (lastPhase) {
                "UPLOAD" -> "UPLOAD Mbps"
                "DOWNLOAD" -> "DOWNLOAD Mbps"
                else -> "SPEED Mbps"
            }
            val gauge = UiKit.RadialGaugeView(activity, gaugePct, gaugeVal, gaugeSub, gaugeCol).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 136))
            }
            hero.addView(gauge)

            // Live Throughput vs Time Graph (using thread-safe snapshots)
            if (dnSnap.size >= 2 || upSnap.size >= 2) {
                val maxDn = dnSnap.filter { it.isFinite() }.maxOrNull() ?: 10f
                val maxUp = upSnap.filter { it.isFinite() }.maxOrNull() ?: 10f
                val peak = maxOf(maxDn, maxUp, 10f) * 1.15f
                val estSec = maxOf(dnSnap.size, upSnap.size) * 0.45
                val g = UiKit.TelemetryGraphView(activity).apply {
                    setLabels(
                        String.format(Locale.US, "Upload (%.1f Mbps)", upMbps),
                        String.format(Locale.US, "Download (%.1f Mbps)", downMbps)
                    )
                    setUnits(" Mbps", " Mbps")
                    setClampBounds(0f, peak, 0f, peak)
                    setXLabels("0.0s", String.format(Locale.US, "%.1fs", estSec / 2.0), String.format(Locale.US, "%.1fs", estSec))
                    setAnimateReveal(!running.get())
                    val upData = if (upSnap.size >= 2) upSnap else listOf(0f, 0f)
                    val dnData = if (dnSnap.size >= 2) dnSnap else listOf(0f, 0f)
                    setHistory(upData, dnData)
                    val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 168))
                    lp.topMargin = UiKit.dp(activity, 4)
                    lp.bottomMargin = UiKit.dp(activity, 6)
                    layoutParams = lp
                }
                hero.addView(g)
            }

            // 4 Core KPI Tiles
            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Download", String.format(Locale.US, "%.1f Mbps", downMbps), accent),
                UiKit.kpiTile(activity, "Upload", String.format(Locale.US, "%.1f Mbps", upMbps), green)
            ))
            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Idle / Loaded Ping",
                    if (pingAvg > 0) String.format(Locale.US, "%.0f / %.0f ms", pingAvg, if (loadedPing > 0) loadedPing else pingAvg) else "—",
                    if (pingAvg in 0.1..45.0) green else if (pingAvg <= 90.0) amber else red),
                UiKit.kpiTile(activity, "Jitter / Loss",
                    String.format(Locale.US, "%.1f ms • %.0f%%", jitter, lossPct),
                    if (lossPct == 0.0 && jitter <= 15.0) green else amber)
            ))

            // Start / Stop & Copy Buttons
            hero.addView(UiKit.buttonRow(activity,
                UiKit.neonButton(activity, if (running.get()) "Stop Test" else "Start Speed Test",
                    if (running.get()) red else accent) {
                    if (running.get()) {
                        cancelled.set(true)
                        lastPhase = "STOPPING..."
                        renderDashboard(false)
                    } else {
                        startSpeedTest(activity.applicationContext) { forceRefresh ->
                            val now = System.currentTimeMillis()
                            if (!forceRefresh && now - lastDrawMs.get() < 300L) return@startSpeedTest
                            lastDrawMs.set(now)
                            activity.runOnUiThread {
                                if (UiKit.isActivityAlive(activity) && dashContainer.isAttachedToWindow) {
                                    renderDashboard(forceRefresh)
                                }
                            }
                        }
                    }
                },
                UiKit.neonButton(activity, "Copy Report", sec) {
                    val rep = buildTextReport(activity, safeMode)
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("SpecLab Speed Test", rep))
                    Toast.makeText(activity, "Speed test report copied", Toast.LENGTH_SHORT).show()
                }
            ))
            dashContainer.addView(hero)

            // 2. Detailed Metrics, Bufferbloat & Transfer ETA Card
            val detCard = UiKit.card(activity, sec)
            detCard.addView(UiKit.cardTitle(activity, "THROUGHPUT, BUFFERBLOAT & TRANSFER ETA", sec))
            detCard.addView(UiKit.kvRow(activity, "Download (Avg / Peak)",
                String.format(Locale.US, "%.2f / %.2f Mbps (%.2f MB/s)", downMbps, peakDownMbps, downMbps / 8.0), accent))
            detCard.addView(UiKit.kvRow(activity, "Upload (Avg / Peak)",
                String.format(Locale.US, "%.2f / %.2f Mbps (%.2f MB/s)", upMbps, peakUpMbps, upMbps / 8.0), green))
            detCard.addView(UiKit.kvRow(activity, "Idle Ping (Min/Avg/Max)",
                if (pingAvg > 0) String.format(Locale.US, "%.1f / %.1f / %.1f ms", pingMin, pingAvg, pingMax) else "—"))

            val bloatDelta = if (loadedPing > 0 && pingAvg > 0) max(0.0, loadedPing - pingAvg) else -1.0
            val bloatGrade = when {
                bloatDelta < 0 -> Pair("Run test to measure", UiKit.textSecondary(activity))
                bloatDelta <= 10.0 -> Pair(String.format(Locale.US, "Grade A+ (+%.0f ms)", bloatDelta), green)
                bloatDelta <= 30.0 -> Pair(String.format(Locale.US, "Grade A (+%.0f ms)", bloatDelta), green)
                bloatDelta <= 65.0 -> Pair(String.format(Locale.US, "Grade B (+%.0f ms)", bloatDelta), amber)
                bloatDelta <= 120.0 -> Pair(String.format(Locale.US, "Grade C (+%.0f ms)", bloatDelta), amber)
                else -> Pair(String.format(Locale.US, "Grade D (+%.0f ms)", bloatDelta), red)
            }
            detCard.addView(UiKit.kvRow(activity, "Loaded Latency (Bloat)", bloatGrade.first, bloatGrade.second))
            detCard.addView(UiKit.kvRow(activity, "DNS / TLS Handshake",
                if (lastDnsMs > 0 || lastTlsMs > 0) String.format(Locale.US, "%.1f ms DNS  •  %.1f ms TLS", safeNum(lastDnsMs), safeNum(lastTlsMs)) else "—"))
            detCard.addView(UiKit.kvRow(activity, "Jitter / Packet Loss",
                if (pingAvg > 0) String.format(Locale.US, "%.2f ms  •  %.1f%% loss", jitter, lossPct) else "—"))
            detCard.addView(UiKit.kvRow(activity, "1 GB Download ETA", formatEta(downMbps)))
            detCard.addView(UiKit.kvRow(activity, "1 GB Upload ETA", formatEta(upMbps)))
            detCard.addView(UiKit.kvRow(activity, "Data Used / Duration",
                if (lastDataMb > 0) String.format(Locale.US, "%.2f MB  •  %.1f s", safeNum(lastDataMb), safeNum(lastDurationSec)) else "—"))

            val streamGrade = when {
                downMbps >= 50 -> Pair("4K HDR / 8K Ready", green)
                downMbps >= 25 -> Pair("4K UHD Ready", green)
                downMbps >= 10 -> Pair("1080p HD Smooth", amber)
                downMbps > 0 -> Pair("SD / Basic Only", red)
                else -> Pair("Run test to rate", UiKit.textSecondary(activity))
            }
            val gameGrade = when {
                pingAvg <= 0 -> Pair("Run test to rate", UiKit.textSecondary(activity))
                pingAvg <= 35 && jitter <= 10 && lossPct == 0.0 -> Pair("Low Latency", green)
                pingAvg <= 70 && lossPct <= 2.0 -> Pair("Good for Gaming", amber)
                else -> Pair("High Latency", red)
            }
            val callGrade = when {
                upMbps <= 0 -> Pair("Run test to rate", UiKit.textSecondary(activity))
                upMbps >= 10 && jitter <= 20 -> Pair("HD Video Calls", green)
                upMbps >= 3 -> Pair("Standard Video Calls", amber)
                else -> Pair("Audio-Only Recommended", red)
            }
            detCard.addView(UiKit.kvRow(activity, "Video Streaming", streamGrade.first, streamGrade.second))
            detCard.addView(UiKit.kvRow(activity, "Online Gaming", gameGrade.first, gameGrade.second))
            detCard.addView(UiKit.kvRow(activity, "Video Calls", callGrade.first, callGrade.second))
            dashContainer.addView(detCard)

            // 3. Connection, ISP & Multi-DNS Latency Card
            val netCard = UiKit.card(activity, accent)
            netCard.addView(UiKit.cardTitle(activity, "CONNECTION, ISP & DNS LATENCY", accent))
            val (localIp, hasIpv6) = cachedLocalIp
            netCard.addView(UiKit.kvRow(activity, "Active Network", cachedNetSummary, accent))
            netCard.addView(UiKit.kvRow(activity, "Local IPv4 / IPv6", "${if (safeMode) "••••••" else localIp}  •  IPv6 ${if (hasIpv6) "Active" else "None"}"))
            netCard.addView(UiKit.kvRow(activity, "ISP / ASN", "$lastIsp ($lastAsn)"))
            netCard.addView(UiKit.kvRow(activity, "Public IP", if (safeMode && lastPublicIp != "—") "•••••• (Hidden)" else lastPublicIp))
            netCard.addView(UiKit.kvRow(activity, "Test Server Edge", lastServerLoc))
            netCard.addView(UiKit.kvRow(activity, "Cloudflare (1.1.1.1)", lastCfPing, green))
            netCard.addView(UiKit.kvRow(activity, "Google DNS (8.8.8.8)", lastGooglePing, accent))
            netCard.addView(UiKit.kvRow(activity, "Quad9 (9.9.9.9)", lastQuad9Ping, sec))
            netCard.addView(UiKit.kvRow(activity, "OpenDNS (208.67.222.222)", lastOpenDnsPing))
            dashContainer.addView(netCard)

            // 4. Speed Test History Card
            val histCard = UiKit.card(activity, green)
            histCard.addView(UiKit.cardTitle(activity, "SPEED TEST HISTORY", green))
            val hist = cachedHistory
            if (hist.length() == 0) {
                histCard.addView(UiKit.kvRow(activity, "Saved Runs", "No speed tests recorded yet"))
            } else {
                val count = min(8, hist.length())
                for (i in 0 until count) {
                    val o = hist.optJSONObject(i) ?: continue
                    val k = "${o.optString("time")} (${o.optString("net")})"
                    val v = String.format(Locale.US, "↓%.1f  ↑%.1f Mbps  •  %.0fms",
                        o.optDouble("down", 0.0), o.optDouble("up", 0.0), o.optDouble("ping", 0.0))
                    histCard.addView(UiKit.kvRow(activity, k, v))
                }
                histCard.addView(UiKit.buttonRow(activity,
                    UiKit.neonButton(activity, "Clear History", red) {
                        UiKit.prefs(activity).edit().remove(HIST_KEY).apply()
                        renderDashboard(true)
                    }
                ))
            }
            dashContainer.addView(histCard)
        }

        renderDashboard(true)
        return root
    }

    private fun startSpeedTest(ctx: Context, onUpdate: (forceRefresh: Boolean) -> Unit) {
        if (!running.compareAndSet(false, true)) return
        cancelled.set(false)
        synchronized(curveLock) {
            downCurve.clear()
            upCurve.clear()
        }
        lastDownMbps = 0.0
        lastPeakDownMbps = 0.0
        lastUpMbps = 0.0
        lastPeakUpMbps = 0.0
        lastPingAvg = 0.0
        lastPingMin = 0.0
        lastPingMax = 0.0
        lastLoadedPing = 0.0
        lastJitter = 0.0
        lastLossPct = 0.0
        lastDnsMs = 0.0
        lastTlsMs = 0.0
        lastDataMb = 0.0
        liveGaugeMbps = 0.0
        lastPhase = "DNS & TLS"
        onUpdate(true)

        Thread {
            val tStartAll = System.nanoTime()
            var totalBytes = 0L
            try {
                // Step 0: DNS lookup, TLS handshake, ISP info & 4-way DNS TCP ping
                measureDnsAndTls()
                fetchIspInfo()
                lastCfPing = tcpPing("1.1.1.1", 443)
                lastGooglePing = tcpPing("8.8.8.8", 443)
                lastQuad9Ping = tcpPing("9.9.9.9", 443)
                lastOpenDnsPing = tcpPing("208.67.222.222", 443)
                onUpdate(true)

                // Step 1: Idle Ping, Jitter & Packet Loss (8 probes)
                if (!cancelled.get()) {
                    lastPhase = "PING & JITTER"
                    onUpdate(true)
                    val rtts = ArrayList<Double>()
                    val totalProbes = 8
                    var failed = 0
                    for (i in 0 until totalProbes) {
                        if (cancelled.get()) break
                        val rtt = httpPing("https://speed.cloudflare.com/__down?bytes=0")
                            ?: httpPing("https://www.google.com/generate_204")
                        if (rtt != null && rtt.isFinite()) rtts.add(rtt) else failed++
                        if (rtts.isNotEmpty()) {
                            lastPingMin = rtts.minOrNull() ?: 0.0
                            lastPingMax = rtts.maxOrNull() ?: 0.0
                            lastPingAvg = rtts.average()
                            lastJitter = computeJitter(rtts)
                            lastLossPct = (failed * 100.0) / (i + 1)
                            onUpdate(false)
                        }
                        try { Thread.sleep(60) } catch (_: InterruptedException) { break }
                    }
                }

                // Step 2: Multi-stream Download Speed Test + Loaded Latency probe
                if (!cancelled.get()) {
                    lastPhase = "DOWNLOAD"
                    onUpdate(true)
                    val dlBytes = AtomicLong(0L)
                    val dlStart = System.nanoTime()
                    val streams = 3
                    val pool = Executors.newFixedThreadPool(streams + 1)
                    val latch = CountDownLatch(streams)
                    val dlDone = AtomicBoolean(false)

                    val perStreamBytes = when (payloadMode) {
                        0 -> 4_000_000
                        2 -> 25_000_000
                        else -> 12_000_000
                    }
                    val maxDlSec = when (payloadMode) {
                        0 -> 3.8
                        2 -> 8.0
                        else -> 5.5
                    }

                    val loadedRtts = ArrayList<Double>()
                    pool.execute {
                        try {
                            Thread.sleep(700)
                            for (p in 0 until 4) {
                                if (cancelled.get() || dlDone.get()) break
                                val r = httpPing("https://speed.cloudflare.com/__down?bytes=0")
                                if (r != null && r.isFinite()) {
                                    synchronized(loadedRtts) {
                                        loadedRtts.add(r)
                                        lastLoadedPing = loadedRtts.average()
                                    }
                                }
                                Thread.sleep(500)
                            }
                        } catch (_: Throwable) {}
                    }

                    for (s in 0 until streams) {
                        pool.execute {
                            var conn: HttpURLConnection? = null
                            try {
                                conn = (URL("https://speed.cloudflare.com/__down?bytes=$perStreamBytes").openConnection() as HttpURLConnection).apply {
                                    connectTimeout = 6000
                                    readTimeout = 6000
                                    useCaches = false
                                    setRequestProperty("Cache-Control", "no-cache")
                                    setRequestProperty("User-Agent", "SpecLab-SpeedTest/2.2")
                                }
                                val c = conn ?: return@execute
                                c.connect()
                                val buf = ByteArray(32768)
                                BufferedInputStream(c.inputStream).use { ins ->
                                    while (!cancelled.get() && !dlDone.get()) {
                                        val n = ins.read(buf)
                                        if (n <= 0) break
                                        dlBytes.addAndGet(n.toLong())
                                        if ((System.nanoTime() - dlStart) / 1e9 > maxDlSec) break
                                    }
                                }
                            } catch (_: Throwable) {
                            } finally {
                                try { conn?.disconnect() } catch (_: Throwable) {}
                                latch.countDown()
                            }
                        }
                    }

                    var prevBytes = 0L
                    var prevTime = dlStart
                    while (latch.count > 0 && !cancelled.get()) {
                        try { Thread.sleep(250) } catch (_: InterruptedException) { break }
                        val now = System.nanoTime()
                        val curBytes = dlBytes.get()
                        val dt = (now - prevTime) / 1e9
                        val totalDt = (now - dlStart) / 1e9
                        if (dt > 0.05) {
                            val instMbps = safeNum(((curBytes - prevBytes) * 8.0) / (dt * 1_000_000.0))
                            val avgMbps = safeNum((curBytes * 8.0) / (totalDt.coerceAtLeast(0.1) * 1_000_000.0))
                            liveGaugeMbps = if (instMbps > 0.1) instMbps else avgMbps
                            lastPeakDownMbps = max(lastPeakDownMbps, liveGaugeMbps)
                            lastDownMbps = avgMbps
                            synchronized(curveLock) {
                                downCurve.add(liveGaugeMbps.toFloat())
                            }
                            onUpdate(false)
                        }
                        prevBytes = curBytes
                        prevTime = now
                        if (totalDt > maxDlSec + 0.3) {
                            dlDone.set(true)
                            break
                        }
                    }
                    dlDone.set(true)
                    try { pool.shutdownNow() } catch (_: Throwable) {}
                    totalBytes += dlBytes.get()
                    val finalDt = ((System.nanoTime() - dlStart) / 1e9).coerceAtLeast(0.2)
                    lastDownMbps = safeNum((dlBytes.get() * 8.0) / (finalDt * 1_000_000.0))
                    lastPeakDownMbps = max(lastPeakDownMbps, lastDownMbps)
                    liveGaugeMbps = lastDownMbps
                    onUpdate(true)
                }

                // Step 3: Upload Speed Test
                if (!cancelled.get()) {
                    lastPhase = "UPLOAD"
                    onUpdate(true)
                    val upBytes = AtomicLong(0L)
                    val upStart = System.nanoTime()
                    val chunk = ByteArray(16384) { (it * 31 and 0xFF).toByte() }
                    var prevBytes = 0L
                    var prevTime = upStart
                    val maxUpSec = when (payloadMode) {
                        0 -> 3.0
                        2 -> 6.5
                        else -> 4.5
                    }

                    while (!cancelled.get() && (System.nanoTime() - upStart) / 1e9 < maxUpSec) {
                        val batchSize = 512 * 1024
                        var conn: HttpURLConnection? = null
                        try {
                            conn = (URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection).apply {
                                requestMethod = "POST"
                                doOutput = true
                                connectTimeout = 5000
                                readTimeout = 5000
                                setFixedLengthStreamingMode(batchSize)
                                setRequestProperty("Content-Type", "application/octet-stream")
                                setRequestProperty("User-Agent", "SpecLab-SpeedTest/2.2")
                            }
                            val c = conn ?: break
                            var sent = 0
                            c.outputStream.use { os: OutputStream ->
                                while (sent < batchSize && !cancelled.get()) {
                                    val w = min(chunk.size, batchSize - sent)
                                    os.write(chunk, 0, w)
                                    sent += w
                                    upBytes.addAndGet(w.toLong())
                                    val now = System.nanoTime()
                                    val dt = (now - prevTime) / 1e9
                                    if (dt >= 0.25) {
                                        val cur = upBytes.get()
                                        val totalDt = ((now - upStart) / 1e9).coerceAtLeast(0.1)
                                        val inst = safeNum(((cur - prevBytes) * 8.0) / (dt * 1_000_000.0))
                                        lastUpMbps = safeNum((cur * 8.0) / (totalDt * 1_000_000.0))
                                        liveGaugeMbps = if (inst > 0.1) inst else lastUpMbps
                                        lastPeakUpMbps = max(lastPeakUpMbps, liveGaugeMbps)
                                        synchronized(curveLock) {
                                            upCurve.add(liveGaugeMbps.toFloat())
                                        }
                                        prevBytes = cur
                                        prevTime = now
                                        onUpdate(false)
                                    }
                                }
                                os.flush()
                            }
                            try { c.responseCode } catch (_: Throwable) {}
                        } catch (_: Throwable) {
                            break
                        } finally {
                            try { conn?.disconnect() } catch (_: Throwable) {}
                        }
                    }
                    totalBytes += upBytes.get()
                    val finalUpDt = ((System.nanoTime() - upStart) / 1e9).coerceAtLeast(0.2)
                    lastUpMbps = safeNum((upBytes.get() * 8.0) / (finalUpDt * 1_000_000.0))
                    lastPeakUpMbps = max(lastPeakUpMbps, lastUpMbps)
                    liveGaugeMbps = lastDownMbps
                }

                lastDataMb = safeNum(totalBytes / (1024.0 * 1024.0))
                lastDurationSec = safeNum((System.nanoTime() - tStartAll) / 1e9)
                lastPhase = if (cancelled.get()) "CANCELLED" else "COMPLETE"
                if (!cancelled.get() && (lastDownMbps > 0 || lastPingAvg > 0)) {
                    saveHistory(ctx)
                }
            } catch (_: Throwable) {
                lastPhase = "OFFLINE / ERROR"
            } finally {
                running.set(false)
                onUpdate(true)
            }
        }.start()
    }

    private fun measureDnsAndTls() {
        try {
            val t0 = System.nanoTime()
            val addr = InetAddress.getByName("speed.cloudflare.com")
            lastDnsMs = safeNum((System.nanoTime() - t0) / 1e6)

            val t1 = System.nanoTime()
            val factory = SSLSocketFactory.getDefault()
            (factory.createSocket() as javax.net.ssl.SSLSocket).use { ssl ->
                ssl.connect(InetSocketAddress(addr, 443), 3000)
                ssl.soTimeout = 3000
                ssl.startHandshake()
            }
            lastTlsMs = safeNum((System.nanoTime() - t1) / 1e6)
        } catch (_: Throwable) {}
    }

    private fun formatEta(mbps: Double): String {
        if (!mbps.isFinite() || mbps <= 0.05) return "—"
        val secs = (1024.0 * 8.0) / mbps
        return when {
            secs < 60 -> String.format(Locale.US, "~%.0f sec", secs)
            secs < 3600 -> String.format(Locale.US, "~%.1f min", secs / 60.0)
            else -> String.format(Locale.US, "~%.1f hr", secs / 3600.0)
        }
    }

    private fun getLocalIpInfo(): Pair<String, Boolean> {
        var v4 = "Unavailable"
        var hasV6 = false
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return Pair(v4, hasV6)
            while (ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (a is Inet4Address && !a.isLoopbackAddress && v4 == "Unavailable") {
                        v4 = a.hostAddress ?: "Unavailable"
                    } else if (a is Inet6Address && !a.isLoopbackAddress && !a.isLinkLocalAddress) {
                        hasV6 = true
                    }
                }
            }
        } catch (_: Throwable) {}
        return Pair(v4, hasV6)
    }

    private fun httpPing(urlStr: String): Double? {
        var conn: HttpURLConnection? = null
        return try {
            val t0 = System.nanoTime()
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
                useCaches = false
                requestMethod = "HEAD"
            }
            val code = conn.responseCode
            val dtMs = (System.nanoTime() - t0) / 1e6
            if (code in 200..399) dtMs else null
        } catch (_: Throwable) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun tcpPing(host: String, port: Int): String = try {
        val t0 = System.nanoTime()
        Socket().use { s ->
            s.connect(InetSocketAddress(host, port), 2500)
        }
        String.format(Locale.US, "%.1f ms", (System.nanoTime() - t0) / 1e6)
    } catch (_: Throwable) { "Timeout" }

    private fun fetchIspInfo() {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("https://ipwho.is/").openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 3500
            }
            val txt = conn.inputStream.bufferedReader().use { it.readText() }
            val j = JSONObject(txt)
            if (j.optBoolean("success", false)) {
                lastPublicIp = j.optString("ip", "—")
                val connObj = j.optJSONObject("connection")
                val isp = connObj?.optString("isp", "") ?: ""
                val org = connObj?.optString("org", "") ?: ""
                val asn = connObj?.optInt("asn", 0) ?: 0
                lastIsp = isp.ifEmpty { org.ifEmpty { "Detected" } }
                lastAsn = if (asn > 0) "AS$asn" else "—"
                val city = j.optString("city", "")
                val country = j.optString("country_code", "")
                if (city.isNotEmpty()) lastServerLoc = "Cloudflare Edge ($city, $country)"
            }
        } catch (_: Throwable) {
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun computeJitter(rtts: List<Double>): Double {
        if (rtts.size < 2) return 0.0
        var sum = 0.0
        for (i in 1 until rtts.size) sum += abs(rtts[i] - rtts[i - 1])
        return safeNum(sum / (rtts.size - 1))
    }

    private fun getActiveNetworkSummary(ctx: Context): String {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "Unknown"
        if (Build.VERSION.SDK_INT >= 23) {
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "Offline"
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                val wi = try { wm?.connectionInfo } catch (_: Throwable) { null }
                val spd = wi?.linkSpeed ?: 0
                val freq = wi?.frequency ?: 0
                val band = when {
                    freq >= 5900 -> "6 GHz"
                    freq >= 4900 -> "5 GHz"
                    freq >= 2400 -> "2.4 GHz"
                    else -> ""
                }
                return if (spd > 0) "Wi-Fi $band ($spd Mbps link)" else "Wi-Fi"
            }
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "Cellular Mobile Data"
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet"
        }
        return "Connected"
    }

    private fun saveHistory(ctx: Context) {
        try {
            val arr = loadHistory(ctx)
            val entry = JSONObject().apply {
                put("time", SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date()))
                put("net", getActiveNetworkSummary(ctx).substringBefore(" ("))
                put("down", safeNum(lastDownMbps))
                put("up", safeNum(lastUpMbps))
                put("ping", safeNum(lastPingAvg))
                put("jitter", safeNum(lastJitter))
            }
            val next = JSONArray()
            next.put(entry)
            for (i in 0 until min(9, arr.length())) next.put(arr.get(i))
            UiKit.prefs(ctx).edit().putString(HIST_KEY, next.toString()).apply()
        } catch (_: Throwable) {}
    }

    private fun loadHistory(ctx: Context): JSONArray = try {
        val raw = UiKit.prefs(ctx).getString(HIST_KEY, "[]") ?: "[]"
        JSONArray(raw)
    } catch (_: Throwable) { JSONArray() }

    private fun buildTextReport(ctx: Context, safeMode: Boolean): String {
        return """
            SpecLab Speed Test Report
            =========================
            Network   : ${getActiveNetworkSummary(ctx)}
            ISP / ASN : $lastIsp ($lastAsn)
            Public IP : ${if (safeMode) "Hidden (Privacy Safe Mode)" else lastPublicIp}
            Download  : ${String.format(Locale.US, "%.2f Mbps avg / %.2f Mbps peak (%.2f MB/s)", safeNum(lastDownMbps), safeNum(lastPeakDownMbps), safeNum(lastDownMbps) / 8.0)}
            Upload    : ${String.format(Locale.US, "%.2f Mbps avg / %.2f Mbps peak (%.2f MB/s)", safeNum(lastUpMbps), safeNum(lastPeakUpMbps), safeNum(lastUpMbps) / 8.0)}
            Idle Ping : ${String.format(Locale.US, "Min %.1f / Avg %.1f / Max %.1f ms", safeNum(lastPingMin), safeNum(lastPingAvg), safeNum(lastPingMax))}
            Loaded    : ${String.format(Locale.US, "%.1f ms (Bufferbloat +%.0f ms)", safeNum(lastLoadedPing), max(0.0, safeNum(lastLoadedPing) - safeNum(lastPingAvg)))}
            DNS / TLS : ${String.format(Locale.US, "%.1f ms DNS  |  %.1f ms TLS", safeNum(lastDnsMs), safeNum(lastTlsMs))}
            Jitter    : ${String.format(Locale.US, "%.2f ms  |  Packet Loss: %.1f%%", safeNum(lastJitter), safeNum(lastLossPct))}
            DNS Matrix: 1.1.1.1=$lastCfPing | 8.8.8.8=$lastGooglePing | 9.9.9.9=$lastQuad9Ping | OpenDNS=$lastOpenDnsPing
            Data Used : ${String.format(Locale.US, "%.2f MB in %.1f s", safeNum(lastDataMb), safeNum(lastDurationSec))}
        """.trimIndent()
    }
}
