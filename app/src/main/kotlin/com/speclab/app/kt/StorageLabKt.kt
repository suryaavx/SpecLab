package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.UiKit
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Locale
import kotlin.random.Random

object StorageLabKt {

    const val REQ_PICK_HASH_FILE = 309
    private var hashOutputRef: TextView? = null
    private var expectedInputRef: EditText? = null
    private var lastHashReport: String = ""

    @JvmStatic
    fun onFilePicked(activity: Activity, uri: Uri) {
        val out = hashOutputRef ?: return
        out.text = "Hashing file... please wait."
        Thread {
            try {
                var fileName = uri.lastPathSegment ?: "selected_file"
                var fileSize = -1L
                activity.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val si = c.getColumnIndex(OpenableColumns.SIZE)
                        if (ni >= 0) fileName = c.getString(ni) ?: fileName
                        if (si >= 0) fileSize = c.getLong(si)
                    }
                }
                val md5 = MessageDigest.getInstance("MD5")
                val sha1 = MessageDigest.getInstance("SHA-1")
                val sha256 = MessageDigest.getInstance("SHA-256")
                var total = 0L
                val buf = ByteArray(65536)
                activity.contentResolver.openInputStream(uri)?.use { ins ->
                    var n = ins.read(buf)
                    while (n > 0) {
                        md5.update(buf, 0, n)
                        sha1.update(buf, 0, n)
                        sha256.update(buf, 0, n)
                        total += n
                        n = ins.read(buf)
                    }
                }
                val hMd5 = toHex(md5.digest())
                val hSha1 = toHex(sha1.digest())
                val hSha256 = toHex(sha256.digest())
                val szMb = (if (fileSize > 0) fileSize else total) / (1024.0 * 1024.0)
                val expected = expectedInputRef?.text?.toString()?.trim()?.lowercase(Locale.US) ?: ""
                val verdict = if (expected.isEmpty()) {
                    "Tip: Paste an expected MD5/SHA-1/SHA-256 above to auto-verify."
                } else if (expected == hMd5 || expected == hSha1 || expected == hSha256) {
                    "VERDICT: EXACT HASH MATCH VERIFIED"
                } else {
                    "VERDICT: MISMATCH (File hash does NOT match!)"
                }
                val report = "File: $fileName (${String.format(Locale.US, "%.2f MB", szMb)})\n" +
                        "MD5:    $hMd5\n" +
                        "SHA-1:  $hSha1\n" +
                        "SHA256: $hSha256\n\n$verdict"
                lastHashReport = report
                activity.runOnUiThread {
                    out.text = report
                    out.setTextColor(
                        when {
                            expected.isEmpty() -> UiKit.textPrimary(activity)
                            verdict.contains("EXACT") -> UiKit.green()
                            else -> UiKit.red()
                        }
                    )
                }
            } catch (t: Throwable) {
                activity.runOnUiThread {
                    out.text = "Hash error: ${t.message}"
                    out.setTextColor(UiKit.red())
                }
            }
        }.start()
    }

    @JvmStatic
    fun buildStorageLabView(activity: Activity): View {
        val root = LinearLayout(activity)
        root.orientation = LinearLayout.VERTICAL

        // 1. UFS / eMMC Storage Speed Benchmark
        val benchCard = UiKit.card(activity, UiKit.green())
        benchCard.addView(UiKit.cardTitle(activity, "UFS / FLASH STORAGE BENCHMARK", UiKit.green()))
        val benchOut = TextView(activity).apply {
            text = "Tests real Sequential Read/Write (with fsync), Random 4K IOPS, and plots throughput over time."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        benchCard.addView(benchOut)

        val kpiBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        benchCard.addView(kpiBox)

        fun runBench(sizeMb: Int) {
            benchOut.text = "Running ${sizeMb} MB sequential + random 4K benchmark..."
            benchOut.setTextColor(UiKit.amber())
            Thread {
                val f = File(activity.cacheDir, "speclab_io_bench.tmp")
                try {
                    val block = ByteArray(1024 * 1024)
                    Random(42).nextBytes(block)
                    val writeCurve = ArrayList<Float>()
                    val readCurve = ArrayList<Float>()
                    val chunkStep = (sizeMb / 16).coerceAtLeast(1)

                    val t0 = System.nanoTime()
                    var chunkStart = t0
                    var chunkCount = 0
                    FileOutputStream(f).use { fos ->
                        for (i in 0 until sizeMb) {
                            fos.write(block)
                            chunkCount++
                            if (chunkCount >= chunkStep || i == sizeMb - 1) {
                                val dt = ((System.nanoTime() - chunkStart) / 1e9).coerceAtLeast(0.0005)
                                writeCurve.add((chunkCount / dt).toFloat().coerceAtMost(6000f))
                                chunkStart = System.nanoTime()
                                chunkCount = 0
                            }
                        }
                        fos.fd.sync()
                    }
                    val writeSec = ((System.nanoTime() - t0) / 1e9).coerceAtLeast(0.001)
                    val seqWriteMb = sizeMb / writeSec

                    val t1 = System.nanoTime()
                    chunkStart = t1
                    chunkCount = 0
                    FileInputStream(f).use { fis ->
                        var n = fis.read(block)
                        while (n > 0) {
                            chunkCount++
                            if (chunkCount >= chunkStep) {
                                val dt = ((System.nanoTime() - chunkStart) / 1e9).coerceAtLeast(0.0005)
                                readCurve.add((chunkCount / dt).toFloat().coerceAtMost(6000f))
                                chunkStart = System.nanoTime()
                                chunkCount = 0
                            }
                            n = fis.read(block)
                        }
                        if (chunkCount > 0) {
                            val dt = ((System.nanoTime() - chunkStart) / 1e9).coerceAtLeast(0.0005)
                            readCurve.add((chunkCount / dt).toFloat().coerceAtMost(6000f))
                        }
                    }
                    val readSec = ((System.nanoTime() - t1) / 1e9).coerceAtLeast(0.001)
                    val seqReadMb = sizeMb / readSec

                    // Random 4K Read (512 ops)
                    val buf4k = ByteArray(4096)
                    val maxBlocks = (sizeMb * 256).coerceAtLeast(1)
                    val rng = Random(123)
                    val t2 = System.nanoTime()
                    RandomAccessFile(f, "r").use { raf ->
                        for (i in 0 until 512) {
                            raf.seek(rng.nextInt(maxBlocks).toLong() * 4096L)
                            raf.read(buf4k)
                        }
                    }
                    val rndSec = ((System.nanoTime() - t2) / 1e9).coerceAtLeast(0.001)
                    val rndIops = (512.0 / rndSec).toInt()
                    val totalSec = writeSec + readSec + rndSec
                    BenchHistoryKt.record(activity, "STORAGE", seqReadMb.toFloat(), " MB/s", seqWriteMb.toFloat(), " MB/s", totalSec, "${sizeMb}MB • $rndIops IOPS")

                    val tier = when {
                        seqReadMb >= 2600 -> "UFS 4.0 Flagship Tier"
                        seqReadMb >= 1400 -> "UFS 3.1 High-Speed Tier"
                        seqReadMb >= 700 -> "UFS 2.2 / 3.0 Mid-High Tier"
                        seqReadMb >= 300 -> "UFS 2.1 Standard Tier"
                        else -> "eMMC 5.1 / Entry Flash"
                    }

                    activity.runOnUiThread {
                        kpiBox.removeAllViews()
                        kpiBox.addView(UiKit.buttonRow(activity,
                            UiKit.kpiTile(activity, "Seq Read", String.format(Locale.US, "%.0f MB/s", seqReadMb), UiKit.green()),
                            UiKit.kpiTile(activity, "Seq Write", String.format(Locale.US, "%.0f MB/s", seqWriteMb), UiKit.accentPrimary(activity))
                        ))
                        kpiBox.addView(UiKit.buttonRow(activity,
                            UiKit.kpiTile(activity, "Random 4K", "$rndIops IOPS", UiKit.amber()),
                            UiKit.kpiTile(activity, "Total Time", String.format(Locale.US, "%.2f s", totalSec), UiKit.accentSecondary(activity))
                        ))

                        // Detailed Throughput vs Time Graph
                        if (writeCurve.size >= 2 && readCurve.size >= 2) {
                            val peakMb = maxOf(
                                writeCurve.maxOrNull() ?: 500f,
                                readCurve.maxOrNull() ?: 500f,
                                200f
                            ) * 1.15f
                            val g = UiKit.TelemetryGraphView(activity).apply {
                                setLabels(
                                    String.format(Locale.US, "Write (%.0f MB/s)", seqWriteMb),
                                    String.format(Locale.US, "Read (%.0f MB/s)", seqReadMb)
                                )
                                setUnits(" MB/s", " MB/s")
                                setClampBounds(0f, peakMb, 0f, peakMb)
                                setXLabels("0.0s", String.format(Locale.US, "%.2fs", totalSec / 2.0), String.format(Locale.US, "%.2fs", totalSec))
                                setAnimateReveal(true)
                                setHistory(writeCurve, readCurve)
                                val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 168))
                                lp.topMargin = UiKit.dp(activity, 6)
                                lp.bottomMargin = UiKit.dp(activity, 6)
                                layoutParams = lp
                            }
                            kpiBox.addView(g)
                        }

                        // Animated Stage Breakdown & Timing Bar Chart
                        val barChart = UiKit.BenchBarChartView(activity).apply {
                            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                            lp.bottomMargin = UiKit.dp(activity, 6)
                            layoutParams = lp
                        }
                        val maxSeq = maxOf(seqReadMb, seqWriteMb, 500.0).toFloat()
                        val bars = ArrayList<UiKit.BenchBarChartView.BarItem>()
                        bars.add(UiKit.BenchBarChartView.BarItem(
                            "Sequential Read ($sizeMb MB)",
                            String.format(Locale.US, "%.0f MB/s", seqReadMb),
                            String.format(Locale.US, "%.2fs", readSec),
                            (seqReadMb.toFloat() / maxSeq).coerceIn(0.08f, 1f),
                            UiKit.green()
                        ))
                        bars.add(UiKit.BenchBarChartView.BarItem(
                            "Sequential Write + fsync",
                            String.format(Locale.US, "%.0f MB/s", seqWriteMb),
                            String.format(Locale.US, "%.2fs", writeSec),
                            (seqWriteMb.toFloat() / maxSeq).coerceIn(0.08f, 1f),
                            UiKit.accentPrimary(activity)
                        ))
                        bars.add(UiKit.BenchBarChartView.BarItem(
                            "Random 4K Read (512 ops)",
                            "$rndIops IOPS",
                            String.format(Locale.US, "%.2fs", rndSec),
                            (rndIops / 45000f).coerceIn(0.08f, 1f),
                            UiKit.amber()
                        ))
                        barChart.setItems(bars)
                        kpiBox.addView(barChart)

                        kpiBox.addView(UiKit.kvRow(activity, "Estimated Flash Class", tier, UiKit.green()))
                        benchOut.text = String.format(Locale.US, "Completed %d MB test in %.2fs (temp file cleaned).", sizeMb, totalSec)
                        benchOut.setTextColor(UiKit.textSecondary(activity))
                    }
                } catch (t: Throwable) {
                    activity.runOnUiThread {
                        benchOut.text = "Benchmark failed: ${t.message}"
                        benchOut.setTextColor(UiKit.red())
                    }
                } finally {
                    try { if (f.exists()) f.delete() } catch (_: Throwable) {}
                }
            }.start()
        }

        benchCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Quick 32 MB", UiKit.green()) { runBench(32) },
            UiKit.neonButton(activity, "Deep 64 MB", UiKit.accentPrimary(activity)) { runBench(64) },
            UiKit.neonButton(activity, "Heavy 128 MB", UiKit.amber()) { runBench(128) }
        ))
        root.addView(benchCard)

        // 2. File Hash Verifier (MD5 / SHA-1 / SHA-256)
        val hashCard = UiKit.card(activity, UiKit.accentPrimary(activity))
        hashCard.addView(UiKit.cardTitle(activity, "FILE HASH VERIFIER (APK / ROM / IMG)", UiKit.accentPrimary(activity)))
        val expEt = EditText(activity).apply {
            hint = "Optional: paste expected MD5 / SHA-1 / SHA-256..."
            setTextColor(UiKit.textPrimary(activity))
            setHintTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            val p = UiKit.dp(activity, 10)
            setPadding(p, p, p, p)
            background = UiKit.roundedRect(UiKit.bgColor(activity), UiKit.borderColor(activity), 10, 1, activity)
        }
        expectedInputRef = expEt
        hashCard.addView(expEt)

        val hashTv = TextView(activity).apply {
            text = "Pick any local file to compute its MD5, SHA-1, and SHA-256 checksums."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(0, UiKit.dp(activity, 8), 0, UiKit.dp(activity, 8))
        }
        hashOutputRef = hashTv
        hashCard.addView(hashTv)

        hashCard.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Pick File to Hash", UiKit.accentPrimary(activity)) {
                try {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    activity.startActivityForResult(intent, REQ_PICK_HASH_FILE)
                } catch (t: Throwable) {
                    Toast.makeText(activity, "File picker unavailable: ${t.message}", Toast.LENGTH_SHORT).show()
                }
            },
            UiKit.neonButton(activity, "Copy Hashes", UiKit.green()) {
                if (lastHashReport.isNotEmpty()) {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("SpecLab File Hashes", lastHashReport))
                    Toast.makeText(activity, "Hashes copied!", Toast.LENGTH_SHORT).show()
                }
            }
        ))
        root.addView(hashCard)

        // 3. Partition & Mount Map
        val partCard = UiKit.card(activity, UiKit.accentSecondary(activity))
        partCard.addView(UiKit.cardTitle(activity, "PARTITION & FILESYSTEM MAP", UiKit.accentSecondary(activity)))
        val mounts = readMountTypes()
        val paths = listOf(
            "User Data (/data)" to Environment.getDataDirectory().absolutePath,
            "System Root (/system)" to "/system",
            "Vendor (/vendor)" to "/vendor",
            "Product (/product)" to "/product",
            "Cache (/cache)" to "/cache"
        )
        for ((label, path) in paths) {
            try {
                val sf = StatFs(path)
                val totalGb = sf.totalBytes / (1024.0 * 1024.0 * 1024.0)
                val freeGb = sf.availableBytes / (1024.0 * 1024.0 * 1024.0)
                val usedGb = (totalGb - freeGb).coerceAtLeast(0.0)
                val fs = mounts[path] ?: ""
                val fsTag = if (fs.isNotEmpty()) " [$fs]" else ""
                partCard.addView(UiKit.kvRow(activity, "$label$fsTag",
                    String.format(Locale.US, "%.1f / %.1f GB used (%.1f GB free)", usedGb, totalGb, freeGb)))
            } catch (_: Throwable) {}
        }
        root.addView(partCard)

        return root
    }

    private fun readMountTypes(): Map<String, String> {
        val map = HashMap<String, String>()
        try {
            File("/proc/mounts").readLines().forEach { line ->
                val parts = line.split(" ")
                if (parts.size >= 3) {
                    map[parts[1]] = parts[2]
                }
            }
        } catch (_: Throwable) {}
        return map
    }

    private fun toHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) sb.append(String.format(Locale.US, "%02x", b))
        return sb.toString()
    }
}
