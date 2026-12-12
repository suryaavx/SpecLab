package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object BenchmarkSuiteKt {

    private val running = AtomicBoolean(false)
    private var singleScore = 0
    private var multiScore = 0
    private var cryptoMbSec = 0.0
    private var memMbSec = 0.0
    private var compositeScore = 0
    private var startTemp = 0f
    private var endTemp = 0f
    private var lastStatus = "Ready — Tap Run Full Benchmark (~8 sec, 100% offline)"

    @JvmStatic
    fun buildBenchmarkView(activity: Activity): View {
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        val container = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(container)

        fun render() {
            container.removeAllViews()
            val cores = Runtime.getRuntime().availableProcessors()

            val hero = UiKit.card(activity, accent)
            hero.addView(UiKit.cardTitle(activity, "OFFLINE HARDWARE BENCHMARK SUITE", accent))
            val statusTv = TextView(activity).apply {
                text = lastStatus
                textSize = 12.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (running.get()) amber else UiKit.textPrimary(activity))
                setPadding(0, 0, 0, UiKit.dp(activity, 8))
            }
            hero.addView(statusTv)

            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "SpecLab Score", if (compositeScore > 0) compositeScore.toString() else "—", accent),
                UiKit.kpiTile(activity, "Thermal Delta",
                    if (compositeScore > 0) String.format(Locale.US, "%+.1f °C", endTemp - startTemp) else "—",
                    if (endTemp - startTemp <= 4f) green else amber)
            ))
            hero.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Single-Core", if (singleScore > 0) singleScore.toString() else "—", sec),
                UiKit.kpiTile(activity, "Multi-Core (${cores}T)", if (multiScore > 0) multiScore.toString() else "—", green)
            ))

            hero.addView(UiKit.buttonRow(activity,
                UiKit.neonButton(activity, if (running.get()) "Running Benchmark..." else "Run Full Benchmark", accent) {
                    if (running.get()) return@neonButton
                    runBenchmark(activity) {
                        activity.runOnUiThread { render() }
                    }
                },
                UiKit.neonButton(activity, "Copy Report", sec) {
                    val rep = """
                        SpecLab Offline Benchmark Report
                        Device: ${Build.MANUFACTURER} ${Build.MODEL} ($cores cores)
                        Composite Score: $compositeScore (${tierLabel(compositeScore)})
                        Single-Core Int: $singleScore
                        Multi-Core Float: $multiScore
                        SHA-256 Crypto: ${String.format(Locale.US, "%.1f MB/s", cryptoMbSec)}
                        Memory Copy: ${String.format(Locale.US, "%.0f MB/s", memMbSec)}
                        SoC Temp: ${String.format(Locale.US, "%.1f°C -> %.1f°C (%+.1f°C)", startTemp, endTemp, endTemp - startTemp)}
                    """.trimIndent()
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("SpecLab Benchmark", rep))
                    Toast.makeText(activity, "Benchmark report copied!", Toast.LENGTH_SHORT).show()
                }
            ))
            container.addView(hero)

            val detail = UiKit.card(activity, sec)
            detail.addView(UiKit.cardTitle(activity, "SUBSYSTEM THROUGHPUT & TIER", sec))
            detail.addView(UiKit.kvRow(activity, "Performance Tier", if (compositeScore > 0) tierLabel(compositeScore) else "Run test to classify", green))
            detail.addView(UiKit.kvRow(activity, "Single-Core Integer", if (singleScore > 0) "$singleScore pts" else "—"))
            detail.addView(UiKit.kvRow(activity, "Multi-Core Float (${cores}T)", if (multiScore > 0) "$multiScore pts" else "—"))
            detail.addView(UiKit.kvRow(activity, "SHA-256 Crypto Speed", if (cryptoMbSec > 0) String.format(Locale.US, "%.1f MB/s", cryptoMbSec) else "—", accent))
            detail.addView(UiKit.kvRow(activity, "RAM Copy Bandwidth", if (memMbSec > 0) String.format(Locale.US, "%.0f MB/s", memMbSec) else "—", accent))
            detail.addView(UiKit.kvRow(activity, "Thermal Rise (SoC)", if (compositeScore > 0) String.format(Locale.US, "%.1f °C → %.1f °C", startTemp, endTemp) else "—"))
            container.addView(detail)

            val ref = UiKit.card(activity, green)
            ref.addView(UiKit.cardTitle(activity, "REFERENCE SCORE TIERS", green))
            ref.addView(UiKit.kvRow(activity, "Flagship Tier", "10,000+ pts (Dimensity 8400/9400, SD 8 Gen 3/Elite)", green))
            ref.addView(UiKit.kvRow(activity, "Upper-Midrange", "6,000 – 9,999 pts (SD 7+ Gen 3, Dimensity 8200)", accent))
            ref.addView(UiKit.kvRow(activity, "Midrange Tier", "3,000 – 5,999 pts (SD 6 Gen 1, Helio G99)", amber))
            ref.addView(UiKit.kvRow(activity, "Entry Tier", "< 3,000 pts (Entry quad/octa-core SoCs)"))
            container.addView(ref)
        }

        render()
        return root
    }

    private fun tierLabel(score: Int): String = when {
        score >= 10000 -> "Flagship Class"
        score >= 6000 -> "Upper-Midrange Class"
        score >= 3000 -> "Midrange Class"
        score > 0 -> "Entry Class"
        else -> "Unrated"
    }

    private fun runBenchmark(ctx: Context, onUpdate: () -> Unit) {
        if (!running.compareAndSet(false, true)) return
        startTemp = HardwareCollector.getCpuTempCelsius(ctx)
        lastStatus = "Stage 1/4: Single-Core Prime & Integer..."
        onUpdate()

        Thread {
            try {
                // Stage 1: Single-Core Integer Prime Sieve (1.5s budget)
                val t1 = System.nanoTime()
                var primes = 0
                var n = 2
                while (System.nanoTime() - t1 < 1_500_000_000L) {
                    if (isPrime(n)) primes++
                    n++
                }
                singleScore = (primes / 18).coerceAtLeast(100)

                lastStatus = "Stage 2/4: Multi-Core Floating-Point..."
                onUpdate()

                // Stage 2: Multi-Core FP trig/sqrt across all cores (2.0s)
                val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
                val pool = Executors.newFixedThreadPool(cores)
                val latch = CountDownLatch(cores)
                val ops = LongArray(cores)
                val t2End = System.nanoTime() + 2_000_000_000L
                for (i in 0 until cores) {
                    pool.execute {
                        var acc = 1.0 + i * 0.01
                        var c = 0L
                        while (System.nanoTime() < t2End) {
                            acc = sin(acc) * cos(acc) + sqrt(acc * acc + 1.0)
                            c++
                        }
                        if (acc == -99999.0) c++
                        ops[i] = c
                        latch.countDown()
                    }
                }
                latch.await()
                pool.shutdownNow()
                val totalFpOps = ops.sum()
                multiScore = (totalFpOps / 25_000L).toInt().coerceAtLeast(200)

                lastStatus = "Stage 3/4: SHA-256 Hardware Crypto..."
                onUpdate()

                // Stage 3: SHA-256 Throughput (1.5s)
                val md = MessageDigest.getInstance("SHA-256")
                val block = ByteArray(64 * 1024) { (it and 0xFF).toByte() }
                var bytesHashed = 0L
                val t3 = System.nanoTime()
                while (System.nanoTime() - t3 < 1_500_000_000L) {
                    md.update(block)
                    md.digest()
                    bytesHashed += block.size
                }
                val sec3 = (System.nanoTime() - t3) / 1_000_000_000.0
                cryptoMbSec = (bytesHashed / (1024.0 * 1024.0)) / sec3

                lastStatus = "Stage 4/4: RAM Copy Bandwidth..."
                onUpdate()

                // Stage 4: Memory Copy Bandwidth (1.5s)
                val srcArr = ByteArray(4 * 1024 * 1024) { (it and 0x7F).toByte() }
                val dstArr = ByteArray(4 * 1024 * 1024)
                var bytesCopied = 0L
                val t4 = System.nanoTime()
                while (System.nanoTime() - t4 < 1_500_000_000L) {
                    System.arraycopy(srcArr, 0, dstArr, 0, srcArr.size)
                    bytesCopied += srcArr.size
                }
                val sec4 = (System.nanoTime() - t4) / 1_000_000_000.0
                memMbSec = (bytesCopied / (1024.0 * 1024.0)) / sec4

                endTemp = HardwareCollector.getCpuTempCelsius(ctx)
                compositeScore = (singleScore + multiScore + (cryptoMbSec * 4).toInt() + (memMbSec * 0.25).toInt())
                lastStatus = "Completed — Score: $compositeScore (${tierLabel(compositeScore)})"
            } catch (e: Throwable) {
                lastStatus = "Benchmark error: ${e.message}"
            } finally {
                running.set(false)
                onUpdate()
            }
        }.start()
    }

    private fun isPrime(n: Int): Boolean {
        if (n < 2) return false
        if (n == 2) return true
        if ((n and 1) == 0) return false
        var i = 3
        while (i * i <= n) {
            if (n % i == 0) return false
            i += 2
        }
        return true
    }
}
