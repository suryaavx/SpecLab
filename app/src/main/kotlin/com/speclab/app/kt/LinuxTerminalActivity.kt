package com.speclab.app.kt

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.Editable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextWatcher
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * SpecLab Linux Terminal — Termux-class multi-session terminal emulator backed by
 * arm64-v8a BusyBox 1.37.0 (exec -a busybox), Alpine Linux 3.21.3 rootfs, and apk.static,
 * featuring a slide-out session drawer, 8 color schemes, pinch-to-zoom, 2-row + symbol
 * Termux extra keys, real TAB completion, persistent history, wake lock, fullscreen,
 * scrollback search, transcript export, and Termux-compatible CLI commands (pkg, termux-*).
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
        TermTheme("Termux",    0xFF000000.toInt(), 0xFF0C0C0C.toInt(), 0xFF222222.toInt(), 0xFFFFFFFF.toInt(), 0xFF4AF626.toInt(), 0xFF888888.toInt(), 0xFF141414.toInt(), 0xFF238636.toInt()),
        TermTheme("AMOLED",    0xFF000000.toInt(), 0xFF0D1117.toInt(), 0xFF21262D.toInt(), 0xFFE6EDF3.toInt(), 0xFF3FB950.toInt(), 0xFF6E7681.toInt(), 0xFF161B22.toInt(), 0xFF238636.toInt()),
        TermTheme("Dracula",   0xFF282A36.toInt(), 0xFF21222C.toInt(), 0xFF44475A.toInt(), 0xFFF8F8F2.toInt(), 0xFF50FA7B.toInt(), 0xFF6272A4.toInt(), 0xFF343746.toInt(), 0xFFBD93F9.toInt()),
        TermTheme("Nord",      0xFF2E3440.toInt(), 0xFF272C36.toInt(), 0xFF3B4252.toInt(), 0xFFD8DEE9.toInt(), 0xFF88C0D0.toInt(), 0xFF616E88.toInt(), 0xFF3B4252.toInt(), 0xFF5E81AC.toInt()),
        TermTheme("Solarized", 0xFF002B36.toInt(), 0xFF073642.toInt(), 0xFF0D4452.toInt(), 0xFF93A1A1.toInt(), 0xFF859900.toInt(), 0xFF586E75.toInt(), 0xFF073642.toInt(), 0xFF2AA198.toInt()),
        TermTheme("Gruvbox",   0xFF282828.toInt(), 0xFF1D2021.toInt(), 0xFF3C3836.toInt(), 0xFFEBDBB2.toInt(), 0xFFB8BB26.toInt(), 0xFF928374.toInt(), 0xFF32302F.toInt(), 0xFFD79921.toInt()),
        TermTheme("Monokai",   0xFF272822.toInt(), 0xFF1E1F1C.toInt(), 0xFF3E3D32.toInt(), 0xFFF8F8F2.toInt(), 0xFFA6E22E.toInt(), 0xFF75715E.toInt(), 0xFF34352F.toInt(), 0xFFF92672.toInt()),
        TermTheme("Light",     0xFFF6F4EF.toInt(), 0xFFEBE7DF.toInt(), 0xFFD6D0C4.toInt(), 0xFF1F2328.toInt(), 0xFF0D9488.toInt(), 0xFF656D76.toInt(), 0xFFE6E2D8.toInt(), 0xFF0D9488.toInt())
    )

    private inner class TerminalSession(
        val id: Int,
        var title: String,
        val failsafe: Boolean = false
    ) {
        val buffer = SpannableStringBuilder()
        val history = ArrayList<String>()
        var historyIdx = -1
        var cwd: String = "~"
        var ansiColor: Int? = null
        var ansiBg: Int? = null
        var ansiBold = false
        var ansiUnderline = false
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
    private var showExtraKeys = true
    private var showSymbolStrip = true
    private var keepScreenOn = false
    private var fullscreenMode = false
    private var wakeLockHeld = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var ctrlSticky = false
    private var altSticky = false
    private var drawerOpen = false
    private var searchBarVisible = false

    private val ui = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newCachedThreadPool()

    private lateinit var frameRoot: FrameLayout
    private lateinit var mainColumn: LinearLayout
    private lateinit var tabBar: LinearLayout
    private lateinit var outputScroll: ScrollView
    private lateinit var outputView: TextView
    private lateinit var promptLbl: TextView
    private lateinit var cmdInput: EditText
    private lateinit var keysBox: LinearLayout
    private lateinit var searchBar: LinearLayout
    private lateinit var searchInput: EditText
    private lateinit var searchStatus: TextView
    private lateinit var drawerOverlay: FrameLayout
    private lateinit var drawerContent: LinearLayout
    private var ctrlKeyBtn: TextView? = null
    private var altKeyBtn: TextView? = null
    private var subtitleView: TextView? = null
    private lateinit var scaleDetector: ScaleGestureDetector

    private lateinit var homeDir: File
    private lateinit var alpineDir: File
    private lateinit var historyFile: File
    private var busyboxBin: File? = null
    private var apkBin: File? = null
    @Volatile private var busyboxExecWorks = false
    @Volatile private var alpineReady = false
    private var cachedApplets: List<String> = emptyList()

    companion object {
        private const val PWD_MARKER = "__SPECLAB_PWD__:"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = UiKit.prefs(this)
        themeIdx = prefs.getInt("term_theme_idx", 0).coerceIn(0, themes.lastIndex)
        fontSizeSp = prefs.getFloat("term_font_sp", 12.5f).coerceIn(8f, 24f)
        showExtraKeys = prefs.getBoolean("term_extra_keys", true)
        showSymbolStrip = prefs.getBoolean("term_symbol_strip", true)
        keepScreenOn = prefs.getBoolean("term_keep_screen_on", false)
        fullscreenMode = prefs.getBoolean("term_fullscreen", false)

        homeDir = File(filesDir, "linux_home").apply { mkdirs() }
        alpineDir = File(filesDir, "alpine_rootfs").apply { mkdirs() }
        historyFile = File(homeDir, ".sh_history")

        val libDir = File(applicationInfo.nativeLibraryDir)
        busyboxBin = File(libDir, "libbusybox.so").takeIf { it.exists() && it.canExecute() }
        apkBin = File(libDir, "libapk.so").takeIf { it.exists() && it.canExecute() }

        scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                if (factor in 0.85f..1.15f) {
                    val next = (fontSizeSp * factor).coerceIn(8f, 24f)
                    if (kotlin.math.abs(next - fontSizeSp) >= 0.25f) {
                        fontSizeSp = next
                        outputView.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
                        UiKit.prefs(this@LinuxTerminalActivity).edit().putFloat("term_font_sp", fontSizeSp).apply()
                    }
                }
                return true
            }
        })

        buildUi()
        applyWindowFlags()
        bootstrapAndStart()
    }

    private fun curTheme(): TermTheme = themes[themeIdx]

    private fun applyWindowFlags() {
        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (fullscreenMode) window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
    }

    private fun buildUi() {
        val t = curTheme()
        window.statusBarColor = t.barBg
        window.navigationBarColor = t.barBg

        frameRoot = FrameLayout(this).apply {
            fitsSystemWindows = true
            setBackgroundColor(t.bg)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        mainColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(t.bg)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // 1. Minimal flat Termux header bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(t.barBg)
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }

        topBar.addView(makeBarAction("☰", t.fg) { toggleDrawer(true) })
        topBar.addView(makeBarAction("‹", t.dim) { finish() })

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(4)
            }
        }
        val titleTv = TextView(this).apply {
            text = "SpecLab Termux"
            setTextColor(t.fg)
            textSize = 13.5f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            isSingleLine = true
        }
        subtitleView = TextView(this).apply {
            text = buildSubtitle()
            setTextColor(t.dim)
            textSize = 10f
            typeface = Typeface.MONOSPACE
            isSingleLine = true
        }
        titleCol.addView(titleTv)
        titleCol.addView(subtitleView)
        topBar.addView(titleCol)

        topBar.addView(makeBarAction("⌕", t.dim) { toggleSearchBar() })
        topBar.addView(makeBarAction("A-", t.dim) { adjustFont(-1.5f) })
        topBar.addView(makeBarAction("A+", t.dim) { adjustFont(1.5f) })
        topBar.addView(makeBarAction("⋮", t.fg) { showMoreMenu() })
        mainColumn.addView(topBar)

        // 2. Slim flat session tab bar
        val tabScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(t.barBg)
        }
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
        }
        tabScroll.addView(tabBar)
        mainColumn.addView(tabScroll)
        mainColumn.addView(makeHairline(t.divider))

        // 2b. Optional scrollback search bar
        searchBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(t.barBg)
            setPadding(dp(10), dp(4), dp(8), dp(4))
            visibility = if (searchBarVisible) View.VISIBLE else View.GONE
        }
        searchInput = EditText(this).apply {
            hint = "Search output..."
            setHintTextColor(t.dim)
            setTextColor(t.fg)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            background = null
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    highlightSearch(s?.toString() ?: "")
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        searchStatus = TextView(this).apply {
            text = ""
            setTextColor(t.dim)
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(dp(6), 0, dp(6), 0)
        }
        searchBar.addView(searchInput)
        searchBar.addView(searchStatus)
        searchBar.addView(makeBarAction("✕", t.dim) { toggleSearchBar(false) })
        mainColumn.addView(searchBar)

        // 3. Edge-to-edge terminal viewport with pinch-to-zoom & long-press menu
        outputScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isFillViewport = true
            setBackgroundColor(t.bg)
            setOnTouchListener { _, ev ->
                scaleDetector.onTouchEvent(ev)
                false
            }
        }
        outputView = TextView(this).apply {
            setTextColor(t.fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setLineSpacing(dp(1).toFloat(), 1.08f)
            setPadding(dp(10), dp(8), dp(10), dp(10))
            setOnClickListener { focusInputAndShowKeyboard() }
        }
        outputScroll.addView(outputView)
        mainColumn.addView(outputScroll)

        // 4. Seamless inline prompt input bar with live CWD
        mainColumn.addView(makeHairline(t.divider))
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(t.bg)
            setPadding(dp(10), dp(4), dp(6), dp(4))
        }
        promptLbl = TextView(this).apply {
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
            imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_SEND ||
                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) {
                    submitCurrentInput()
                    true
                } else false
            }
            setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_DOWN) {
                    if (event.isCtrlPressed) {
                        when (keyCode) {
                            KeyEvent.KEYCODE_C -> { handleExtraKey("^C"); return@setOnKeyListener true }
                            KeyEvent.KEYCODE_L -> { handleExtraKey("CLR"); return@setOnKeyListener true }
                            KeyEvent.KEYCODE_D -> { handleExtraKey("^D"); return@setOnKeyListener true }
                            KeyEvent.KEYCODE_U -> { setText(""); return@setOnKeyListener true }
                            KeyEvent.KEYCODE_A -> { setSelection(0); return@setOnKeyListener true }
                            KeyEvent.KEYCODE_E -> { setSelection(text.length); return@setOnKeyListener true }
                        }
                    }
                    when (keyCode) {
                        KeyEvent.KEYCODE_TAB -> { handleExtraKey("TAB"); return@setOnKeyListener true }
                        KeyEvent.KEYCODE_DPAD_UP -> { handleExtraKey("↑"); return@setOnKeyListener true }
                        KeyEvent.KEYCODE_DPAD_DOWN -> { handleExtraKey("↓"); return@setOnKeyListener true }
                    }
                }
                false
            }
        }
        val enterBtn = makeBarAction("↵", t.prompt) { submitCurrentInput() }
        inputRow.addView(promptLbl)
        inputRow.addView(cmdInput)
        inputRow.addView(enterBtn)
        mainColumn.addView(inputRow)

        // 5. Authentic Termux Extra Keys (2 main rows + scrollable symbols strip)
        keysBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(t.barBg)
            visibility = if (showExtraKeys) View.VISIBLE else View.GONE
        }
        if (showSymbolStrip) {
            keysBox.addView(makeHairline(t.divider))
            keysBox.addView(buildSymbolStrip(t))
        }
        keysBox.addView(makeHairline(t.divider))
        keysBox.addView(buildKeyRow(arrayOf("ESC", "/", "-", "HOME", "↑", "END", "PGUP"), t))
        keysBox.addView(makeHairline(t.divider))
        keysBox.addView(buildKeyRow(arrayOf("TAB", "CTRL", "ALT", "←", "↓", "→", "PGDN"), t))
        mainColumn.addView(keysBox)

        frameRoot.addView(mainColumn)

        // 6. Authentic Termux Left Navigation Drawer (overlay)
        drawerOverlay = FrameLayout(this).apply {
            setBackgroundColor(0x99000000.toInt())
            visibility = if (drawerOpen) View.VISIBLE else View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { toggleDrawer(false) }
        }
        drawerContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(t.barBg)
            val w = (resources.displayMetrics.widthPixels * 0.78f).toInt().coerceAtMost(dp(300))
            layoutParams = FrameLayout.LayoutParams(w, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START)
            isClickable = true
        }
        drawerOverlay.addView(drawerContent)
        frameRoot.addView(drawerOverlay)

        setContentView(frameRoot)
        rebuildDrawer()
    }

    private fun buildSubtitle(): String = buildString {
        append(Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64")
        append(if (busyboxExecWorks) " • busybox ash" else " • sh")
        if (alpineReady) append(" • alpine 3.21")
        if (wakeLockHeld) append(" • WL")
    }

    private fun buildSymbolStrip(t: TermTheme): HorizontalScrollView {
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(t.keyBg)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32))
        }
        val items = arrayOf("^C", "^D", "CLR", "PASTE", "~", "|", ">", "<", "&", "*", ";", "$", "\"", "'", "()", "[]", "{}")
        for (i in items.indices) {
            val sym = items[i]
            val btn = TextView(this).apply {
                text = sym
                setTextColor(
                    when (sym) {
                        "^C", "^D" -> 0xFFF85149.toInt()
                        "PASTE", "CLR" -> t.prompt
                        else -> t.fg
                    }
                )
                textSize = 11f
                typeface = Typeface.MONOSPACE
                gravity = Gravity.CENTER
                setPadding(dp(11), dp(4), dp(11), dp(4))
                setOnClickListener { handleExtraKey(sym) }
            }
            row.addView(btn)
            if (i < items.lastIndex) {
                row.addView(View(this).apply {
                    setBackgroundColor(t.divider)
                    layoutParams = LinearLayout.LayoutParams(1, dp(18))
                })
            }
        }
        scroll.addView(row)
        return scroll
    }

    private fun rebuildDrawer() {
        if (!::drawerContent.isInitialized) return
        drawerContent.removeAllViews()
        val t = curTheme()

        // Drawer header
        val hdr = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(12))
            setBackgroundColor(t.bg)
        }
        hdr.addView(TextView(this).apply {
            text = "SpecLab Termux"
            setTextColor(t.prompt)
            textSize = 15f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
        })
        hdr.addView(TextView(this).apply {
            text = buildSubtitle()
            setTextColor(t.dim)
            textSize = 10.5f
            typeface = Typeface.MONOSPACE
            setPadding(0, dp(2), 0, 0)
        })
        drawerContent.addView(hdr)
        drawerContent.addView(makeHairline(t.divider))

        // Scrollable sessions + Termux options
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }

        // Sessions section
        list.addView(makeDrawerSection("SESSIONS (${sessions.size})", t))
        for (i in sessions.indices) {
            val s = sessions[i]
            val sel = i == activeIdx
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(if (sel) t.keyBg else Color.TRANSPARENT)
                setPadding(dp(16), dp(10), dp(12), dp(10))
                setOnClickListener {
                    activeIdx = i
                    refreshTabs()
                    renderActiveSession()
                    toggleDrawer(false)
                }
                setOnLongClickListener {
                    showRenameSessionDialog(s)
                    true
                }
            }
            val title = TextView(this).apply {
                text = (if (sel) "▸ " else "  ") + "sh:${s.title}" + (if (s.failsafe) " [failsafe]" else "")
                setTextColor(if (sel) t.prompt else t.fg)
                textSize = 12.5f
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, if (sel) Typeface.BOLD else Typeface.NORMAL)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            row.addView(title)
            if (sessions.size > 1) {
                row.addView(TextView(this).apply {
                    text = "✕"
                    setTextColor(t.dim)
                    textSize = 12f
                    setPadding(dp(10), dp(2), dp(6), dp(2))
                    setOnClickListener {
                        closeSessionAt(i)
                        rebuildDrawer()
                    }
                })
            }
            list.addView(row)
        }

        // Session actions
        list.addView(makeHairline(t.divider))
        list.addView(makeDrawerSection("TERMINAL OPTIONS", t))

        list.addView(makeDrawerItem("New Session", "+ sh", t) {
            createNewSession(autoStart = true, failsafe = false)
            toggleDrawer(false)
        })
        list.addView(makeDrawerItem("New Failsafe Session", "/system/bin/sh", t) {
            createNewSession(autoStart = true, failsafe = true)
            toggleDrawer(false)
        })
        list.addView(makeDrawerItem("Color Scheme", t.name, t) {
            toggleDrawer(false)
            showThemePicker()
        })
        list.addView(makeDrawerItem("Extra Keys Bar", if (showExtraKeys) "ON" else "OFF", t) {
            showExtraKeys = !showExtraKeys
            UiKit.prefs(this).edit().putBoolean("term_extra_keys", showExtraKeys).apply()
            keysBox.visibility = if (showExtraKeys) View.VISIBLE else View.GONE
            rebuildDrawer()
        })
        list.addView(makeDrawerItem("Symbol Quick Strip", if (showSymbolStrip) "ON" else "OFF", t) {
            showSymbolStrip = !showSymbolStrip
            UiKit.prefs(this).edit().putBoolean("term_symbol_strip", showSymbolStrip).apply()
            buildUi()
            refreshTabs()
            renderActiveSession()
        })
        list.addView(makeDrawerItem("Keep Screen On", if (keepScreenOn) "ON" else "OFF", t) {
            keepScreenOn = !keepScreenOn
            UiKit.prefs(this).edit().putBoolean("term_keep_screen_on", keepScreenOn).apply()
            applyWindowFlags()
            rebuildDrawer()
        })
        list.addView(makeDrawerItem("Acquire Wake Lock", if (wakeLockHeld) "HELD" else "OFF", t) {
            toggleWakeLock()
            rebuildDrawer()
        })
        list.addView(makeDrawerItem("Fullscreen Mode", if (fullscreenMode) "ON" else "OFF", t) {
            fullscreenMode = !fullscreenMode
            UiKit.prefs(this).edit().putBoolean("term_fullscreen", fullscreenMode).apply()
            applyWindowFlags()
            rebuildDrawer()
        })
        list.addView(makeDrawerItem("Toggle Keyboard", "IME", t) {
            toggleDrawer(false)
            toggleSoftKeyboard()
        })
        list.addView(makeDrawerItem("Quick Commands", "pkg / info", t) {
            toggleDrawer(false)
            showQuickCommandsSheet()
        })

        scroll.addView(list)
        drawerContent.addView(scroll)

        // Bottom Termux-style two-button bar: KEYBOARD | NEW SESSION
        drawerContent.addView(makeHairline(t.divider))
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(t.bg)
        }
        val kbBtn = TextView(this).apply {
            text = "KEYBOARD"
            setTextColor(t.fg)
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(13), dp(8), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                toggleDrawer(false)
                toggleSoftKeyboard()
            }
        }
        val newBtn = TextView(this).apply {
            text = "NEW SESSION"
            setTextColor(t.prompt)
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(13), dp(8), dp(13))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                createNewSession(autoStart = true, failsafe = false)
                toggleDrawer(false)
            }
        }
        bottomBar.addView(kbBtn)
        bottomBar.addView(View(this).apply {
            setBackgroundColor(t.divider)
            layoutParams = LinearLayout.LayoutParams(1, ViewGroup.LayoutParams.MATCH_PARENT)
        })
        bottomBar.addView(newBtn)
        drawerContent.addView(bottomBar)
    }

    private fun makeDrawerSection(title: String, t: TermTheme): TextView = TextView(this).apply {
        text = title
        setTextColor(t.dim)
        textSize = 10f
        typeface = Typeface.MONOSPACE
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(16), dp(10), dp(16), dp(4))
    }

    private fun makeDrawerItem(label: String, value: String, t: TermTheme, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener { onClick() }
            addView(TextView(this@LinuxTerminalActivity).apply {
                text = label
                setTextColor(t.fg)
                textSize = 12.5f
                typeface = Typeface.MONOSPACE
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(TextView(this@LinuxTerminalActivity).apply {
                text = value
                setTextColor(if (value == "ON" || value == "HELD") t.prompt else t.dim)
                textSize = 11f
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
            })
        }
    }

    private fun toggleDrawer(open: Boolean) {
        drawerOpen = open
        if (open) rebuildDrawer()
        drawerOverlay.visibility = if (open) View.VISIBLE else View.GONE
    }

    private fun toggleSearchBar(force: Boolean? = null) {
        searchBarVisible = force ?: !searchBarVisible
        searchBar.visibility = if (searchBarVisible) View.VISIBLE else View.GONE
        if (searchBarVisible) {
            searchInput.requestFocus()
        } else {
            searchInput.setText("")
            renderActiveSession()
        }
    }

    private fun highlightSearch(query: String) {
        val s = sessions.getOrNull(activeIdx) ?: return
        if (query.isEmpty()) {
            searchStatus.text = ""
            outputView.text = s.buffer
            return
        }
        val copy = SpannableStringBuilder(s.buffer)
        val lower = copy.toString().lowercase(Locale.US)
        val q = query.lowercase(Locale.US)
        var idx = 0
        var count = 0
        while (true) {
            val found = lower.indexOf(q, idx)
            if (found < 0) break
            copy.setSpan(BackgroundColorSpan(0x88D29922.toInt()), found, found + q.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            count++
            idx = found + q.length
        }
        searchStatus.text = "$count"
        outputView.text = copy
    }

    private fun showMoreMenu() {
        val items = arrayOf(
            "Copy All Output",
            "Paste from Clipboard",
            "Share Session Transcript",
            "Save Transcript to ~/session.log",
            "Search in Output",
            "Quick Commands (pkg / termux-*)",
            "Color Scheme (${curTheme().name})",
            "Kill Process (^C)",
            "Reset Terminal",
            "Clear Scrollback",
            "Toggle Extra Keys",
            "Rename Current Session"
        )
        UiKit.dialogBuilder(this)
            .setTitle("Terminal Actions")
            .setItems(items) { _, which ->
                val s = sessions.getOrNull(activeIdx)
                when (which) {
                    0 -> copyAllOutput()
                    1 -> handleExtraKey("PASTE")
                    2 -> shareTranscript()
                    3 -> saveTranscriptToFile()
                    4 -> toggleSearchBar(true)
                    5 -> showQuickCommandsSheet()
                    6 -> showThemePicker()
                    7 -> handleExtraKey("^C")
                    8 -> if (s != null) {
                        s.buffer.clear()
                        restartSessionProcess(s)
                        appendAnsi(s, "\u001B[90m[terminal reset]\u001B[0m\n")
                    }
                    9 -> handleExtraKey("CLR")
                    10 -> {
                        showExtraKeys = !showExtraKeys
                        UiKit.prefs(this).edit().putBoolean("term_extra_keys", showExtraKeys).apply()
                        keysBox.visibility = if (showExtraKeys) View.VISIBLE else View.GONE
                    }
                    11 -> if (s != null) showRenameSessionDialog(s)
                }
            }
            .show()
    }

    private fun showThemePicker() {
        val names = themes.mapIndexed { idx, th ->
            if (idx == themeIdx) "✓ ${th.name}" else "   ${th.name}"
        }.toTypedArray()
        UiKit.dialogBuilder(this)
            .setTitle("Terminal Color Scheme")
            .setItems(names) { _, which ->
                themeIdx = which
                UiKit.prefs(this).edit().putInt("term_theme_idx", themeIdx).apply()
                buildUi()
                refreshTabs()
                renderActiveSession()
                Toast.makeText(this, "Theme: ${curTheme().name}", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun showRenameSessionDialog(s: TerminalSession) {
        val input = EditText(this).apply {
            setText(s.title)
            setSelection(text.length)
            setTextColor(UiKit.textPrimary(this@LinuxTerminalActivity))
        }
        UiKit.dialogBuilder(this)
            .setTitle("Rename Session")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    s.title = name.take(18)
                    refreshTabs()
                    rebuildDrawer()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showQuickCommandsSheet() {
        val cmds = arrayOf(
            "neofetch" to "System & kernel overview",
            "termux-info" to "Termux-compatible environment info",
            "speclab info" to "Live CPU, RAM, thermal & battery",
            "pkg update" to "Update Alpine package index (apk)",
            "pkg search python" to "Search Alpine packages",
            "alpine-status" to "Check Alpine 3.21 rootfs & BusyBox",
            "termux-setup-storage" to "Link ~/storage to shared storage",
            "busybox --list" to "List all 300+ bundled Linux applets",
            "ls -la" to "List files in current directory",
            "df -h" to "Show mounted filesystems & free space",
            "free -h" to "Show memory usage",
            "ip addr" to "Show network interfaces",
            "ps" to "List running processes"
        )
        val labels = cmds.map { "${it.first}  —  ${it.second}" }.toTypedArray()
        UiKit.dialogBuilder(this)
            .setTitle("Quick Commands")
            .setItems(labels) { _, which ->
                runCommand(cmds[which].first)
            }
            .show()
    }

    private fun copyAllOutput() {
        val s = sessions.getOrNull(activeIdx) ?: return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("SpecLab Terminal", s.buffer.toString()))
        Toast.makeText(this, "Copied session output", Toast.LENGTH_SHORT).show()
    }

    private fun shareTranscript() {
        val s = sessions.getOrNull(activeIdx) ?: return
        val text = s.buffer.toString()
        if (text.isBlank()) {
            Toast.makeText(this, "Nothing to share", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "SpecLab Terminal Transcript")
                putExtra(Intent.EXTRA_TEXT, text.takeLast(60000))
            }
            startActivity(Intent.createChooser(intent, "Share Terminal Transcript"))
        } catch (_: Throwable) {
            Toast.makeText(this, "No share target available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveTranscriptToFile() {
        val s = sessions.getOrNull(activeIdx) ?: return
        try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val out = File(homeDir, "session_$stamp.log")
            out.writeText(s.buffer.toString())
            appendAnsi(s, "\u001B[32mSaved transcript:\u001B[0m ${out.absolutePath}\n")
        } catch (e: Exception) {
            Toast.makeText(this, "Save failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleWakeLock() {
        if (wakeLockHeld) {
            try { wakeLock?.let { if (it.isHeld) it.release() } } catch (_: Throwable) {}
            wakeLockHeld = false
            Toast.makeText(this, "Wake lock released", Toast.LENGTH_SHORT).show()
        } else {
            try {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SpecLab:TerminalWakeLock")
                wakeLock?.acquire(60 * 60 * 1000L)
                wakeLockHeld = true
                Toast.makeText(this, "Wake lock acquired (1h)", Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {
                Toast.makeText(this, "Wake lock unavailable", Toast.LENGTH_SHORT).show()
            }
        }
        subtitleView?.text = buildSubtitle()
    }

    private fun focusInputAndShowKeyboard() {
        cmdInput.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(cmdInput, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun toggleSoftKeyboard() {
        cmdInput.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)
    }

    private fun dp(v: Int): Int = UiKit.dp(this, v)

    private fun makeHairline(color: Int): View = View(this).apply {
        setBackgroundColor(color)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
    }

    private fun makeBarAction(label: String, textColor: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(textColor)
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(9), dp(6), dp(9), dp(6))
            setOnClickListener { onClick() }
        }
    }

    private fun buildKeyRow(keys: Array<String>, t: TermTheme): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36))
        }
        for (i in keys.indices) {
            val k = keys[i]
            val btn = TextView(this).apply {
                text = k
                setTextColor(t.fg)
                textSize = 10.5f
                typeface = Typeface.MONOSPACE
                gravity = Gravity.CENTER
                setBackgroundColor(t.keyBg)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener { handleExtraKey(k) }
            }
            if (k == "CTRL") ctrlKeyBtn = btn
            if (k == "ALT") altKeyBtn = btn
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

    private fun updateModifierKeyStyles() {
        val t = curTheme()
        ctrlKeyBtn?.setBackgroundColor(if (ctrlSticky) t.keyActive else t.keyBg)
        ctrlKeyBtn?.setTextColor(if (ctrlSticky) Color.WHITE else t.fg)
        altKeyBtn?.setBackgroundColor(if (altSticky) t.keyActive else t.keyBg)
        altKeyBtn?.setTextColor(if (altSticky) Color.WHITE else t.fg)
    }

    private fun handleExtraKey(key: String) {
        val s = sessions.getOrNull(activeIdx) ?: return
        when (key) {
            "CTRL" -> {
                ctrlSticky = !ctrlSticky
                updateModifierKeyStyles()
            }
            "ALT" -> {
                altSticky = !altSticky
                updateModifierKeyStyles()
            }
            "^C" -> {
                ctrlSticky = false
                updateModifierKeyStyles()
                appendAnsi(s, "\u001B[31m^C\u001B[0m\n")
                restartSessionProcess(s)
            }
            "^D" -> {
                ctrlSticky = false
                updateModifierKeyStyles()
                if (sessions.size > 1) {
                    closeSessionAt(activeIdx)
                } else {
                    appendAnsi(s, "\u001B[90m^D (session closed — restarting)\u001B[0m\n")
                    restartSessionProcess(s)
                }
            }
            "ESC" -> {
                ctrlSticky = false
                altSticky = false
                updateModifierKeyStyles()
                cmdInput.setText("")
            }
            "TAB" -> performTabCompletion(s)
            "HOME" -> cmdInput.setSelection(0)
            "END" -> cmdInput.setSelection(cmdInput.text.length)
            "PGUP" -> outputScroll.pageScroll(View.FOCUS_UP)
            "PGDN" -> outputScroll.pageScroll(View.FOCUS_DOWN)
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
            "CLR" -> {
                s.buffer.clear()
                renderActiveSession()
            }
            "PASTE" -> {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
                if (clip.isNotEmpty()) {
                    val pos = cmdInput.selectionStart.coerceAtLeast(0)
                    cmdInput.text.insert(pos, clip)
                }
            }
            "()", "[]", "{}" -> {
                val pos = cmdInput.selectionStart.coerceAtLeast(0)
                cmdInput.text.insert(pos, key)
                cmdInput.setSelection((pos + 1).coerceAtMost(cmdInput.text.length))
            }
            else -> {
                val pos = cmdInput.selectionStart.coerceAtLeast(0)
                cmdInput.text.insert(pos, key)
            }
        }
    }

    private fun performTabCompletion(s: TerminalSession) {
        val text = cmdInput.text.toString()
        val lastSpace = text.lastIndexOf(' ')
        val token = if (lastSpace >= 0) text.substring(lastSpace + 1) else text
        val prefix = if (lastSpace >= 0) text.substring(0, lastSpace + 1) else ""

        // If completing a command (first word, no slash)
        if (lastSpace < 0 && !token.contains('/')) {
            val builtins = listOf(
                "cd", "ls", "pwd", "cat", "echo", "clear", "exit", "pkg", "apk",
                "neofetch", "speclab", "alpine-status", "termux-info",
                "termux-battery-status", "termux-setup-storage", "termux-toast",
                "termux-vibrate", "termux-clipboard-get", "termux-clipboard-set",
                "busybox", "uname", "free", "df", "ps", "top", "ip", "ping", "wget", "tar", "grep", "find", "sed", "awk"
            )
            val candidates = (builtins + cachedApplets).distinct().filter { it.startsWith(token) }.sorted()
            applyCompletion(s, prefix, token, candidates, appendSpace = true)
            return
        }

        // Complete files/directories relative to current working directory
        val baseDir = resolveCwdFile(s.cwd)
        val slashIdx = token.lastIndexOf('/')
        val dirPart = if (slashIdx >= 0) token.substring(0, slashIdx + 1) else ""
        val namePart = if (slashIdx >= 0) token.substring(slashIdx + 1) else token
        val searchDir = when {
            dirPart.isEmpty() -> baseDir
            dirPart.startsWith("/") -> File(dirPart)
            dirPart.startsWith("~/") -> File(homeDir, dirPart.removePrefix("~/"))
            else -> File(baseDir, dirPart)
        }
        val entries = searchDir.listFiles()?.map { f ->
            dirPart + f.name + (if (f.isDirectory) "/" else "")
        }?.filter { it.substring(dirPart.length).startsWith(namePart) }?.sorted() ?: emptyList()

        applyCompletion(s, prefix, token, entries, appendSpace = false)
    }

    private fun applyCompletion(
        s: TerminalSession,
        prefix: String,
        token: String,
        candidates: List<String>,
        appendSpace: Boolean
    ) {
        if (candidates.isEmpty()) return
        if (candidates.size == 1) {
            val done = prefix + candidates[0] + (if (appendSpace && !candidates[0].endsWith("/")) " " else "")
            cmdInput.setText(done)
            cmdInput.setSelection(done.length)
            return
        }
        // Compute longest common prefix
        var lcp = candidates[0]
        for (c in candidates.drop(1)) {
            var k = 0
            val max = minOf(lcp.length, c.length)
            while (k < max && lcp[k] == c[k]) k++
            lcp = lcp.substring(0, k)
        }
        if (lcp.length > token.length) {
            val done = prefix + lcp
            cmdInput.setText(done)
            cmdInput.setSelection(done.length)
        } else {
            appendAnsi(s, "\u001B[90m${candidates.take(24).joinToString("  ")}\u001B[0m\n")
        }
    }

    private fun resolveCwdFile(cwdDisplay: String): File {
        return when {
            cwdDisplay == "~" -> homeDir
            cwdDisplay.startsWith("~/") -> File(homeDir, cwdDisplay.removePrefix("~/"))
            cwdDisplay.startsWith("/") -> File(cwdDisplay)
            else -> homeDir
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Classic Termux Volume-Down = CTRL modifier
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            ctrlSticky = !ctrlSticky
            updateModifierKeyStyles()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BACK && drawerOpen) {
            toggleDrawer(false)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun bootstrapAndStart() {
        createNewSession(autoStart = false, failsafe = false)
        ioExec.execute {
            busyboxExecWorks = probeBusyboxExec()
            if (busyboxExecWorks) cachedApplets = fetchBusyboxApplets()
            setupAlpineRootfsIfNeeded()
            writeShellProfile()
            val savedHistory = loadSavedHistory()
            ui.post {
                subtitleView?.text = buildSubtitle()
                val s = sessions.getOrNull(activeIdx) ?: return@post
                if (savedHistory.isNotEmpty() && s.history.isEmpty()) s.history.addAll(savedHistory)
                startShellProcess(s)
            }
        }
    }

    private fun loadSavedHistory(): List<String> {
        return try {
            if (historyFile.exists()) historyFile.readLines().filter { it.isNotBlank() }.takeLast(150)
            else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistHistory(cmd: String) {
        ioExec.execute {
            try {
                FileOutputStream(historyFile, true).use { it.write((cmd + "\n").toByteArray()) }
            } catch (_: Exception) {}
        }
    }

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

    private fun fetchBusyboxApplets(): List<String> {
        val bb = busyboxBin ?: return emptyList()
        return try {
            val p = ProcessBuilder(
                "/system/bin/sh", "-c",
                "exec -a busybox \"${bb.absolutePath}\" --list"
            ).redirectErrorStream(true).start()
            val list = p.inputStream.bufferedReader().readLines().map { it.trim() }.filter { it.isNotEmpty() }
            p.waitFor()
            list
        } catch (_: Exception) {
            emptyList()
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
            val bb = busyboxBin
            val cmd = if (busyboxExecWorks && bb != null) {
                "exec -a busybox \"${bb.absolutePath}\" tar -xzf \"${tarGz.absolutePath}\" -C \"${alpineDir.absolutePath}\""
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
        sb.append("export PREFIX='").append(alpinePath).append("/usr'\n")
        sb.append("export ALPINE='").append(alpinePath).append("'\n")
        sb.append("export TERM='xterm-256color'\n")
        sb.append("export LANG='C.UTF-8'\n")
        sb.append("alias ll='ls -la'\n")
        sb.append("alias la='ls -A'\n")
        sb.append("alias l='ls -CF'\n")
        sb.append("alias cls='clear'\n")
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
            // Termux-compatible `pkg` wrapper mapped to Alpine `apk`
            sb.append("pkg() {\n")
            sb.append("  _sub=\"").append(d).append("1\"; shift 2>/dev/null || true\n")
            sb.append("  case \"").append(d).append("_sub\" in\n")
            sb.append("    update|up) apk update ;;\n")
            sb.append("    upgrade|upg) apk upgrade ;;\n")
            sb.append("    install|in|i|add) apk add \"").append(d).append("@\" ;;\n")
            sb.append("    uninstall|remove|rm|del) apk del \"").append(d).append("@\" ;;\n")
            sb.append("    search|se) apk search \"").append(d).append("@\" ;;\n")
            sb.append("    show|info) apk info \"").append(d).append("@\" ;;\n")
            sb.append("    list-installed|li) apk list --installed ;;\n")
            sb.append("    list-all|la) apk list ;;\n")
            sb.append("    *) echo 'Usage: pkg [update|upgrade|install|remove|search|show|list-installed] <pkg>' ;;\n")
            sb.append("  esac\n")
            sb.append("}\n")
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

    private fun createNewSession(autoStart: Boolean = true, failsafe: Boolean = false) {
        val s = TerminalSession(nextSessionId++, "${sessions.size + 1}", failsafe = failsafe)
        sessions.add(s)
        activeIdx = sessions.lastIndex
        refreshTabs()
        appendAnsi(
            s,
            "\u001B[32mWelcome to SpecLab Termux!\u001B[0m\n" +
                "\u001B[90mDevice: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64"})\u001B[0m\n" +
                "\u001B[90mCommands: pkg, apk, neofetch, speclab, termux-info, busybox --list\u001B[0m\n\n"
        )
        renderActiveSession()
        if (autoStart) startShellProcess(s)
    }

    private fun closeSessionAt(index: Int) {
        if (index !in sessions.indices) return
        try { sessions[index].stdin?.close() } catch (_: Exception) {}
        try { sessions[index].process?.destroy() } catch (_: Exception) {}
        sessions.removeAt(index)
        if (sessions.isEmpty()) {
            createNewSession(autoStart = true, failsafe = false)
            return
        }
        activeIdx = activeIdx.coerceAtMost(sessions.lastIndex)
        refreshTabs()
        renderActiveSession()
    }

    private fun startShellProcess(s: TerminalSession) {
        if (s.starting || s.alive) return
        s.starting = true
        ioExec.execute {
            try {
                val bb = busyboxBin
                val pb = if (!s.failsafe && busyboxExecWorks && bb != null) {
                    ProcessBuilder("/system/bin/sh", "-c", "exec -a busybox \"${bb.absolutePath}\" ash")
                } else {
                    ProcessBuilder("/system/bin/sh")
                }
                pb.directory(homeDir)
                pb.redirectErrorStream(true)
                val env = pb.environment()
                env["HOME"] = homeDir.absolutePath
                env["PREFIX"] = "${alpineDir.absolutePath}/usr"
                env["ALPINE"] = alpineDir.absolutePath
                env["TERM"] = "xterm-256color"
                env["PATH"] = "/system/bin:/system/xbin:/vendor/bin:${homeDir.absolutePath}/bin"

                val proc = pb.start()
                s.process = proc
                s.stdin = OutputStreamWriter(proc.outputStream)
                s.alive = true
                s.starting = false

                if (!s.failsafe) {
                    val rcFile = File(homeDir, ".shrc")
                    if (rcFile.exists()) {
                        try {
                            s.stdin?.write(". \"${rcFile.absolutePath}\" 2>/dev/null\n")
                            s.stdin?.flush()
                        } catch (_: Exception) {}
                    }
                }

                val reader = BufferedReader(InputStreamReader(proc.inputStream))
                val buf = CharArray(4096)
                while (true) {
                    val n = reader.read(buf)
                    if (n < 0) break
                    val chunk = String(buf, 0, n)
                    processShellOutputChunk(s, chunk)
                }
                s.alive = false
                ui.post { appendAnsi(s, "\n\u001B[90m[process exited — press Enter to restart]\u001B[0m\n") }
            } catch (e: Exception) {
                s.alive = false
                s.starting = false
                ui.post { appendAnsi(s, "\n\u001B[31m${e.message}\u001B[0m\n") }
            }
        }
    }

    private fun processShellOutputChunk(s: TerminalSession, chunk: String) {
        if (!chunk.contains(PWD_MARKER)) {
            ui.post { appendAnsi(s, chunk) }
            return
        }
        val clean = StringBuilder()
        var newCwd: String? = null
        for (line in chunk.split("\n")) {
            val idx = line.indexOf(PWD_MARKER)
            if (idx >= 0) {
                val before = line.substring(0, idx)
                if (before.isNotEmpty()) clean.append(before).append("\n")
                val rawPath = line.substring(idx + PWD_MARKER.length).trim()
                if (rawPath.isNotEmpty()) newCwd = formatCwd(rawPath)
            } else {
                clean.append(line).append("\n")
            }
        }
        val outStr = clean.toString().removeSuffix("\n")
        ui.post {
            if (newCwd != null) {
                s.cwd = newCwd!!
                if (sessions.getOrNull(activeIdx) === s) {
                    promptLbl.text = "${s.cwd} $ "
                }
            }
            if (outStr.isNotEmpty()) appendAnsi(s, outStr + "\n")
        }
    }

    private fun formatCwd(absPath: String): String {
        val h = homeDir.absolutePath
        return when {
            absPath == h -> "~"
            absPath.startsWith("$h/") -> "~" + absPath.removePrefix(h)
            absPath.length > 22 -> "…/" + absPath.substringAfterLast('/')
            else -> absPath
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
            updateModifierKeyStyles()
            when (raw.lowercase(Locale.US)) {
                "c" -> { handleExtraKey("^C"); return }
                "d" -> { handleExtraKey("^D"); return }
                "l" -> { handleExtraKey("CLR"); return }
                "u" -> { cmdInput.setText(""); return }
            }
        }
        runCommand(raw)
        cmdInput.requestFocus()
    }

    private fun runCommand(rawCmd: String) {
        val cmd = rawCmd.trim()
        val s = sessions.getOrNull(activeIdx) ?: return
        if (cmd.isEmpty()) {
            if (!s.alive) startShellProcess(s)
            return
        }

        if (s.history.isEmpty() || s.history.last() != cmd) {
            s.history.add(cmd)
            if (s.history.size > 150) s.history.removeAt(0)
            persistHistory(cmd)
        }
        s.historyIdx = -1

        appendAnsi(s, "\u001B[32m${s.cwd}\u001B[0m \u001B[90m$\u001B[0m $cmd\n")

        if (cmd == "clear" || cmd == "cls") {
            s.buffer.clear()
            renderActiveSession()
            return
        }
        if (cmd == "exit") {
            closeSessionAt(activeIdx)
            return
        }
        if (cmd == "history") {
            val out = s.history.mapIndexed { idx, h -> String.format(Locale.US, "%4d  %s", idx + 1, h) }.joinToString("\n") + "\n"
            appendAnsi(s, out)
            return
        }
        if (cmd.startsWith("speclab")) {
            handleSpecLabBuiltin(s, cmd)
            return
        }
        if (cmd.startsWith("termux-")) {
            handleTermuxApiBuiltin(s, cmd)
            return
        }

        val trackPwd = cmd.startsWith("cd") || cmd.contains(" cd ") || cmd.contains(";cd ") || cmd.contains("&& cd ")
        ioExec.execute {
            try {
                if (!s.alive || s.stdin == null) {
                    startShellProcess(s)
                    Thread.sleep(220)
                }
                if (trackPwd) {
                    s.stdin?.write("$cmd; printf '${PWD_MARKER}%s\\n' \"\$PWD\"\n")
                } else {
                    s.stdin?.write("$cmd\n")
                }
                s.stdin?.flush()
            } catch (_: Exception) {
                busyboxExecWorks = false
                startShellProcess(s)
                Thread.sleep(220)
                try {
                    s.stdin?.write("$cmd\n")
                    s.stdin?.flush()
                } catch (e2: Exception) {
                    ui.post { appendAnsi(s, "\u001B[31m${e2.message}\u001B[0m\n") }
                }
            }
        }
    }

    private fun handleTermuxApiBuiltin(s: TerminalSession, cmd: String) {
        val parts = cmd.split(Regex("\\s+"), limit = 2)
        val name = parts[0].lowercase(Locale.US)
        val arg = parts.getOrNull(1)?.trim() ?: ""

        when (name) {
            "termux-info" -> {
                val alpineRel = File(alpineDir, "etc/alpine-release").takeIf { it.exists() }?.readText()?.trim() ?: "not extracted"
                appendAnsi(
                    s,
                    "SpecLab Termux Environment:\n" +
                        "  App Version : v${UiKit.appVersionName(this)}\n" +
                        "  Android     : ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
                        "  Device      : ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})\n" +
                        "  CPU ABI     : ${Build.SUPPORTED_ABIS.joinToString(", ")}\n" +
                        "  Shell       : ${if (busyboxExecWorks) "BusyBox 1.37.0 (ash)" else "/system/bin/sh"}\n" +
                        "  Alpine Root : $alpineRel\n" +
                        "  HOME        : ${homeDir.absolutePath}\n"
                )
            }
            "termux-battery-status" -> {
                val lvl = HardwareCollector.getBatteryLevel(this)
                val temp = UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this))
                appendAnsi(s, "{\n  \"percentage\": $lvl,\n  \"thermal\": \"$temp\"\n}\n")
            }
            "termux-clipboard-get" -> {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
                appendAnsi(s, "$clip\n")
            }
            "termux-clipboard-set" -> {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Termux", arg))
                appendAnsi(s, "\u001B[32mClipboard updated.\u001B[0m\n")
            }
            "termux-toast" -> {
                val msg = arg.ifEmpty { "SpecLab Termux" }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
            "termux-vibrate" -> {
                val ms = arg.toLongOrNull()?.coerceIn(20L, 2000L) ?: 120L
                try {
                    val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= 26) {
                        v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        v?.vibrate(ms)
                    }
                    appendAnsi(s, "Vibrated (${ms}ms)\n")
                } catch (_: Throwable) {
                    appendAnsi(s, "Vibrator unavailable\n")
                }
            }
            "termux-setup-storage" -> {
                val storageDir = File(homeDir, "storage").apply { mkdirs() }
                val ext = Environment.getExternalStorageDirectory()
                val sharedLink = File(storageDir, "shared")
                try {
                    if (!sharedLink.exists()) {
                        ProcessBuilder("/system/bin/ln", "-s", ext.absolutePath, sharedLink.absolutePath).start().waitFor()
                    }
                    appendAnsi(s, "\u001B[32mLinked ~/storage/shared -> ${ext.absolutePath}\u001B[0m\n")
                } catch (e: Exception) {
                    appendAnsi(s, "\u001B[33mStorage path: ${ext.absolutePath} (${e.message})\u001B[0m\n")
                }
            }
            "termux-wake-lock" -> {
                if (!wakeLockHeld) toggleWakeLock()
                appendAnsi(s, "Wake lock active.\n")
            }
            "termux-wake-unlock" -> {
                if (wakeLockHeld) toggleWakeLock()
                appendAnsi(s, "Wake lock released.\n")
            }
            else -> appendAnsi(s, "Unknown command '$name'. Try: termux-info, termux-battery-status, termux-clipboard-get/set, termux-toast, termux-vibrate, termux-setup-storage, termux-wake-lock/unlock\n")
        }
    }

    private fun handleSpecLabBuiltin(s: TerminalSession, cmd: String) {
        val sub = cmd.removePrefix("speclab").trim().lowercase(Locale.US)
        val out = when (sub) {
            "", "help" -> "speclab info | battery | thermal | ram | alpine\n"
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
            "ram" -> "RAM Used: ${HardwareCollector.getRamUsedPercent(this)}%\n"
            "alpine" -> {
                val rel = File(alpineDir, "etc/alpine-release").takeIf { it.exists() }?.readText()?.trim() ?: "not extracted"
                "Alpine  : $rel\nRootfs  : ${alpineDir.absolutePath}\nBusyBox : ${if (busyboxExecWorks) "active (1.37.0)" else "fallback (/system/bin/sh)"}\n"
            }
            else -> "speclab: unknown command '$sub'\n"
        }
        appendAnsi(s, out)
    }

    /**
     * Safe ANSI escape parser supporting SGR colors (30-37, 40-47, 90-97, bold, underline),
     * CSI screen-clear (\x1B[2J), OSC window title sequences, and carriage returns (\r),
     * guaranteed never to stall on non-SGR escape codes.
     */
    private fun appendAnsi(s: TerminalSession, rawText: String) {
        val t = curTheme()
        val text = rawText.replace("\r\n", "\n")
        var i = 0
        val len = text.length

        while (i < len) {
            val ch = text[i]
            if (ch == '\r') {
                // Carriage return: overwrite from start of current line
                val lastNl = s.buffer.lastIndexOf('\n')
                val lineStart = if (lastNl >= 0) lastNl + 1 else 0
                if (lineStart < s.buffer.length) s.buffer.delete(lineStart, s.buffer.length)
                i++
                continue
            }
            if (ch == '\u001B') {
                if (i + 1 < len && text[i + 1] == '[') {
                    // CSI sequence: \x1B[ <params> <final byte 0x40..0x7E>
                    var j = i + 2
                    while (j < len && text[j].code !in 0x40..0x7E) j++
                    if (j < len) {
                        val finalCh = text[j]
                        val params = text.substring(i + 2, j)
                        if (finalCh == 'm') {
                            applySgrCodes(s, params, t)
                        } else if (finalCh == 'J' && (params == "2" || params == "3")) {
                            s.buffer.clear()
                        }
                        i = j + 1
                        continue
                    } else {
                        // Incomplete escape at end of chunk: skip safely
                        break
                    }
                } else if (i + 1 < len && text[i + 1] == ']') {
                    // OSC sequence: terminated by BEL (\u0007) or ST (\u001B\\)
                    var j = i + 2
                    while (j < len && text[j] != '\u0007') {
                        if (text[j] == '\u001B' && j + 1 < len && text[j + 1] == '\\') { j++; break }
                        j++
                    }
                    i = (j + 1).coerceAtMost(len)
                    continue
                } else {
                    // Single-char escape
                    i = (i + 2).coerceAtMost(len)
                    continue
                }
            }

            // Plain text run up to next ESC or CR
            var next = i + 1
            while (next < len && text[next] != '\u001B' && text[next] != '\r') next++
            val seg = text.substring(i, next)
            val start = s.buffer.length
            s.buffer.append(seg)
            val end = s.buffer.length
            s.ansiColor?.let {
                s.buffer.setSpan(ForegroundColorSpan(it), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            s.ansiBg?.let {
                s.buffer.setSpan(BackgroundColorSpan(it), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (s.ansiBold) {
                s.buffer.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (s.ansiUnderline) {
                s.buffer.setSpan(UnderlineSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            i = next
        }

        if (s.buffer.length > 100000) {
            s.buffer.delete(0, s.buffer.length - 70000)
        }
        if (sessions.getOrNull(activeIdx) === s) {
            renderActiveSession()
        }
    }

    private fun applySgrCodes(s: TerminalSession, params: String, t: TermTheme) {
        val codes = if (params.isEmpty()) listOf("0") else params.split(';')
        for (c in codes) {
            when (c.toIntOrNull() ?: 0) {
                0 -> { s.ansiColor = null; s.ansiBg = null; s.ansiBold = false; s.ansiUnderline = false }
                1 -> s.ansiBold = true
                4 -> s.ansiUnderline = true
                22 -> s.ansiBold = false
                24 -> s.ansiUnderline = false
                30 -> s.ansiColor = 0xFF4B5563.toInt()
                31 -> s.ansiColor = 0xFFF85149.toInt()
                32 -> s.ansiColor = t.prompt
                33 -> s.ansiColor = 0xFFD29922.toInt()
                34 -> s.ansiColor = 0xFF58A6FF.toInt()
                35 -> s.ansiColor = 0xFFBC8CFF.toInt()
                36 -> s.ansiColor = 0xFF39C5CF.toInt()
                37 -> s.ansiColor = t.fg
                39 -> s.ansiColor = null
                40 -> s.ansiBg = 0xFF1F2328.toInt()
                41 -> s.ansiBg = 0x66F85149.toInt()
                42 -> s.ansiBg = 0x55238636.toInt()
                43 -> s.ansiBg = 0x55D29922.toInt()
                44 -> s.ansiBg = 0x5558A6FF.toInt()
                45 -> s.ansiBg = 0x55BC8CFF.toInt()
                46 -> s.ansiBg = 0x5539C5CF.toInt()
                47 -> s.ansiBg = 0x44FFFFFF.toInt()
                49 -> s.ansiBg = null
                90 -> s.ansiColor = t.dim
                91 -> s.ansiColor = 0xFFFF7B72.toInt()
                92 -> s.ansiColor = 0xFF56D364.toInt()
                93 -> s.ansiColor = 0xFFE3B341.toInt()
                94 -> s.ansiColor = 0xFF79C0FF.toInt()
                95 -> s.ansiColor = 0xFFD2A8FF.toInt()
                96 -> s.ansiColor = 0xFF56D4DD.toInt()
                97 -> s.ansiColor = 0xFFFFFFFF.toInt()
            }
        }
    }

    private fun renderActiveSession() {
        val s = sessions.getOrNull(activeIdx) ?: return
        promptLbl.text = "${s.cwd} $ "
        if (searchBarVisible && searchInput.text.isNotEmpty()) {
            highlightSearch(searchInput.text.toString())
        } else {
            outputView.text = s.buffer
        }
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
                setPadding(dp(12), dp(6), dp(10), dp(6))
                setBackgroundColor(if (sel) t.bg else t.barBg)
                setOnClickListener {
                    activeIdx = i
                    refreshTabs()
                    renderActiveSession()
                }
                setOnLongClickListener {
                    showRenameSessionDialog(sessions[i])
                    true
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
                    setOnClickListener { closeSessionAt(i) }
                }
                tab.addView(close)
            }
            tabBar.addView(tab)
        }
        tabBar.addView(makeBarAction("+", t.dim) { createNewSession(autoStart = true, failsafe = false) })
    }

    private fun adjustFont(delta: Float) {
        fontSizeSp = (fontSizeSp + delta).coerceIn(8f, 24f)
        UiKit.prefs(this).edit().putFloat("term_font_sp", fontSizeSp).apply()
        outputView.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
    }

    override fun onDestroy() {
        try { wakeLock?.let { if (it.isHeld) it.release() } } catch (_: Throwable) {}
        for (s in sessions) {
            try { s.stdin?.close() } catch (_: Exception) {}
            try { s.process?.destroy() } catch (_: Exception) {}
        }
        ioExec.shutdownNow()
        super.onDestroy()
    }
}
