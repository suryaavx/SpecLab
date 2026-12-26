package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.Locale
import java.util.concurrent.Executors

/**
 * SpecLab Linux Terminal — clean Termux-style multi-session shell backed by
 * arm64-v8a BusyBox 1.37.0 (launched via `exec -a busybox` on /system/bin/sh)
 * and Alpine Linux 3.21.3 rootfs, with seamless Android sh fallback.
 */
class LinuxTerminalActivity : Activity() {

    private data class TermTheme(
        val name: String,
        val bg: Int,
        val barBg: Int,
        val divider: Int,
        val fg: Int,
        val prompt: Int,
        val dim: Int,
        val keyBg: Int,
        val keyActive: Int
    )

    private val themes = arrayOf(
        TermTheme("AMOLED",    0xFF000000.toInt(), 0xFF0D1117.toInt(), 0xFF21262D.toInt(), 0xFFE6EDF3.toInt(), 0xFF3FB950.toInt(), 0xFF6E7681.toInt(), 0xFF161B22.toInt(), 0xFF238636.toInt()),
        TermTheme("Slate",     0xFF0E1116.toInt(), 0xFF161B22.toInt(), 0xFF282F3A.toInt(), 0xFFD8DEE9.toInt(), 0xFF88C0D0.toInt(), 0xFF616E88.toInt(), 0xFF1C2128.toInt(), 0xFF5E81AC.toInt()),
        TermTheme("Solarized", 0xFF002B36.toInt(), 0xFF073642.toInt(), 0xFF0D4452.toInt(), 0xFF93A1A1.toInt(), 0xFF859900.toInt(), 0xFF586E75.toInt(), 0xFF073642.toInt(), 0xFF2AA198.toInt()),
        TermTheme("Light",     0xFFF6F4EF.toInt(), 0xFFEBE7DF.toInt(), 0xFFD6D0C4.toInt(), 0xFF1F2328.toInt(), 0xFF0D9488.toInt(), 0xFF656D76.toInt(), 0xFFE6E2D8.toInt(), 0xFF0D9488.toInt())
    )

    private inner class TerminalSession(val id: Int, var title: String) {
        val buffer = SpannableStringBuilder()
        val history = ArrayList<String>()
        var historyIdx = -1
        @Volatile var process: Process? = null
        @Volatile var stdin: OutputStreamWriter? = null
        @Volatile var alive = false
        @Volatile var starting = false
    }

    private val sessions = ArrayList<TerminalSession>()
    private var activeIdx = 0
    private var nextSessionId = 1
    private var themeIdx = 0
    private var fontSizeSp = 12.5f
    private var ctrlSticky = false

    private val ui = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newCachedThreadPool()

    private lateinit var rootLayout: LinearLayout
    private lateinit var tabBar: LinearLayout
    private lateinit var outputScroll: ScrollView
    private lateinit var outputView: TextView
    private lateinit var cmdInput: EditText
    private var ctrlKeyBtn: TextView? = null
    private var subtitleView: TextView? = null

    private lateinit var homeDir: File
    private lateinit var alpineDir: File
    private var busyboxBin: File? = null
    private var apkBin: File? = null
    @Volatile private var busyboxExecWorks = false
    @Volatile private var alpineReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        themeIdx = UiKit.prefs(this).getInt("term_theme_idx", 0).coerceIn(0, themes.lastIndex)
        fontSizeSp = UiKit.prefs(this).getFloat("term_font_sp", 12.5f).coerceIn(9f, 20f)

        homeDir = File(filesDir, "linux_home").apply { mkdirs() }
        alpineDir = File(filesDir, "alpine_rootfs").apply { mkdirs() }
        val libDir = File(applicationInfo.nativeLibraryDir)
        busyboxBin = File(libDir, "libbusybox.so").takeIf { it.exists() && it.canExecute() }
        apkBin = File(libDir, "libapk.so").takeIf { it.exists() && it.canExecute() }

