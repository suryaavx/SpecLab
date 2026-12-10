package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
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
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.min

object SpeedTestKt {

    private val running = AtomicBoolean(false)
    private val cancelled = AtomicBoolean(false)

    // Latest measured values preserved across tab switches
    private var lastDownMbps = 0.0
    private var lastUpMbps = 0.0
    private var lastPingAvg = 0.0
    private var lastPingMin = 0.0
    private var lastPingMax = 0.0
    private var lastJitter = 0.0
    private var lastLossPct = 0.0
    private var lastDataMb = 0.0
    private var lastDurationSec = 0.0
    private var lastIsp = "Tap Start to detect"
    private var lastPublicIp = "—"
    private var lastServerLoc = "Cloudflare Global Edge"
    private var lastCfPing = "—"
    private var lastGooglePing = "—"
    private var lastPhase = "READY"
    private var liveGaugeMbps = 0.0
    private val downCurve = ArrayList<Float>()
    private val upCurve = ArrayList<Float>()

    private const val HIST_KEY = "speclab_speed_history"

    @JvmStatic
    fun buildSpeedTestView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.adaptColor(activity, UiKit.green())
        val amber = UiKit.adaptColor(activity, UiKit.amber())
        val red = UiKit.red()

        val safeMode = UiKit.prefs(activity).getBoolean("privacy_safe_mode", false)

        // Dynamic container rebuilt cleanly on progress updates
        val dashContainer = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(dashContainer)