        buildUi()
        bootstrapAndStart()
    }

    private fun curTheme(): TermTheme = themes[themeIdx]

    private fun buildUi() {
        val t = curTheme()
        window.statusBarColor = t.barBg
        window.navigationBarColor = t.barBg

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setBackgroundColor(t.bg)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // 1. Minimal flat header bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(t.barBg)
            setPadding(UiKit.dp(this@LinuxTerminalActivity, 8), UiKit.dp(this@LinuxTerminalActivity, 8),
                UiKit.dp(this@LinuxTerminalActivity, 8), UiKit.dp(this@LinuxTerminalActivity, 6))
        }

        topBar.addView(makeBarAction("‹", t.fg) { finish() })

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = UiKit.dp(this@LinuxTerminalActivity, 6)
            }
        }
        val titleTv = TextView(this).apply {
            text = "Terminal"
            setTextColor(t.fg)
            textSize = 14f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
        }
        subtitleView = TextView(this).apply {
            text = "${Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64"} • sh"
            setTextColor(t.dim)
            textSize = 10f
            typeface = Typeface.MONOSPACE
        }
        titleCol.addView(titleTv)
        titleCol.addView(subtitleView)
        topBar.addView(titleCol)

        topBar.addView(makeBarAction("A-", t.dim) { adjustFont(-1.5f) })
        topBar.addView(makeBarAction("A+", t.dim) { adjustFont(1.5f) })
        topBar.addView(makeBarAction(t.name, t.dim) { cycleTheme() })
        rootLayout.addView(topBar)

        // 2. Slim flat session tab bar
        val tabScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(t.barBg)
        }
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(UiKit.dp(this@LinuxTerminalActivity, 8), 0, UiKit.dp(this@LinuxTerminalActivity, 8), 0)
        }
        tabScroll.addView(tabBar)
        rootLayout.addView(tabScroll)
        rootLayout.addView(makeHairline(t.divider))

        // 3. Edge-to-edge terminal viewport
        outputScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isFillViewport = true
            setBackgroundColor(t.bg)
        }
        outputView = TextView(this).apply {
            setTextColor(t.fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setLineSpacing(UiKit.dp(this@LinuxTerminalActivity, 1).toFloat(), 1.08f)
            setPadding(UiKit.dp(this@LinuxTerminalActivity, 10), UiKit.dp(this@LinuxTerminalActivity, 8),
                UiKit.dp(this@LinuxTerminalActivity, 10), UiKit.dp(this@LinuxTerminalActivity, 10))
        }
        outputScroll.addView(outputView)
        rootLayout.addView(outputScroll)

        // 4. Seamless inline prompt input bar
        rootLayout.addView(makeHairline(t.divider))
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(t.bg)
            setPadding(UiKit.dp(this@LinuxTerminalActivity, 10), UiKit.dp(this@LinuxTerminalActivity, 4),
                UiKit.dp(this@LinuxTerminalActivity, 8), UiKit.dp(this@LinuxTerminalActivity, 4))
        }
        val promptLbl = TextView(this).apply {
            text = "~ $ "
            setTextColor(t.prompt)
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
        }
        cmdInput = EditText(this).apply {
            hint = ""
            setTextColor(t.fg)
            textSize = 13f
            typeface = Typeface.MONOSPACE
            background = null
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_SEND ||
                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) {
                    submitCurrentInput()
                    true
                } else false
            }
        }
        val enterBtn = makeBarAction("↵", t.prompt) { submitCurrentInput() }
        inputRow.addView(promptLbl)
        inputRow.addView(cmdInput)
        inputRow.addView(enterBtn)
        rootLayout.addView(inputRow)

        // 5. Authentic Termux 2-row flat extra-keys grid
        rootLayout.addView(makeHairline(t.divider))
        val keysBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(t.barBg)
        }
        keysBox.addView(buildKeyRow(arrayOf("ESC", "/", "-", "~", "↑", "|", "CLR"), t))
        keysBox.addView(makeHairline(t.divider))
        keysBox.addView(buildKeyRow(arrayOf("TAB", "CTRL", "^C", "←", "↓", "→", "PASTE"), t))
        rootLayout.addView(keysBox)

        setContentView(rootLayout)
    }

    private fun makeHairline(color: Int): View = View(this).apply {
        setBackgroundColor(color)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
    }

    private fun makeBarAction(label: String, textColor: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(textColor)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setPadding(UiKit.dp(this@LinuxTerminalActivity, 10), UiKit.dp(this@LinuxTerminalActivity, 6),
                UiKit.dp(this@LinuxTerminalActivity, 10), UiKit.dp(this@LinuxTerminalActivity, 6))
            setOnClickListener { onClick() }
        }
    }

    private fun buildKeyRow(keys: Array<String>, t: TermTheme): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this@LinuxTerminalActivity, 36))
        }
        for (i in keys.indices) {
            val k = keys[i]
            val btn = TextView(this).apply {
                text = k
                setTextColor(if (k == "^C") 0xFFF85149.toInt() else t.fg)
                textSize = 11f
                typeface = Typeface.MONOSPACE
                gravity = Gravity.CENTER
                setBackgroundColor(t.keyBg)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener { handleExtraKey(k) }
            }
            if (k == "CTRL") ctrlKeyBtn = btn
            row.addView(btn)
            if (i < keys.lastIndex) {
                row.addView(View(this).apply {
                    setBackgroundColor(t.divider)
                    layoutParams = LinearLayout.LayoutParams(1, ViewGroup.LayoutParams.MATCH_PARENT)
                })
            }
        }
        return row
    }

    private fun handleExtraKey(key: String) {
        val s = sessions.getOrNull(activeIdx) ?: return
        val t = curTheme()
        when (key) {
            "CTRL" -> {
                ctrlSticky = !ctrlSticky
                ctrlKeyBtn?.setBackgroundColor(if (ctrlSticky) t.keyActive else t.keyBg)
                ctrlKeyBtn?.setTextColor(if (ctrlSticky) Color.WHITE else t.fg)
            }
            "^C" -> {
                appendAnsi(s, "\u001B[31m^C\u001B[0m\n")
                restartSessionProcess(s)
            }
            "ESC" -> {
                ctrlSticky = false
                ctrlKeyBtn?.setBackgroundColor(t.keyBg)
                ctrlKeyBtn?.setTextColor(t.fg)
                cmdInput.setText("")
            }
            "TAB" -> {
                val cur = cmdInput.text.toString()
                if (cur.isEmpty()) cmdInput.append("ls ") else cmdInput.append(" ")
            }
            "↑" -> {
                if (s.history.isNotEmpty()) {
                    if (s.historyIdx < 0) s.historyIdx = s.history.size - 1
                    else if (s.historyIdx > 0) s.historyIdx--
                    cmdInput.setText(s.history[s.historyIdx])
                    cmdInput.setSelection(cmdInput.text.length)
                }
            }
            "↓" -> {
                if (s.history.isNotEmpty() && s.historyIdx >= 0) {
                    if (s.historyIdx < s.history.size - 1) {
                        s.historyIdx++
                        cmdInput.setText(s.history[s.historyIdx])
                    } else {
                        s.historyIdx = -1
                        cmdInput.setText("")
                    }
                    cmdInput.setSelection(cmdInput.text.length)
                }
            }
            "←" -> {
                val pos = (cmdInput.selectionStart - 1).coerceAtLeast(0)
                cmdInput.setSelection(pos)
            }
            "→" -> {
                val pos = (cmdInput.selectionStart + 1).coerceAtMost(cmdInput.text.length)
                cmdInput.setSelection(pos)
            }
            "|", "/", "-", "~" -> {
                val pos = cmdInput.selectionStart.coerceAtLeast(0)
                cmdInput.text.insert(pos, key)
            }
            "CLR" -> {
                s.buffer.clear()
                renderActiveSession()
            }
            "PASTE" -> {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
                if (clip.isNotEmpty()) cmdInput.append(clip)
            }
        }
    }

    private fun bootstrapAndStart() {
        createNewSession(autoStart = false)
        ioExec.execute {
            busyboxExecWorks = probeBusyboxExec()
            setupAlpineRootfsIfNeeded()
            writeShellProfile()
            ui.post {
                subtitleView?.text = buildString {
                    append(Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64")
                    append(if (busyboxExecWorks) " • busybox ash" else " • sh")
                    if (alpineReady) append(" • alpine 3.21")
                }
                val s = sessions.getOrNull(activeIdx) ?: return@post
                startShellProcess(s)
            }
        }
    }

    /**
     * Android unpacks native binaries as libbusybox.so. BusyBox inspects argv[0]
     * to decide which applet to run, so invoking it directly as "libbusybox.so"
     * causes "applet not found" + immediate exit (EPIPE). Using /system/bin/sh
     * with `exec -a busybox` sets argv[0] = "busybox" cleanly on Android mksh.
     */
    private fun probeBusyboxExec(): Boolean {
        val bb = busyboxBin ?: return false
        return try {
            val p = ProcessBuilder(
                "/system/bin/sh", "-c",
                "exec -a busybox \"${bb.absolutePath}\" echo OK"
            ).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText().trim()
            p.waitFor() == 0 && out == "OK"
        } catch (_: Exception) {
            false
        }
    }

    private fun setupAlpineRootfsIfNeeded() {
        val marker = File(alpineDir, "etc/alpine-release")
        if (marker.exists()) {
            alpineReady = true
            return
        }
        val tarGz = File(filesDir, "alpine-minirootfs-aarch64.tar.gz")
        try {
            assets.open("linux/alpine-minirootfs-aarch64.tar.gz").use { input ->
                FileOutputStream(tarGz).use { output -> input.copyTo(output) }
            }
            val cmd = if (busyboxExecWorks && busyboxBin != null) {
                "exec -a busybox \"${busyboxBin!!.absolutePath}\" tar -xzf \"${tarGz.absolutePath}\" -C \"${alpineDir.absolutePath}\""
            } else {
                "tar -xzf \"${tarGz.absolutePath}\" -C \"${alpineDir.absolutePath}\""
            }
            val p = ProcessBuilder("/system/bin/sh", "-c", cmd).redirectErrorStream(true).start()
            p.waitFor()
            tarGz.delete()
            alpineReady = marker.exists()
        } catch (_: Exception) {
            alpineReady = false
        }
    }

    private fun writeShellProfile() {
        val bbPath = busyboxBin?.absolutePath ?: ""
        val apkPath = apkBin?.absolutePath ?: ""
        val alpinePath = alpineDir.absolutePath
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
        val androidVer = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        val d = "$"

        val rc = File(homeDir, ".shrc")
        val sb = StringBuilder()
        sb.append("export HOME='").append(homeDir.absolutePath).append("'\n")
        sb.append("export ALPINE='").append(alpinePath).append("'\n")
        sb.append("export TERM='xterm-256color'\n")
        if (busyboxExecWorks && bbPath.isNotEmpty()) {
            sb.append("export BB='").append(bbPath).append("'\n")
            sb.append("busybox() { /system/bin/sh -c 'exec -a busybox \"").append(d).append("0\" \"").append(d).append("@\"' \"").append(d).append("BB\" \"").append(d).append("@\"; }\n")
            sb.append("for _a in ").append(d).append("(busybox --list 2>/dev/null); do\n")
            sb.append("  case \"").append(d).append("_a\" in *[!a-zA-Z0-9_]*|[0-9]*|ash|sh|busybox|test|echo|printf|cd|pwd|export|unset|alias|eval|exec|exit|read|set|shift|trap|umask|wait|true|false|kill|ulimit|return|break|continue|local|readonly|times|type) ;;\n")
            sb.append("  *) eval \"").append(d).append("_a() { busybox ").append(d).append("_a \\\"").append(d).append("@\\\"; }\" 2>/dev/null ;;\n")
            sb.append("  esac\n")
            sb.append("done\n")
        }
        if (apkPath.isNotEmpty()) {
            sb.append("apk() { '").append(apkPath).append("' --root \"").append(d).append("ALPINE\" --no-chown --allow-untrusted \"").append(d).append("@\"; }\n")
        }
        sb.append("alpine-status() {\n")
        sb.append("  [ -f \"").append(d).append("ALPINE/etc/alpine-release\" ] && echo \"Alpine : ").append(d).append("(cat \"").append(d).append("ALPINE/etc/alpine-release\")\" || echo 'Alpine : not extracted'\n")
        sb.append("  echo \"Rootfs : ").append(d).append("ALPINE\"\n")
        sb.append("  echo \"Shell  : ${if (busyboxExecWorks) "BusyBox 1.37.0 (ash)" else "/system/bin/sh"}\"\n")
        sb.append("}\n")
        sb.append("neofetch() {\n")
        sb.append("  printf '\\033[1;36m").append(deviceModel).append("\\033[0m\\n'\n")
        sb.append("  printf 'OS     : ").append(androidVer).append("\\n'\n")
        sb.append("  printf 'Kernel : %s (%s)\\n' \"").append(d).append("(uname -r)\" \"").append(d).append("(uname -m)\"\n")
        sb.append("  printf 'Shell  : ${if (busyboxExecWorks) "busybox ash" else "mksh"}'\n")
        sb.append("  [ -f \"").append(d).append("ALPINE/etc/alpine-release\" ] && printf ' • alpine %s\\n' \"").append(d).append("(cat \"").append(d).append("ALPINE/etc/alpine-release\")\" || printf '\\n'\n")
        sb.append("}\n")
        sb.append("cd \"").append(d).append("HOME\"\n")
        rc.writeText(sb.toString())
    }

    private fun createNewSession(autoStart: Boolean = true) {
        val s = TerminalSession(nextSessionId++, "${sessions.size + 1}")
        sessions.add(s)
        activeIdx = sessions.lastIndex
        refreshTabs()
        appendAnsi(
            s,
            "\u001B[90mSpecLab Linux (${Build.MODEL} • ${Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64"})\u001B[0m\n"
        )
        renderActiveSession()
        if (autoStart) startShellProcess(s)
    }

    private fun startShellProcess(s: TerminalSession) {
        if (s.starting || s.alive) return
        s.starting = true
        ioExec.execute {
            try {
                val bb = busyboxBin
                val pb = if (busyboxExecWorks && bb != null) {
                    ProcessBuilder("/system/bin/sh", "-c", "exec -a busybox \"${bb.absolutePath}\" ash")
                } else {
                    ProcessBuilder("/system/bin/sh")
                }
                pb.directory(homeDir)
                pb.redirectErrorStream(true)
                val env = pb.environment()
                env["HOME"] = homeDir.absolutePath
                env["ALPINE"] = alpineDir.absolutePath
                env["TERM"] = "xterm-256color"
                env["PATH"] = "/system/bin:/system/xbin:/vendor/bin:${homeDir.absolutePath}/bin"

                val proc = pb.start()
                s.process = proc
                s.stdin = OutputStreamWriter(proc.outputStream)
                s.alive = true
                s.starting = false

                // Source profile safely on the running shell
                val rcFile = File(homeDir, ".shrc")
                if (rcFile.exists()) {
                    try {
                        s.stdin?.write(". \"${rcFile.absolutePath}\" 2>/dev/null\n")
                        s.stdin?.flush()
                    } catch (_: Exception) {}
                }

                val reader = BufferedReader(InputStreamReader(proc.inputStream))
                val buf = CharArray(2048)
                while (true) {
                    val n = reader.read(buf)
                    if (n < 0) break
                    val chunk = String(buf, 0, n)
                    ui.post { appendAnsi(s, chunk) }
                }
                s.alive = false
                ui.post { appendAnsi(s, "\n\u001B[90m[process exited]\u001B[0m\n") }
            } catch (e: Exception) {
                s.alive = false
                s.starting = false
                ui.post { appendAnsi(s, "\n\u001B[31m${e.message}\u001B[0m\n") }
            }
        }
    }

    private fun restartSessionProcess(s: TerminalSession) {
        try { s.stdin?.close() } catch (_: Exception) {}
        try { s.process?.destroy() } catch (_: Exception) {}
        s.alive = false
        s.starting = false
        startShellProcess(s)
    }

    private fun submitCurrentInput() {
        val raw = cmdInput.text.toString()
        cmdInput.setText("")
        if (ctrlSticky && raw.length == 1) {
            ctrlSticky = false
            val t = curTheme()
            ctrlKeyBtn?.setBackgroundColor(t.keyBg)
            ctrlKeyBtn?.setTextColor(t.fg)
            when (raw.lowercase(Locale.US)) {
                "c" -> { handleExtraKey("^C"); return }
                "l" -> { handleExtraKey("CLR"); return }
            }
        }
        runCommand(raw)
    }

    private fun runCommand(rawCmd: String) {
        val cmd = rawCmd.trim()
        val s = sessions.getOrNull(activeIdx) ?: return
        if (cmd.isEmpty()) return

        if (s.history.isEmpty() || s.history.last() != cmd) {
            s.history.add(cmd)
            if (s.history.size > 100) s.history.removeAt(0)
        }
        s.historyIdx = -1

        appendAnsi(s, "\u001B[32m~\u001B[0m \u001B[90m$\u001B[0m $cmd\n")

        if (cmd == "clear") {
            s.buffer.clear()
            renderActiveSession()
            return
        }
        if (cmd.startsWith("speclab")) {
            handleSpecLabBuiltin(s, cmd)
            return
        }

        ioExec.execute {
            try {
                if (!s.alive || s.stdin == null) {
                    startShellProcess(s)
                    Thread.sleep(200)
                }
                s.stdin?.write(cmd + "\n")
                s.stdin?.flush()
            } catch (_: Exception) {
                // Auto-recover cleanly into /system/bin/sh if pipe ever closed
                busyboxExecWorks = false
                startShellProcess(s)
                Thread.sleep(200)
                try {
                    s.stdin?.write(cmd + "\n")
                    s.stdin?.flush()
                } catch (e2: Exception) {
                    ui.post { appendAnsi(s, "\u001B[31m${e2.message}\u001B[0m\n") }
                }
            }
        }
    }

    private fun handleSpecLabBuiltin(s: TerminalSession, cmd: String) {
        val sub = cmd.removePrefix("speclab").trim().lowercase(Locale.US)
        val out = when (sub) {
            "", "help" -> "speclab info | battery | thermal | alpine\n"
            "info" -> {
                val ram = HardwareCollector.getRamUsedPercent(this)
                val bat = HardwareCollector.getBatteryLevel(this)
                val temp = UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this))
                val mhz = HardwareCollector.getAvgCpuMHz()
                "Device  : ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})\n" +
                    "OS      : Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
                    "CPU Avg : ${if (mhz > 0) "$mhz MHz" else "Active"}  |  Thermal: $temp\n" +
                    "RAM     : $ram%  |  Battery: $bat%\n"
            }
            "battery" -> "Battery : ${HardwareCollector.getBatteryLevel(this)}%  |  ${UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this))}\n"
            "thermal" -> "Thermal : ${UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this))}\n"
            "alpine" -> {
                val rel = File(alpineDir, "etc/alpine-release").takeIf { it.exists() }?.readText()?.trim() ?: "not extracted"
                "Alpine  : $rel\nRootfs  : ${alpineDir.absolutePath}\nBusyBox : ${if (busyboxExecWorks) "active (1.37.0)" else "fallback (/system/bin/sh)"}\n"
            }
            else -> "speclab: unknown command '$sub'\n"
        }
        appendAnsi(s, out)
    }

    private fun appendAnsi(s: TerminalSession, text: String) {
        val t = curTheme()
        var curColor: Int? = null
        var curBold = false
        var i = 0
        val len = text.length

        while (i < len) {
            if (text[i] == '\u001B' && i + 1 < len && text[i + 1] == '[') {
                val mIdx = text.indexOf('m', i + 2)
                if (mIdx > 0 && mIdx - i < 20) {
                    val codes = text.substring(i + 2, mIdx).split(';')
                    for (c in codes) {
                        when (c.toIntOrNull() ?: 0) {
                            0 -> { curColor = null; curBold = false }
                            1 -> curBold = true
                            30 -> curColor = 0xFF4B5563.toInt()
                            31 -> curColor = 0xFFF85149.toInt()
                            32 -> curColor = t.prompt
                            33 -> curColor = 0xFFD29922.toInt()
                            34 -> curColor = 0xFF58A6FF.toInt()
                            35 -> curColor = 0xFFBC8CFF.toInt()
                            36 -> curColor = 0xFF39C5CF.toInt()
                            37 -> curColor = t.fg
                            90 -> curColor = t.dim
                        }
                    }
                    i = mIdx + 1
                    continue
                }
            }
            var nextEsc = text.indexOf('\u001B', i)
            if (nextEsc < 0) nextEsc = len
            val seg = text.substring(i, nextEsc)
            val start = s.buffer.length
            s.buffer.append(seg)
            val end = s.buffer.length
            if (curColor != null) {
                s.buffer.setSpan(ForegroundColorSpan(curColor), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (curBold) {
                s.buffer.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            i = nextEsc
        }

        if (s.buffer.length > 90000) {
            s.buffer.delete(0, s.buffer.length - 65000)
        }
        if (sessions.getOrNull(activeIdx) === s) {
            renderActiveSession()
        }
    }

    private fun renderActiveSession() {
        val s = sessions.getOrNull(activeIdx) ?: return
        outputView.text = s.buffer
        outputScroll.post { outputScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun refreshTabs() {
        tabBar.removeAllViews()
        val t = curTheme()
        for (i in sessions.indices) {
            val sel = i == activeIdx
            val tab = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(UiKit.dp(this@LinuxTerminalActivity, 12), UiKit.dp(this@LinuxTerminalActivity, 6),
                    UiKit.dp(this@LinuxTerminalActivity, 10), UiKit.dp(this@LinuxTerminalActivity, 6))
                setBackgroundColor(if (sel) t.bg else t.barBg)
                setOnClickListener {
                    activeIdx = i
                    refreshTabs()
                    renderActiveSession()
                }
            }
            val lbl = TextView(this).apply {
                text = "sh:${sessions[i].title}"
                setTextColor(if (sel) t.fg else t.dim)
                textSize = 11.5f
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, if (sel) Typeface.BOLD else Typeface.NORMAL)
            }
            tab.addView(lbl)
            if (sessions.size > 1) {
                val close = TextView(this).apply {
                    text = " ×"
                    setTextColor(t.dim)
                    textSize = 11.5f
                    setOnClickListener {
                        try { sessions[i].process?.destroy() } catch (_: Exception) {}
                        sessions.removeAt(i)
                        activeIdx = activeIdx.coerceAtMost(sessions.lastIndex)
                        refreshTabs()
                        renderActiveSession()
                    }
                }
                tab.addView(close)
            }
            tabBar.addView(tab)
        }
        tabBar.addView(makeBarAction("+", t.dim) { createNewSession(autoStart = true) })
    }

    private fun adjustFont(delta: Float) {
        fontSizeSp = (fontSizeSp + delta).coerceIn(9f, 20f)
        UiKit.prefs(this).edit().putFloat("term_font_sp", fontSizeSp).apply()
        outputView.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
    }

    private fun cycleTheme() {
        themeIdx = (themeIdx + 1) % themes.size
        UiKit.prefs(this).edit().putInt("term_theme_idx", themeIdx).apply()
        buildUi()
        refreshTabs()
        renderActiveSession()
        Toast.makeText(this, curTheme().name, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        for (s in sessions) {
            try { s.process?.destroy() } catch (_: Exception) {}
        }
        ioExec.shutdownNow()
        super.onDestroy()
    }
}