        fun renderDashboard() {
            dashContainer.removeAllViews()

            // 1. Hero Live Speedometer & Live Throughput Graph Card
            val hero = UiKit.card(activity, accent)
            hero.addView(UiKit.cardTitle(activity, "NETWORK SPEED TEST  •  $lastPhase", accent))

            // Radial Gauge (scaled cleanly to 0–300 Mbps visually, or auto-scaled if > 300)
            val maxScale = when {
                liveGaugeMbps > 500 -> 1000f
                liveGaugeMbps > 200 -> 500f
                liveGaugeMbps > 100 -> 250f
                else -> 120f
            }
            val gaugePct = min(100f, ((liveGaugeMbps / maxScale) * 100.0).toFloat())
            val gaugeCol = when (lastPhase) {
                "DOWNLOAD" -> accent
                "UPLOAD" -> green
                "PING & JITTER" -> amber
                else -> accent
            }
            val gaugeVal = String.format(Locale.US, "%.1f", liveGaugeMbps)
            val gaugeSub = if (lastPhase == "UPLOAD") "UPLOAD Mbps" else if (lastPhase == "DOWNLOAD") "DOWNLOAD Mbps" else "PEAK / LIVE Mbps"
            val gauge = UiKit.RadialGaugeView(activity, gaugePct, gaugeVal, gaugeSub, gaugeCol).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 136))
            }
            hero.addView(gauge)

            // Live Throughput Graph
            if (downCurve.size >= 2 || upCurve.size >= 2) {
                val g = UiKit.TelemetryGraphView(activity).apply {
                    setLabels(
                        String.format(Locale.US, "Upload (%.1f Mbps)", lastUpMbps),
                        String.format(Locale.US, "Download (%.1f Mbps)", lastDownMbps)
                    )
                    // Normalize to 0–100% of max observed for crisp visual plotting
                    val peak = maxOf(
                        downCurve.maxOrNull() ?: 10f,
                        upCurve.maxOrNull() ?: 10f,
                        10f
                    )
                    val normDown = downCurve.map { (it / peak) * 100f }
                    val normUp = if (upCurve.isNotEmpty()) upCurve.map { 20f + (it / peak) * 60f } else listOf(20f, 20f)
                    setHistory(normUp, if (normDown.size >= 2) normDown else listOf(0f, 0f))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 118))
                }
                hero.addView(g)
            }

            // 4 Core KPI Tiles
            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Download", String.format(Locale.US, "%.1f Mbps", lastDownMbps), accent),
                UiKit.kpiTile(activity, "Upload", String.format(Locale.US, "%.1f Mbps", lastUpMbps), green)
            ))
            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Ping (Avg)", String.format(Locale.US, "%.1f ms", lastPingAvg),
                    if (lastPingAvg in 0.1..45.0) green else if (lastPingAvg <= 90.0) amber else red),
                UiKit.kpiTile(activity, "Jitter / Loss",
                    String.format(Locale.US, "%.1f ms • %.0f%%", lastJitter, lastLossPct),
                    if (lastLossPct == 0.0 && lastJitter <= 15.0) green else amber)
            ))

            // Start / Stop & Copy Buttons
            hero.addView(UiKit.buttonRow(activity,
                UiKit.neonButton(activity, if (running.get()) "Stop Test" else "Start Detailed Speed Test",
                    if (running.get()) red else accent) {
                    if (running.get()) {
                        cancelled.set(true)
                        lastPhase = "STOPPING..."
                        renderDashboard()
                    } else {
                        startSpeedTest(activity) {
                            activity.runOnUiThread { renderDashboard() }
                        }
                    }
                },
                UiKit.neonButton(activity, "Copy Report", sec) {
                    val rep = buildTextReport(activity, safeMode)
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("SpecLab Speed Test", rep))
                    Toast.makeText(activity, "Detailed speed test report copied!", Toast.LENGTH_SHORT).show()
                }
            ))
            dashContainer.addView(hero)

            // 2. Detailed Metrics & Quality Grades Card
            val detCard = UiKit.card(activity, sec)
            detCard.addView(UiKit.cardTitle(activity, "DETAILED THROUGHPUT & QUALITY GRADES", sec))
            detCard.addView(UiKit.kvRow(activity, "Download Speed",
                String.format(Locale.US, "%.2f Mbps (%.2f MB/s)", lastDownMbps, lastDownMbps / 8.0), accent))
            detCard.addView(UiKit.kvRow(activity, "Upload Speed",
                String.format(Locale.US, "%.2f Mbps (%.2f MB/s)", lastUpMbps, lastUpMbps / 8.0), green))
            detCard.addView(UiKit.kvRow(activity, "Ping Min / Avg / Max",
                if (lastPingAvg > 0) String.format(Locale.US, "%.1f / %.1f / %.1f ms", lastPingMin, lastPingAvg, lastPingMax) else "—"))
            detCard.addView(UiKit.kvRow(activity, "Jitter / Packet Loss",
                if (lastPingAvg > 0) String.format(Locale.US, "%.2f ms  •  %.1f%% loss", lastJitter, lastLossPct) else "—"))
            detCard.addView(UiKit.kvRow(activity, "Data Used / Duration",
                if (lastDataMb > 0) String.format(Locale.US, "%.2f MB  •  %.1f s", lastDataMb, lastDurationSec) else "—"))

            // Real-world experience ratings
            val streamGrade = when {
                lastDownMbps >= 50 -> Pair("4K HDR / 8K Ready", green)
                lastDownMbps >= 25 -> Pair("4K UHD Ready", green)
                lastDownMbps >= 10 -> Pair("1080p HD Smooth", amber)
                lastDownMbps > 0 -> Pair("SD / Basic Only", red)
                else -> Pair("Run test to rate", UiKit.textSecondary(activity))
            }
            val gameGrade = when {
                lastPingAvg <= 0 -> Pair("Run test to rate", UiKit.textSecondary(activity))
                lastPingAvg <= 35 && lastJitter <= 10 && lastLossPct == 0.0 -> Pair("Competitive Low-Latency", green)
                lastPingAvg <= 70 && lastLossPct <= 2.0 -> Pair("Good for Online Gaming", amber)
                else -> Pair("High Latency / Lag Risk", red)
            }
            val callGrade = when {
                lastUpMbps <= 0 -> Pair("Run test to rate", UiKit.textSecondary(activity))
                lastUpMbps >= 10 && lastJitter <= 20 -> Pair("HD Video Calls Smooth", green)
                lastUpMbps >= 3 -> Pair("Standard Video Calls", amber)
                else -> Pair("Audio-Only Recommended", red)
            }
            detCard.addView(UiKit.kvRow(activity, "Video Streaming", streamGrade.first, streamGrade.second))
            detCard.addView(UiKit.kvRow(activity, "Online Gaming", gameGrade.first, gameGrade.second))
            detCard.addView(UiKit.kvRow(activity, "Video Conferencing", callGrade.first, callGrade.second))
            dashContainer.addView(detCard)

            // 3. Connection, ISP & Multi-Server Latency Card
            val netCard = UiKit.card(activity, accent)
            netCard.addView(UiKit.cardTitle(activity, "CONNECTION, ISP & SERVER PROBES", accent))
            netCard.addView(UiKit.kvRow(activity, "Active Network", getActiveNetworkSummary(activity), accent))
            netCard.addView(UiKit.kvRow(activity, "ISP / Organization", lastIsp))
            netCard.addView(UiKit.kvRow(activity, "Public IP", if (safeMode && lastPublicIp != "—") "•••••• (Hidden)" else lastPublicIp))
            netCard.addView(UiKit.kvRow(activity, "Test Server Edge", lastServerLoc))
            netCard.addView(UiKit.kvRow(activity, "Cloudflare (1.1.1.1)", lastCfPing, green))
            netCard.addView(UiKit.kvRow(activity, "Google DNS (8.8.8.8)", lastGooglePing, accent))
            dashContainer.addView(netCard)

            // 4. Speed Test History Card
            val histCard = UiKit.card(activity, green)
            histCard.addView(UiKit.cardTitle(activity, "SPEED TEST HISTORY", green))
            val hist = loadHistory(activity)
            if (hist.length() == 0) {
                histCard.addView(UiKit.kvRow(activity, "Saved Runs", "No speed tests recorded yet"))
            } else {
                val count = min(8, hist.length())
                for (i in 0 until count) {
                    val o = hist.optJSONObject(i) ?: continue
                    val k = "${o.optString("time")} (${o.optString("net")})"
                    val v = String.format(Locale.US, "↓%.1f  ↑%.1f Mbps  •  %.0fms",
                        o.optDouble("down"), o.optDouble("up"), o.optDouble("ping"))
                    histCard.addView(UiKit.kvRow(activity, k, v))
                }
                histCard.addView(UiKit.buttonRow(activity,
                    UiKit.neonButton(activity, "Clear History", red) {
                        UiKit.prefs(activity).edit().remove(HIST_KEY).apply()
                        renderDashboard()
                    }
                ))
            }
            dashContainer.addView(histCard)
        }

        renderDashboard()
        return root
    }

    private fun startSpeedTest(ctx: Context, onUpdate: () -> Unit) {
        if (!running.compareAndSet(false, true)) return
        cancelled.set(false)
        downCurve.clear()
        upCurve.clear()
        lastDownMbps = 0.0
        lastUpMbps = 0.0
        lastPingAvg = 0.0
        lastPingMin = 0.0
        lastPingMax = 0.0
        lastJitter = 0.0
        lastLossPct = 0.0
        lastDataMb = 0.0
        liveGaugeMbps = 0.0
        lastPhase = "INITIALIZING..."
        onUpdate()

        Thread {
            val tStartAll = System.nanoTime()
            var totalBytes = 0L
            try {
                // Step 0: Detect ISP / Public IP + Cloudflare/Google DNS TCP ping
                fetchIspInfo()
                lastCfPing = tcpPing("1.1.1.1", 443)
                lastGooglePing = tcpPing("8.8.8.8", 443)
                onUpdate()

                // Step 1: Ping, Jitter & Packet Loss (8 probes)
                if (!cancelled.get()) {
                    lastPhase = "PING & JITTER"
                    onUpdate()
                    val rtts = ArrayList<Double>()
                    val totalProbes = 8
                    var failed = 0
                    for (i in 0 until totalProbes) {
                        if (cancelled.get()) break
                        val rtt = httpPing("https://speed.cloudflare.com/__down?bytes=0")
                            ?: httpPing("https://www.google.com/generate_204")
                        if (rtt != null) rtts.add(rtt) else failed++
                        if (rtts.isNotEmpty()) {
                            lastPingMin = rtts.minOrNull() ?: 0.0
                            lastPingMax = rtts.maxOrNull() ?: 0.0
                            lastPingAvg = rtts.average()
                            lastJitter = computeJitter(rtts)
                            lastLossPct = (failed * 100.0) / (i + 1)
                            onUpdate()
                        }
                        Thread.sleep(60)
                    }
                }

                // Step 2: Multi-stream Download Speed Test (~5.5 seconds)
                if (!cancelled.get()) {
                    lastPhase = "DOWNLOAD"
                    onUpdate()
                    val dlBytes = AtomicLong(0L)
                    val dlStart = System.nanoTime()
                    val streams = 3
                    val pool = Executors.newFixedThreadPool(streams)
                    val latch = CountDownLatch(streams)
                    val dlDone = AtomicBoolean(false)

                    val urls = arrayOf(
                        "https://speed.cloudflare.com/__down?bytes=25000000",
                        "https://speed.cloudflare.com/__down?bytes=25000000",
                        "https://speed.cloudflare.com/__down?bytes=15000000"
                    )
                    for (s in 0 until streams) {
                        pool.execute {
                            try {
                                val conn = (URL(urls[s]).openConnection() as HttpURLConnection).apply {
                                    connectTimeout = 6000
                                    readTimeout = 6000
                                    useCaches = false
                                    setRequestProperty("Cache-Control", "no-cache")
                                    setRequestProperty("User-Agent", "SpecLab-SpeedTest/1.0")
                                }
                                conn.connect()
                                val buf = ByteArray(32768)
                                BufferedInputStream(conn.inputStream).use { ins ->
                                    while (!cancelled.get() && !dlDone.get()) {
                                        val n = ins.read(buf)
                                        if (n <= 0) break
                                        dlBytes.addAndGet(n.toLong())
                                        if ((System.nanoTime() - dlStart) / 1e9 > 5.5) break
                                    }
                                }
                                conn.disconnect()
                            } catch (_: Exception) {
                            } finally {
                                latch.countDown()
                            }
                        }
                    }

                    // Sample instantaneous throughput every 220ms
                    var prevBytes = 0L
                    var prevTime = dlStart
                    while (latch.count > 0 && !cancelled.get()) {
                        Thread.sleep(220)
                        val now = System.nanoTime()
                        val curBytes = dlBytes.get()
                        val dt = (now - prevTime) / 1e9
                        val totalDt = (now - dlStart) / 1e9
                        if (dt > 0.05) {
                            val instMbps = ((curBytes - prevBytes) * 8.0) / (dt * 1_000_000.0)
                            val avgMbps = (curBytes * 8.0) / (totalDt.coerceAtLeast(0.1) * 1_000_000.0)
                            liveGaugeMbps = if (instMbps > 0.1) instMbps else avgMbps
                            lastDownMbps = avgMbps
                            downCurve.add(liveGaugeMbps.toFloat())
                            onUpdate()
                        }
                        prevBytes = curBytes
                        prevTime = now
                        if (totalDt > 5.8) {
                            dlDone.set(true)
                            break
                        }
                    }
                    pool.shutdownNow()
                    totalBytes += dlBytes.get()
                    val finalDt = ((System.nanoTime() - dlStart) / 1e9).coerceAtLeast(0.2)
                    lastDownMbps = (dlBytes.get() * 8.0) / (finalDt * 1_000_000.0)
                    liveGaugeMbps = lastDownMbps
                    onUpdate()
                }

                // Step 3: Upload Speed Test (~4.5 seconds)
                if (!cancelled.get()) {
                    lastPhase = "UPLOAD"
                    onUpdate()
                    val upBytes = AtomicLong(0L)
                    val upStart = System.nanoTime()
                    val chunk = ByteArray(16384) { (it * 31 and 0xFF).toByte() }
                    var prevBytes = 0L
                    var prevTime = upStart

                    while (!cancelled.get() && (System.nanoTime() - upStart) / 1e9 < 4.5) {
                        val batchSize = 512 * 1024 // 512 KB per POST
                        try {
                            val conn = (URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection).apply {
                                requestMethod = "POST"
                                doOutput = true
                                connectTimeout = 5000
                                readTimeout = 5000
                                setFixedLengthStreamingMode(batchSize)
                                setRequestProperty("Content-Type", "application/octet-stream")
                                setRequestProperty("User-Agent", "SpecLab-SpeedTest/1.0")
                            }
                            var sent = 0
                            conn.outputStream.use { os: OutputStream ->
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
                                        val inst = ((cur - prevBytes) * 8.0) / (dt * 1_000_000.0)
                                        lastUpMbps = (cur * 8.0) / (totalDt * 1_000_000.0)
                                        liveGaugeMbps = if (inst > 0.1) inst else lastUpMbps
                                        upCurve.add(liveGaugeMbps.toFloat())
                                        prevBytes = cur
                                        prevTime = now
                                        onUpdate()
                                    }
                                }
                                os.flush()
                            }
                            try { conn.responseCode } catch (_: Exception) {}
                            conn.disconnect()
                        } catch (_: Exception) {
                            break
                        }
                    }
                    totalBytes += upBytes.get()
                    val finalUpDt = ((System.nanoTime() - upStart) / 1e9).coerceAtLeast(0.2)
                    lastUpMbps = (upBytes.get() * 8.0) / (finalUpDt * 1_000_000.0)
                    liveGaugeMbps = lastDownMbps
                }

                lastDataMb = totalBytes / (1024.0 * 1024.0)
                lastDurationSec = (System.nanoTime() - tStartAll) / 1e9
                lastPhase = if (cancelled.get()) "CANCELLED" else "COMPLETE"
                if (!cancelled.get() && (lastDownMbps > 0 || lastPingAvg > 0)) {
                    saveHistory(ctx)
                }
            } catch (_: Exception) {
                lastPhase = "OFFLINE / ERROR"
            } finally {
                running.set(false)
                onUpdate()
            }
        }.start()
    }

    private fun httpPing(urlStr: String): Double? = try {
        val t0 = System.nanoTime()
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 3000
            readTimeout = 3000
            useCaches = false
            requestMethod = "HEAD"
        }
        val code = conn.responseCode
        val dtMs = (System.nanoTime() - t0) / 1e6
        conn.disconnect()
        if (code in 200..399) dtMs else null
    } catch (_: Exception) { null }

    private fun tcpPing(host: String, port: Int): String = try {
        val t0 = System.nanoTime()
        Socket().use { s ->
            s.connect(InetSocketAddress(host, port), 2500)
        }
        String.format(Locale.US, "%.1f ms", (System.nanoTime() - t0) / 1e6)
    } catch (_: Exception) { "Timeout" }

    private fun fetchIspInfo() {
        try {
            val conn = (URL("https://ipwho.is/").openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 3500
            }
            val txt = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val j = JSONObject(txt)
            if (j.optBoolean("success", false)) {
                lastPublicIp = j.optString("ip", "—")
                val connObj = j.optJSONObject("connection")
                val isp = connObj?.optString("isp", "") ?: ""
                val org = connObj?.optString("org", "") ?: ""
                lastIsp = isp.ifEmpty { org.ifEmpty { "Detected" } }
                val city = j.optString("city", "")
                val country = j.optString("country_code", "")
                if (city.isNotEmpty()) lastServerLoc = "Cloudflare Edge ($city, $country)"
            }
        } catch (_: Exception) {}
    }

    private fun computeJitter(rtts: List<Double>): Double {
        if (rtts.size < 2) return 0.0
        var sum = 0.0
        for (i in 1 until rtts.size) sum += abs(rtts[i] - rtts[i - 1])
        return sum / (rtts.size - 1)
    }

    private fun getActiveNetworkSummary(ctx: Context): String {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "Unknown"
        if (Build.VERSION.SDK_INT >= 23) {
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "Offline"
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                val wi = try { wm?.connectionInfo } catch (_: Exception) { null }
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
                put("down", lastDownMbps)
                put("up", lastUpMbps)
                put("ping", lastPingAvg)
                put("jitter", lastJitter)
            }
            val next = JSONArray()
            next.put(entry)
            for (i in 0 until min(9, arr.length())) next.put(arr.get(i))
            UiKit.prefs(ctx).edit().putString(HIST_KEY, next.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun loadHistory(ctx: Context): JSONArray = try {
        val raw = UiKit.prefs(ctx).getString(HIST_KEY, "[]") ?: "[]"
        JSONArray(raw)
    } catch (_: Exception) { JSONArray() }

    private fun buildTextReport(ctx: Context, safeMode: Boolean): String {
        return """
            SpecLab Detailed Speed Test Report
            ==================================
            Network   : ${getActiveNetworkSummary(ctx)}
            ISP       : $lastIsp
            Public IP : ${if (safeMode) "Hidden (Privacy Safe Mode)" else lastPublicIp}
            Download  : ${String.format(Locale.US, "%.2f Mbps (%.2f MB/s)", lastDownMbps, lastDownMbps / 8.0)}
            Upload    : ${String.format(Locale.US, "%.2f Mbps (%.2f MB/s)", lastUpMbps, lastUpMbps / 8.0)}
            Ping      : ${String.format(Locale.US, "Min %.1f / Avg %.1f / Max %.1f ms", lastPingMin, lastPingAvg, lastPingMax)}
            Jitter    : ${String.format(Locale.US, "%.2f ms  |  Packet Loss: %.1f%%", lastJitter, lastLossPct)}
            1.1.1.1   : $lastCfPing  |  8.8.8.8: $lastGooglePing
            Data Used : ${String.format(Locale.US, "%.2f MB in %.1f s", lastDataMb, lastDurationSec)}
        """.trimIndent()
    }
}
