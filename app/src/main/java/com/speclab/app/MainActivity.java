package com.speclab.app;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.view.ViewOutlineProvider;
import android.hardware.Sensor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.speech.tts.TextToSpeech;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.speclab.app.kt.AdvancedHardwareKt;
import com.speclab.app.kt.BatteryProKt;
import com.speclab.app.kt.DeepDeviceInfoKt;
import com.speclab.app.kt.NfcToolsKt;
import com.speclab.app.kt.OnboardingLangKt;
import com.speclab.app.kt.SmartToolsKt;
import com.speclab.app.kt.StorageLabKt;
import com.speclab.app.kt.UsbOtgLabKt;
import android.view.KeyEvent;
import android.view.MotionEvent;

import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private int currentTab = 0; // 0=Info, 1=Tests, 2=Tools, 3=Settings
    private int currentInfoSub = 0;
    private final String[] infoTabs = {
        "Overview", "All Specs", "CPU", "Thermal", "GPU", "Codecs/DRM", "Device", "Kernel/OS", "RAM/Storage", "Display", "Battery", "USB/Audio", "Sensors", "Camera", "Network", "Apps"
    };

    private LinearLayout rootLayout;
    private ScrollView mainScroll;
    private boolean isUserTouchingScroll = false;
    private LinearLayout contentContainer;
    private LinearLayout subTabBar;
    private HorizontalScrollView subTabScroll;
    private LinearLayout bottomNav;
    private TextView livePill;
    private TestsController testsController;
    private ToolsController toolsController;
    private TextToSpeech tts;
    private boolean ttsReady = false;

    private final List<Float> cpuTempHist = new ArrayList<>();
    private final List<Float> cpuFreqHist = new ArrayList<>();
    private final List<Float> batTempHist = new ArrayList<>();
    private final List<Float> batLvlHist = new ArrayList<>();

    private final Handler liveHandler = new Handler(Looper.getMainLooper());
    private final Runnable liveRefresher = new Runnable() {
        @Override
        public void run() {
            sampleLiveTelemetry();
            updateLivePill();
            if (!isUserTouchingScroll && currentTab == 0 && (currentInfoSub == 0 || currentInfoSub == 2 || currentInfoSub == 3 || currentInfoSub == 8 || currentInfoSub == 10)) {
                int sy = mainScroll != null ? mainScroll.getScrollY() : 0;
                renderInfoSubTab();
                if (mainScroll != null) mainScroll.post(() -> mainScroll.scrollTo(0, sy));
            }
            liveHandler.postDelayed(this, UiKit.refreshMs(MainActivity.this));
        }
    };

    private void sampleLiveTelemetry() {
        pushPoint(cpuTempHist, HardwareCollector.getCpuTempCelsius(this));
        pushPoint(cpuFreqHist, HardwareCollector.getCpuFreqPercent());
        pushPoint(batTempHist, HardwareCollector.getBatteryTempCelsius(this));
        pushPoint(batLvlHist, (float) HardwareCollector.getBatteryLevel(this));
    }

    private void pushPoint(List<Float> list, float val) {
        list.add(val);
        if (list.size() > 45) list.remove(0);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        testsController = new TestsController(this);
        toolsController = new ToolsController(this);
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);
                ttsReady = true;
            }
        });

        currentTab = UiKit.prefs(this).getInt("startup_tab", 0);
        String openTab = getIntent() != null ? getIntent().getStringExtra("open_tab") : null;
        if ("1".equals(openTab)) currentTab = 1;
        else if ("2".equals(openTab)) currentTab = 2;

        sampleLiveTelemetry();
        sampleLiveTelemetry();

        SmartToolsKt.logBatterySnapshot(this);
        buildShell();
        renderCurrentTab();

        if (!UiKit.prefs(this).getBoolean("onboarding_done", false)) {
            showOnboardingDialog();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == StorageLabKt.REQ_PICK_HASH_FILE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            StorageLabKt.onFilePicked(this, data.getData());
            return;
        }
        if (requestCode == 204 && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri dest = data.getData();
            try {
                File tmp = HardwareCollector.exportReport(this, "json");
                try (FileInputStream in = new FileInputStream(tmp);
                     OutputStream out = getContentResolver().openOutputStream(dest)) {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0 && out != null) out.write(buf, 0, n);
                }
                Toast.makeText(this, "Report saved to Drive / Cloud!", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        OnboardingLangKt.onPermissionsResult();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (UsbOtgLabKt.isGamepadActive() && UsbOtgLabKt.onGamepadKey(event)) return true;
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        if (UsbOtgLabKt.isGamepadActive() && UsbOtgLabKt.onGamepadMotion(ev)) return true;
        return super.dispatchGenericMotionEvent(ev);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        NfcToolsKt.handleTagIntent(this, intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        NfcToolsKt.enableForegroundDispatch(this);
        liveHandler.removeCallbacks(liveRefresher);
        if (UiKit.prefs(this).getBoolean("auto_refresh", true)) liveHandler.postDelayed(liveRefresher, UiKit.refreshMs(this));
    }

    @Override
    protected void onPause() {
        NfcToolsKt.disableForegroundDispatch(this);
        liveHandler.removeCallbacks(liveRefresher);
        if (toolsController != null) toolsController.stopLiveLabs();
        BatteryProKt.stopChargeCurve();
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (currentTab == 2 && toolsController != null && toolsController.handleBackPress()) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (testsController != null) testsController.cleanup();
        if (toolsController != null) toolsController.stopLiveLabs();
        BatteryProKt.stopChargeCurve();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }

    private void speakSummary() {
        if (!ttsReady) {
            Toast.makeText(this, "Voice engine initializing...", Toast.LENGTH_SHORT).show();
            return;
        }
        kotlin.Triple<Integer, String, String> h = SmartToolsKt.computeHealthScore(this);
        String msg = "SpecLab status. Phone health score is " + h.getFirst() + " out of 100, " + h.getSecond() +
                ". Battery is at " + HardwareCollector.getBatteryLevel(this) + " percent. " +
                "RAM usage is " + HardwareCollector.getRamUsedPercent(this) + " percent. " +
                "CPU temperature is " + UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this)) + ".";
        tts.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "devicelens_readout");
    }

    private void updateLivePill() {
        if (livePill == null) return;
        int metric = UiKit.prefs(this).getInt("live_pill_metric", 0);
        if (metric == 4) {
            livePill.setVisibility(View.GONE);
            return;
        }
        livePill.setVisibility(View.VISIBLE);
        float cpuTemp = HardwareCollector.getCpuTempCelsius(this);
        float batTemp = HardwareCollector.getBatteryTempCelsius(this);
        int warnC = UiKit.prefs(this).getInt("thermal_warn_c", 45);
        boolean hot = warnC > 0 && (cpuTemp >= warnC || batTemp >= warnC);
        String txt;
        if (metric == 1) txt = "● BAT  " + UiKit.formatTemp(this, batTemp);
        else if (metric == 2) txt = "● RAM  " + HardwareCollector.getRamUsedPercent(this) + "%";
        else if (metric == 3) {
            String w = BatteryProKt.getLivePowerLabel(this);
            txt = "● PWR  " + (w != null && !w.isEmpty() ? w : (HardwareCollector.getBatteryLevel(this) + "%"));
        } else txt = "● LIVE  " + UiKit.formatTemp(this, cpuTemp);
        livePill.setText(hot ? ("▲ HOT  " + UiKit.formatTemp(this, Math.max(cpuTemp, batTemp))) : txt);
        int pillCol = hot ? UiKit.red() : UiKit.accentPrimary(this);
        livePill.setTextColor(UiKit.adaptColor(this, pillCol));
        livePill.setBackground(UiKit.roundedRect(
                Color.argb(UiKit.isLight(this) ? 26 : 32, Color.red(pillCol), Color.green(pillCol), Color.blue(pillCol)),
                Color.argb(145, Color.red(pillCol), Color.green(pillCol), Color.blue(pillCol)), 20, 1, this));
    }

    private void buildShell() {
        UiKit.applySystemBars(this);
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(UiKit.bgColor(this));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 14), UiKit.dp(this, 16), UiKit.dp(this, 12));
        header.setBackgroundColor(UiKit.bgColor(this));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        logo.setClipToOutline(true);
        logo.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), UiKit.dp(MainActivity.this, 8));
            }
        });
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(UiKit.dp(this, 30), UiKit.dp(this, 30));
        ilp.rightMargin = UiKit.dp(this, 10);
        logo.setLayoutParams(ilp);

        TextView brand = new TextView(this);
        brand.setText("Spec");
        brand.setTextColor(UiKit.textPrimary(this));
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        brand.setTypeface(Typeface.DEFAULT_BOLD);

        TextView brandZ = new TextView(this);
        brandZ.setText("Lab");
        brandZ.setTextColor(UiKit.accentPrimary(this));
        brandZ.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        brandZ.setTypeface(Typeface.DEFAULT_BOLD);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));

        livePill = UiKit.badgePill(this, "● LIVE", UiKit.accentPrimary(this));
        livePill.setOnClickListener(v -> {
            int next = (UiKit.prefs(this).getInt("live_pill_metric", 0) + 1) % 4;
            UiKit.prefs(this).edit().putInt("live_pill_metric", next).apply();
            updateLivePill();
        });
        updateLivePill();

        header.addView(logo);
        header.addView(brand);
        header.addView(brandZ);
        header.addView(spacer);
        header.addView(livePill);
        rootLayout.addView(header);

        subTabScroll = new HorizontalScrollView(this);
        subTabScroll.setHorizontalScrollBarEnabled(false);
        subTabBar = new LinearLayout(this);
        subTabBar.setOrientation(LinearLayout.HORIZONTAL);
        subTabBar.setPadding(UiKit.dp(this, 14), 0, UiKit.dp(this, 14), UiKit.dp(this, 10));
        subTabScroll.addView(subTabBar);
        rootLayout.addView(subTabScroll);

        mainScroll = new ScrollView(this);
        mainScroll.setOnTouchListener((v, ev) -> {
            int act = ev.getActionMasked();
            isUserTouchingScroll = (act == android.view.MotionEvent.ACTION_DOWN || act == android.view.MotionEvent.ACTION_MOVE);
            return false;
        });
        ScrollView scroll = mainScroll;
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        int pad = UiKit.dp(this, 16);
        contentContainer.setPadding(pad, UiKit.dp(this, 8), pad, UiKit.dp(this, 96));
        scroll.addView(contentContainer);
        rootLayout.addView(scroll);

        FrameLayout outerFrame = new FrameLayout(this);
        outerFrame.setBackgroundColor(UiKit.bgColor(this));
        outerFrame.addView(rootLayout, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Instagram-style floating rounded pill dock
        bottomNav = new LinearLayout(this);
        bottomNav.setOrientation(LinearLayout.HORIZONTAL);
        bottomNav.setGravity(Gravity.CENTER_VERTICAL);
        int pillBg = UiKit.isLight(this) ? Color.parseColor("#FFFFFF") : UiKit.cardColor(this);
        int pillStroke = UiKit.isLight(this) ? Color.parseColor("#E2E8F0") : UiKit.borderColor(this);
        bottomNav.setBackground(UiKit.roundedRect(pillBg, pillStroke, 32, 1, this));
        bottomNav.setElevation(UiKit.dp(this, 10));
        bottomNav.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 7), UiKit.dp(this, 8), UiKit.dp(this, 7));

        FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        dockLp.leftMargin = UiKit.dp(this, 18);
        dockLp.rightMargin = UiKit.dp(this, 18);
        dockLp.bottomMargin = UiKit.dp(this, 12);
        outerFrame.addView(bottomNav, dockLp);

        setContentView(outerFrame);
        refreshNavBars();
    }

    private void refreshNavBars() {
        subTabScroll.setVisibility(currentTab == 0 ? View.VISIBLE : View.GONE);
        subTabBar.removeAllViews();
        int accent = UiKit.accentPrimary(this);
        for (int i = 0; i < infoTabs.length; i++) {
            final int idx = i;
            TextView chip = new TextView(this);
            chip.setText(infoTabs[i]);
            boolean sel = (i == currentInfoSub);
            chip.setTextColor(sel ? (UiKit.isLight(this) ? Color.WHITE : Color.parseColor("#080C16")) : UiKit.textSecondary(this));
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setTextSize(12f);
            chip.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 7), UiKit.dp(this, 14), UiKit.dp(this, 7));
            chip.setBackground(UiKit.roundedRect(
                    sel ? accent : UiKit.cardColor(this),
                    sel ? accent : UiKit.borderColor(this), 20, 1, this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = UiKit.dp(this, 8);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                currentInfoSub = idx;
                refreshNavBars();
                renderInfoSubTab();
                OnboardingLangKt.animateContentEntrance(contentContainer);
            });
            subTabBar.addView(chip);
        }

        bottomNav.removeAllViews();
        String[] navLabels = OnboardingLangKt.navLabels(this);
        for (int i = 0; i < navLabels.length; i++) {
            final int idx = i;
            boolean sel = (i == currentTab);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setContentDescription(navLabels[i]);
            item.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout iconPill = new LinearLayout(this);
            iconPill.setGravity(Gravity.CENTER);
            iconPill.setPadding(UiKit.dp(this, 22), UiKit.dp(this, 10), UiKit.dp(this, 22), UiKit.dp(this, 10));
            if (sel) {
                int pillFill = UiKit.isLight(this)
                        ? Color.argb(28, Color.red(accent), Color.green(accent), Color.blue(accent))
                        : Color.argb(44, Color.red(accent), Color.green(accent), Color.blue(accent));
                iconPill.setBackground(UiKit.roundedRect(pillFill, 0, 24, 0, this));
                OnboardingLangKt.animatePillPop(iconPill);
            }
            int iconCol = sel ? accent : (UiKit.isLight(this) ? Color.parseColor("#1E293B") : UiKit.textSecondary(this));
            UiKit.NavIconView icon = new UiKit.NavIconView(this, i, iconCol);
            icon.setLayoutParams(new LinearLayout.LayoutParams(UiKit.dp(this, 24), UiKit.dp(this, 24)));
            iconPill.addView(icon);

            item.addView(iconPill);
            item.setOnClickListener(v -> {
                if (currentTab == 1 && idx != 1) testsController.cleanup();
                if (currentTab == 2 && idx != 2 && toolsController != null) toolsController.stopLiveLabs();
                BatteryProKt.stopChargeCurve();
                currentTab = idx;
                refreshNavBars();
                renderCurrentTab();
                OnboardingLangKt.animateContentEntrance(contentContainer);
            });
            bottomNav.addView(item);
        }
    }

    private void renderCurrentTab() {
        contentContainer.removeAllViews();
        if (currentTab == 0) renderInfoSubTab();
        else if (currentTab == 1) contentContainer.addView(testsController.buildView());
        else if (currentTab == 2) contentContainer.addView(toolsController.buildView());
        else renderSettingsTab();
    }

    private void renderOverviewDashboard() {
        int accent = UiKit.accentPrimary(this);
        boolean showGauges = UiKit.prefs(this).getBoolean("card_gauges", true);
        boolean showKpi = UiKit.prefs(this).getBoolean("card_kpi", true);
        boolean showDevice = UiKit.prefs(this).getBoolean("card_device", true);
        int pinnedGraph = UiKit.prefs(this).getInt("pinned_graph", 1);

        if (showGauges) {
            LinearLayout hero = UiKit.card(this, accent);
            hero.addView(UiKit.cardTitle(this, "LIVE TELEMETRY", accent));

            LinearLayout gaugeRow = new LinearLayout(this);
            gaugeRow.setOrientation(LinearLayout.HORIZONTAL);
            float cpuPct = HardwareCollector.getCpuFreqPercent();
            long cpuMhz = HardwareCollector.getAvgCpuMHz();
            int ramPct = HardwareCollector.getRamUsedPercent(this);
            int batPct = HardwareCollector.getBatteryLevel(this);

            boolean showMhz = UiKit.prefs(this).getBoolean("cpu_gauge_mhz", true);
            UiKit.RadialGaugeView gCpu = new UiKit.RadialGaugeView(this, cpuPct,
                    (showMhz && cpuMhz > 0) ? (cpuMhz + "") : ((int) cpuPct + "%"),
                    (showMhz && cpuMhz > 0) ? "CPU MHz" : "CPU LOAD", accent);
            UiKit.RadialGaugeView gRam = new UiKit.RadialGaugeView(this, ramPct, ramPct + "%", "RAM USED", UiKit.accentSecondary(this));
            UiKit.RadialGaugeView gBat = new UiKit.RadialGaugeView(this, batPct, batPct + "%", "BATTERY", UiKit.green());

            int gh = UiKit.dp(this, 108);
            gCpu.setLayoutParams(new LinearLayout.LayoutParams(0, gh, 1f));
            gRam.setLayoutParams(new LinearLayout.LayoutParams(0, gh, 1f));
            gBat.setLayoutParams(new LinearLayout.LayoutParams(0, gh, 1f));
            gaugeRow.addView(gCpu);
            gaugeRow.addView(gRam);
            gaugeRow.addView(gBat);
            hero.addView(gaugeRow);
            contentContainer.addView(hero);
        }

        if (pinnedGraph == 1 || pinnedGraph == 2) {
            LinearLayout pgCard = UiKit.card(this, pinnedGraph == 1 ? accent : UiKit.green());
            pgCard.addView(UiKit.cardTitle(this, pinnedGraph == 1 ? "PINNED: LIVE CPU GRAPH" : "PINNED: LIVE BATTERY GRAPH",
                    pinnedGraph == 1 ? accent : UiKit.green()));
            UiKit.TelemetryGraphView g = new UiKit.TelemetryGraphView(this);
            if (pinnedGraph == 1) {
                g.setLabels("CPU Temp (" + UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this)) + ")",
                        "Clock (" + (int) HardwareCollector.getCpuFreqPercent() + "%)");
                g.setHistory(cpuTempHist, cpuFreqHist);
            } else {
                g.setLabels("Bat Temp (" + UiKit.formatTemp(this, HardwareCollector.getBatteryTempCelsius(this)) + ")",
                        "Charge (" + HardwareCollector.getBatteryLevel(this) + "%)");
                g.setHistory(batTempHist, batLvlHist);
            }
            g.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 115)));
            pgCard.addView(g);
            contentContainer.addView(pgCard);
        }

        if (showKpi) {
            kotlin.Triple<Integer, String, String> health = SmartToolsKt.computeHealthScore(this);
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            String freeSto = HardwareCollector.formatBytes(sf.getAvailableBytes());
            String hz = HardwareCollector.getDisplayInfo(this).get("Refresh Rate");

            LinearLayout gridCard = UiKit.card(this, UiKit.accentSecondary(this));
            gridCard.addView(UiKit.cardTitle(this, "SYSTEM SNAPSHOT", UiKit.accentSecondary(this)));
            gridCard.addView(UiKit.buttonRow(this,
                    UiKit.kpiTile(this, "Health Score", health.getFirst() + " / 100", health.getFirst() >= 80 ? UiKit.green() : UiKit.amber()),
                    UiKit.kpiTile(this, "Free Storage", freeSto, accent)));
            gridCard.addView(UiKit.buttonRow(this,
                    UiKit.kpiTile(this, "Display Rate", hz != null ? hz : "60 Hz", UiKit.accentSecondary(this)),
                    UiKit.kpiTile(this, "Android OS", "Android " + Build.VERSION.RELEASE, UiKit.textPrimary(this))));
            contentContainer.addView(gridCard);
        }

        if (UiKit.prefs(this).getBoolean("card_battery_pro", true)) {
            addMapCard("BATTERY & POWER SNAPSHOT", BatteryProKt.getBatteryProDetails(this), UiKit.adaptColor(this, UiKit.green()));
        }

        if (UiKit.prefs(this).getBoolean("card_storage", true)) {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            long tot = sf.getTotalBytes();
            long free = sf.getAvailableBytes();
            long used = Math.max(0, tot - free);
            int pct = (int) (100L * used / Math.max(1L, tot));
            LinearLayout sc = UiKit.card(this, accent);
            sc.addView(UiKit.cardTitle(this, "STORAGE HEALTH (" + pct + "% USED)", accent));
            sc.addView(UiKit.progressBar(this, pct, 100, pct > 85 ? UiKit.red() : accent));
            sc.addView(UiKit.kvRow(this, "Used / Total", HardwareCollector.formatBytes(used) + " / " + HardwareCollector.formatBytes(tot)));
            sc.addView(UiKit.kvRow(this, "Available Free", HardwareCollector.formatBytes(free), UiKit.adaptColor(this, UiKit.green())));
            contentContainer.addView(sc);
        }

        if (showDevice) {
            addMapCard("DEVICE & SILICON", HardwareCollector.getDeviceInfo(), accent);
        }
    }

    private void renderCpuTab(int accent) {
        LinearLayout graphCard = UiKit.card(this, accent);
        graphCard.addView(UiKit.cardTitle(this, "LIVE CPU CLOCK & THERMAL GRAPH", accent));
        UiKit.TelemetryGraphView g = new UiKit.TelemetryGraphView(this);
        g.setLabels("CPU Temp (" + UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this)) + ")",
                "Avg Clock (" + (int) HardwareCollector.getCpuFreqPercent() + "%)");
        g.setHistory(cpuTempHist, cpuFreqHist);
        g.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 130)));
        graphCard.addView(g);
        contentContainer.addView(graphCard);

        long[][] cores = HardwareCollector.getPerCoreFreqs();
        LinearLayout coreCard = UiKit.card(this, UiKit.accentSecondary(this));
        coreCard.addView(UiKit.cardTitle(this, "PER-CORE LIVE FREQUENCIES (" + cores.length + " CORES)", UiKit.accentSecondary(this)));
        for (int i = 0; i < cores.length; i += 2) {
            View left = buildCoreTile(i, cores[i][0], cores[i][1], accent);
            if (i + 1 < cores.length) {
                View right = buildCoreTile(i + 1, cores[i + 1][0], cores[i + 1][1], accent);
                coreCard.addView(UiKit.buttonRow(this, left, right));
            } else {
                coreCard.addView(left);
            }
        }
        contentContainer.addView(coreCard);

        addMapCard("PROCESSOR ARCHITECTURE", HardwareCollector.getCpuInfo(this), accent);
        addMapCard("CPU IDLE & DEEP SLEEP", AdvancedHardwareKt.getCpuSleepAndPower(), UiKit.accentSecondary(this));
    }

    private View buildCoreTile(int idx, long curMhz, long maxMhz, int accent) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setBackground(UiKit.roundedRect(UiKit.tileColor(this), UiKit.borderColor(this), 12, 1, this));
        int p = UiKit.dp(this, 10);
        tile.setPadding(p, UiKit.dp(this, 8), p, UiKit.dp(this, 8));

        int pct = (maxMhz > 0 && curMhz > 0) ? (int) (100L * curMhz / maxMhz) : 0;
        int col = pct > 80 ? UiKit.accentSecondary(this) : accent;

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView lbl = new TextView(this);
        lbl.setText("CORE " + idx);
        lbl.setTextColor(UiKit.textSecondary(this));
        lbl.setTextSize(10f);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView mhz = new TextView(this);
        mhz.setText(curMhz > 0 ? (curMhz + " MHz") : "Idle");
        mhz.setTextColor(col);
        mhz.setTextSize(12f);
        mhz.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);

        top.addView(lbl);
        top.addView(mhz);
        tile.addView(top);
        tile.addView(UiKit.progressBar(this, pct, 100, col));
        return tile;
    }

    private void renderThermalTab() {
        Map<String, String> zones = AdvancedHardwareKt.getThermalZones(this);
        LinearLayout chartCard = UiKit.card(this, UiKit.red());
        chartCard.addView(UiKit.cardTitle(this, "THERMAL ZONES HEATMAP (" + zones.size() + " SENSORS)", UiKit.red()));
        for (Map.Entry<String, String> e : zones.entrySet()) {
            float c = parseTempNumber(e.getValue());
            int barCol = c > 45f ? UiKit.red() : (c > 38f ? UiKit.amber() : UiKit.green());
            chartCard.addView(UiKit.kvRow(this, e.getKey(), e.getValue(), barCol));
            if (c > 0f) chartCard.addView(UiKit.progressBar(this, (int) Math.min(80f, c), 80, barCol));
        }
        contentContainer.addView(chartCard);
    }

    private float parseTempNumber(String s) {
        try {
            String num = s.replaceAll("[^0-9.]", "");
            if (num.isEmpty()) return 0f;
            float v = Float.parseFloat(num);
            if (s.contains("°F")) v = (v - 32f) * 5f / 9f;
            return v;
        } catch (Exception e) { return 0f; }
    }

    private void renderBatteryTab() {
        int batPct = HardwareCollector.getBatteryLevel(this);
        float batTemp = HardwareCollector.getBatteryTempCelsius(this);
        int tempCol = batTemp > 42f ? UiKit.red() : (batTemp > 37f ? UiKit.amber() : UiKit.cyan());

        LinearLayout hero = UiKit.card(this, UiKit.green());
        hero.addView(UiKit.cardTitle(this, "BATTERY MONITOR & LIVE GRAPH", UiKit.green()));

        LinearLayout gRow = new LinearLayout(this);
        gRow.setOrientation(LinearLayout.HORIZONTAL);
        UiKit.RadialGaugeView gLvl = new UiKit.RadialGaugeView(this, batPct, batPct + "%", "CHARGE", UiKit.green());
        UiKit.RadialGaugeView gTmp = new UiKit.RadialGaugeView(this, Math.min(100f, batTemp * 1.5f),
                UiKit.formatTemp(this, batTemp), "TEMPERATURE", tempCol);
        int gh = UiKit.dp(this, 108);
        gLvl.setLayoutParams(new LinearLayout.LayoutParams(0, gh, 1f));
        gTmp.setLayoutParams(new LinearLayout.LayoutParams(0, gh, 1f));
        gRow.addView(gLvl);
        gRow.addView(gTmp);
        hero.addView(gRow);

        UiKit.TelemetryGraphView bg = new UiKit.TelemetryGraphView(this);
        bg.setLabels("Bat Temp (" + UiKit.formatTemp(this, batTemp) + ")", "Charge (" + batPct + "%)");
        bg.setHistory(batTempHist, batLvlHist);
        LinearLayout.LayoutParams bglp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 110));
        bglp.topMargin = UiKit.dp(this, 8);
        bg.setLayoutParams(bglp);
        hero.addView(bg);
        contentContainer.addView(hero);

        BatteryProKt.appendBatteryProCards(this, contentContainer);
        addMapCard("BATTERY TELEMETRY", HardwareCollector.getBatteryInfo(this), UiKit.green());
    }

    private void renderDeviceTab(int accent) {
        LinearLayout hero = UiKit.card(this, accent);
        hero.addView(UiKit.cardTitle(this, "DEVICE IDENTITY", accent));
        TextView model = new TextView(this);
        model.setText(Build.MANUFACTURER.toUpperCase(Locale.US) + " " + Build.MODEL);
        model.setTextColor(UiKit.textPrimary(this));
        model.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        model.setTypeface(Typeface.DEFAULT_BOLD);
        hero.addView(model);

        LinearLayout pills = new LinearLayout(this);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = UiKit.dp(this, 10);
        pills.setLayoutParams(plp);
        TextView p1 = UiKit.badgePill(this, "Android " + Build.VERSION.RELEASE, accent);
        TextView p2 = UiKit.badgePill(this, HardwareCollector.isRooted() ? "ROOTED" : "UNROOTED",
                HardwareCollector.isRooted() ? UiKit.amber() : UiKit.green());
        LinearLayout.LayoutParams p2lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2lp.leftMargin = UiKit.dp(this, 8);
        p2.setLayoutParams(p2lp);
        pills.addView(p1);
        pills.addView(p2);
        hero.addView(pills);
        contentContainer.addView(hero);

        addMapCard("HARDWARE & BUILD DETAILS", HardwareCollector.getDeviceInfo(), accent);
    }

    private void renderMemoryTab(int accent) {
        int ramPct = HardwareCollector.getRamUsedPercent(this);
        int stoPct = HardwareCollector.getStorageUsedPercent();

        LinearLayout hero = UiKit.card(this, accent);
        hero.addView(UiKit.cardTitle(this, "MEMORY & STORAGE USAGE", accent));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        UiKit.RadialGaugeView gRam = new UiKit.RadialGaugeView(this, ramPct, ramPct + "%", "RAM USED", UiKit.accentSecondary(this));
        UiKit.RadialGaugeView gSto = new UiKit.RadialGaugeView(this, stoPct, stoPct + "%", "STORAGE USED", accent);
        int gh = UiKit.dp(this, 112);
        gRam.setLayoutParams(new LinearLayout.LayoutParams(0, gh, 1f));
        gSto.setLayoutParams(new LinearLayout.LayoutParams(0, gh, 1f));
        row.addView(gRam);
        row.addView(gSto);
        hero.addView(row);
        contentContainer.addView(hero);

        addMapCard("MEMORY & PARTITION DETAILS", HardwareCollector.getMemoryInfo(this), accent);
    }

    private void renderInfoSubTab() {
        contentContainer.removeAllViews();
        int accent = UiKit.accentPrimary(this);
        switch (currentInfoSub) {
            case 0: renderOverviewDashboard(); break;
            case 1: contentContainer.addView(DeepDeviceInfoKt.buildAllSpecsView(this)); break;
            case 2: renderCpuTab(accent); break;
            case 3: renderThermalTab(); break;
            case 4: {
                Map<String, String> gpu = HardwareCollector.getGpuInfo(this);
                LinearLayout gh = UiKit.card(this, UiKit.accentSecondary(this));
                gh.addView(UiKit.cardTitle(this, "GPU SILICON", UiKit.accentSecondary(this)));
                gh.addView(UiKit.buttonRow(this,
                        UiKit.kpiTile(this, "Renderer", gpu.get("GPU Renderer") != null ? gpu.get("GPU Renderer") : "N/A", UiKit.accentSecondary(this)),
                        UiKit.kpiTile(this, "Vulkan", gpu.get("Vulkan Support") != null ? gpu.get("Vulkan Support") : "N/A", accent)));
                contentContainer.addView(gh);
                addMapCard("GRAPHICS & RENDERING", gpu, UiKit.accentSecondary(this));
                break;
            }
            case 5: addMapCard("HW/SW CODECS & WIDEVINE DRM", AdvancedHardwareKt.getCodecsAndDrm(), accent); break;
            case 6: renderDeviceTab(accent); break;
            case 7: addMapCard("KERNEL, SELINUX & PARTITIONS", AdvancedHardwareKt.getKernelTreblePartitions(), UiKit.green()); break;
            case 8: renderMemoryTab(accent); break;
            case 9: {
                Map<String, String> disp = HardwareCollector.getDisplayInfo(this);
                LinearLayout dh = UiKit.card(this, accent);
                dh.addView(UiKit.cardTitle(this, "PANEL HIGHLIGHTS", accent));
                dh.addView(UiKit.buttonRow(this,
                        UiKit.kpiTile(this, "Resolution", disp.get("Resolution") != null ? disp.get("Resolution") : "N/A", accent),
                        UiKit.kpiTile(this, "Refresh", disp.get("Refresh Rate") != null ? disp.get("Refresh Rate") : "60 Hz", UiKit.accentSecondary(this))));
                contentContainer.addView(dh);
                addMapCard("DISPLAY PANEL", disp, accent);
                break;
            }
            case 10: renderBatteryTab(); break;
            case 11:
                addMapCard("USB OTG & CHARGING PROTOCOL", AdvancedHardwareKt.getUsbAndCharging(this), UiKit.amber());
                addMapCard("AUDIO ENGINE & HI-RES / DOLBY", AdvancedHardwareKt.getAudioCapabilities(this), UiKit.accentSecondary(this));
                break;
            case 12:
                List<Sensor> sensors = HardwareCollector.getAllSensors(this);
                LinearLayout sc = UiKit.card(this, accent);
                sc.addView(UiKit.cardTitle(this, "SENSORS (" + sensors.size() + " DETECTED)", accent));
                for (Sensor s : sensors) {
                    String detail = s.getVendor() + " • " + String.format(Locale.US, "%.2f mA", s.getPower());
                    sc.addView(UiKit.kvRow(this, s.getName(), detail));
                }
                contentContainer.addView(sc);
                break;
            case 13:
                List<Map<String, String>> cams = HardwareCollector.getCameraInfos(this);
                if (cams.isEmpty()) {
                    LinearLayout empty = UiKit.card(this, UiKit.accentSecondary(this));
                    empty.addView(UiKit.cardTitle(this, "CAMERA2 MODULES", UiKit.accentSecondary(this)));
                    empty.addView(UiKit.kvRow(this, "Status", "No cameras accessible"));
                    contentContainer.addView(empty);
                } else {
                    for (Map<String, String> cm : cams) addMapCard("CAMERA MODULE — " + cm.get("Camera ID"), cm, UiKit.accentSecondary(this));
                }
                break;
            case 14: {
                Map<String, String> net = HardwareCollector.getNetworkInfo(this);
                LinearLayout nh = UiKit.card(this, accent);
                nh.addView(UiKit.cardTitle(this, "CONNECTIVITY SUMMARY", accent));
                nh.addView(UiKit.buttonRow(this,
                        UiKit.kpiTile(this, "Active", net.get("Active Connection") != null ? net.get("Active Connection") : "Offline", UiKit.green()),
                        UiKit.kpiTile(this, "Wi-Fi", net.get("Wi-Fi Standard") != null ? net.get("Wi-Fi Standard") : "Standard", accent)));
                contentContainer.addView(nh);
                addMapCard("NETWORK & RADIO", net, accent);
                break;
            }
            case 15:
                List<String[]> apps = HardwareCollector.getInstalledApps(this);
                LinearLayout ac = UiKit.card(this, accent);
                ac.addView(UiKit.cardTitle(this, "USER APPS (" + apps.size() + ")", accent));
                for (String[] a : apps) ac.addView(UiKit.kvRow(this, a[0], a[2]));
                contentContainer.addView(ac);
                break;
        }
    }

    private LinearLayout addMapCard(String title, Map<String, String> data, int accent) {
        LinearLayout card = UiKit.card(this, accent);
        card.addView(UiKit.cardTitle(this, title, accent));
        boolean safe = UiKit.prefs(this).getBoolean("privacy_safe_mode", false);
        for (Map.Entry<String, String> e : data.entrySet()) {
            String k = e.getKey();
            String v = e.getValue();
            if (safe && k != null) {
                String kl = k.toLowerCase(Locale.US);
                if (kl.contains("ip ") || kl.equals("ip address") || kl.contains("ssid") || kl.contains("bssid")
                        || kl.contains("mac") || kl.contains("serial") || kl.contains("build id") || kl.contains("bootloader")) {
                    v = "•••••• (Hidden)";
                }
            }
            card.addView(UiKit.kvRow(this, k, v));
        }
        contentContainer.addView(card);
        return card;
    }

    private void renderSettingsTab() {
        OnboardingLangKt.appendSettingsLanguageAndPerms(this, contentContainer, () -> {
            buildShell();
            renderCurrentTab();
        });
        int accent = UiKit.accentPrimary(this);
        int greenCol = UiKit.adaptColor(this, UiKit.green());
        int magCol = UiKit.adaptColor(this, UiKit.accentSecondary(this));

        // 1. APPEARANCE & THEMES (Visual Theme Preview Cards + 8 Circular Color Swatches + Text Size + App Icon)
        LinearLayout prefCard = UiKit.card(this, accent);
        prefCard.addView(UiKit.cardTitle(this, "APPEARANCE & THEMES", accent));

        prefCard.addView(UiKit.subLabel(this, "Theme Style"));
        int theme = UiKit.prefs(this).getInt("theme_mode", 2);
        prefCard.addView(UiKit.buttonRow(this,
                UiKit.themePreviewCard(this, "Neon Dark", Color.parseColor("#080C16"), Color.parseColor("#162038"),
                        Color.parseColor("#00F0FF"), theme == 0, accent, v -> setThemeMode(0)),
                UiKit.themePreviewCard(this, "AMOLED", Color.parseColor("#000000"), Color.parseColor("#111622"),
                        Color.parseColor("#00FF9D"), theme == 1, accent, v -> {
                            UiKit.prefs(this).edit().putInt("refresh_ms", 3000).apply();
                            setThemeMode(1);
                        })));
        prefCard.addView(UiKit.buttonRow(this,
                UiKit.themePreviewCard(this, "Light", Color.parseColor("#F4F7FB"), Color.parseColor("#FFFFFF"),
                        Color.parseColor("#0284C7"), theme == 2, accent, v -> setThemeMode(2)),
                UiKit.themePreviewCard(this, "Midnight", Color.parseColor("#0F172A"), Color.parseColor("#273449"),
                        Color.parseColor("#F59E0B"), theme == 3, accent, v -> setThemeMode(3))));

        prefCard.addView(UiKit.subLabel(this, "Accent Color"));
        int accIdx = UiKit.prefs(this).getInt("accent_idx", 0);
        prefCard.addView(UiKit.buttonRow(this,
                UiKit.colorSwatch(this, "Cyan", Color.parseColor("#00F0FF"), accIdx == 0, v -> setAccent(0)),
                UiKit.colorSwatch(this, "Emerald", Color.parseColor("#00FF9D"), accIdx == 1, v -> setAccent(1)),
                UiKit.colorSwatch(this, "Orange", Color.parseColor("#FF7A00"), accIdx == 2, v -> setAccent(2)),
                UiKit.colorSwatch(this, "Violet", Color.parseColor("#A855F7"), accIdx == 3, v -> setAccent(3))));
        prefCard.addView(UiKit.buttonRow(this,
                UiKit.colorSwatch(this, "Rose", Color.parseColor("#FF2E88"), accIdx == 4, v -> setAccent(4)),
                UiKit.colorSwatch(this, "Gold", Color.parseColor("#F59E0B"), accIdx == 5, v -> setAccent(5)),
                UiKit.colorSwatch(this, "Sky", Color.parseColor("#38BDF8"), accIdx == 6, v -> setAccent(6)),
                UiKit.colorSwatch(this, "Lime", Color.parseColor("#84CC16"), accIdx == 7, v -> setAccent(7))));

        prefCard.addView(UiKit.subLabel(this, "Text Size"));
        int fsIdx = UiKit.prefs(this).getInt("font_scale_idx", 1);
        prefCard.addView(UiKit.segmentedControl(this, new String[]{"Small", "Normal", "Large"}, fsIdx, accent, idx -> {
            UiKit.prefs(this).edit().putInt("font_scale_idx", idx).apply();
            buildShell();
            renderCurrentTab();
        }));

        prefCard.addView(UiKit.subLabel(this, "App Launcher Icon"));
        int iconIdx = UiKit.prefs(this).getInt("app_icon", 0);
        prefCard.addView(UiKit.segmentedControl(this, new String[]{"Neon", "Minimal", "Classic"}, iconIdx, accent, this::switchAppIcon));
        contentContainer.addView(prefCard);

        // 2. DISPLAY & BEHAVIOR (Segmented Controls + Real Toggle Switches)
        LinearLayout dispCard = UiKit.card(this, accent);
        dispCard.addView(UiKit.cardTitle(this, "DISPLAY & BEHAVIOR", accent));

        dispCard.addView(UiKit.subLabel(this, "Default Startup Tab"));
        int startTab = UiKit.prefs(this).getInt("startup_tab", 0);
        dispCard.addView(UiKit.segmentedControl(this, new String[]{"Info", "Tests", "Tools"}, Math.min(startTab, 2), accent, idx -> {
            UiKit.prefs(this).edit().putInt("startup_tab", idx).apply();
            renderCurrentTab();
        }));

        dispCard.addView(UiKit.subLabel(this, "Live Header Badge"));
        int pillM = UiKit.prefs(this).getInt("live_pill_metric", 0);
        dispCard.addView(UiKit.segmentedControl(this, new String[]{"CPU °C", "Bat °C", "RAM %", "Power", "Hide"}, pillM, accent, this::setLiveMetric));

        boolean keepOn = UiKit.prefs(this).getBoolean("keep_screen_on", false);
        boolean compact = UiKit.prefs(this).getBoolean("compact_ui", false);
        boolean haptic = UiKit.prefs(this).getBoolean("haptic_feedback", true);
        boolean cpuMhzMode = UiKit.prefs(this).getBoolean("cpu_gauge_mhz", true);
        boolean autoRef = UiKit.prefs(this).getBoolean("auto_refresh", true);

        dispCard.addView(UiKit.rowDivider(this));
        dispCard.addView(UiKit.settingToggleRow(this, "Keep Screen Awake", "Prevent sleep during benchmarks & live monitoring", keepOn, accent, v -> {
            UiKit.prefs(this).edit().putBoolean("keep_screen_on", !keepOn).apply();
            UiKit.applySystemBars(this);
            renderCurrentTab();
        }));
        dispCard.addView(UiKit.rowDivider(this));
        dispCard.addView(UiKit.settingToggleRow(this, "Compact Density", "Tighter spacing to display more data per screen", compact, accent, v -> {
            UiKit.prefs(this).edit().putBoolean("compact_ui", !compact).apply();
            buildShell();
            renderCurrentTab();
        }));
        dispCard.addView(UiKit.rowDivider(this));
        dispCard.addView(UiKit.settingToggleRow(this, "Haptic Feedback", "Subtle tactile vibration on taps & switches", haptic, accent, v -> {
            UiKit.prefs(this).edit().putBoolean("haptic_feedback", !haptic).apply();
            renderCurrentTab();
        }));
        dispCard.addView(UiKit.rowDivider(this));
        dispCard.addView(UiKit.settingToggleRow(this, "CPU Gauge in MHz", "Show live clock speed instead of % load on Overview", cpuMhzMode, accent, v -> {
            UiKit.prefs(this).edit().putBoolean("cpu_gauge_mhz", !cpuMhzMode).apply();
            renderCurrentTab();
        }));
        dispCard.addView(UiKit.rowDivider(this));
        dispCard.addView(UiKit.settingToggleRow(this, "Auto Live Refresh", "Continuously update live sensors & telemetry graphs", autoRef, accent, v -> {
            boolean nv = !autoRef;
            UiKit.prefs(this).edit().putBoolean("auto_refresh", nv).apply();
            liveHandler.removeCallbacks(liveRefresher);
            if (nv) liveHandler.postDelayed(liveRefresher, UiKit.refreshMs(this));
            renderCurrentTab();
        }));
        contentContainer.addView(dispCard);

        // 3. HOME DASHBOARD CARDS (Clean Toggle Rows + Pinned Graph Segment)
        LinearLayout homeCard = UiKit.card(this, accent);
        homeCard.addView(UiKit.cardTitle(this, "HOME DASHBOARD LAYOUT", accent));
        boolean cGauges = UiKit.prefs(this).getBoolean("card_gauges", true);
        boolean cKpi = UiKit.prefs(this).getBoolean("card_kpi", true);
        boolean cBatPro = UiKit.prefs(this).getBoolean("card_battery_pro", true);
        boolean cSto = UiKit.prefs(this).getBoolean("card_storage", true);
        boolean cDev = UiKit.prefs(this).getBoolean("card_device", true);
        int pinned = UiKit.prefs(this).getInt("pinned_graph", 1);

        homeCard.addView(UiKit.subLabel(this, "Pinned Live Graph"));
        homeCard.addView(UiKit.segmentedControl(this, new String[]{"Off", "CPU Graph", "Battery Graph"}, pinned, accent, idx -> {
            UiKit.prefs(this).edit().putInt("pinned_graph", idx).apply();
            renderCurrentTab();
        }));
        homeCard.addView(UiKit.rowDivider(this));
        homeCard.addView(UiKit.settingToggleRow(this, "Live Telemetry Gauges", "CPU, RAM & Battery radial dials", cGauges, greenCol, v -> toggleCard("card_gauges", cGauges)));
        homeCard.addView(UiKit.rowDivider(this));
        homeCard.addView(UiKit.settingToggleRow(this, "System Snapshot KPIs", "Health score, free storage, display Hz & OS", cKpi, greenCol, v -> toggleCard("card_kpi", cKpi)));
        homeCard.addView(UiKit.rowDivider(this));
        homeCard.addView(UiKit.settingToggleRow(this, "Battery & Power Snapshot", "Live wattage, mA, mV & thermal zone", cBatPro, greenCol, v -> toggleCard("card_battery_pro", cBatPro)));
        homeCard.addView(UiKit.rowDivider(this));
        homeCard.addView(UiKit.settingToggleRow(this, "Storage Health Bar", "Internal partition capacity & free space", cSto, greenCol, v -> toggleCard("card_storage", cSto)));
        homeCard.addView(UiKit.rowDivider(this));
        homeCard.addView(UiKit.settingToggleRow(this, "Device & Silicon Details", "Model, board, kernel, uptime & verified boot", cDev, greenCol, v -> toggleCard("card_device", cDev)));
        contentContainer.addView(homeCard);

        // 4. TELEMETRY, UNITS & ALERTS
        LinearLayout unitCard = UiKit.card(this, greenCol);
        unitCard.addView(UiKit.cardTitle(this, "UNITS, REFRESH & ALERTS", greenCol));

        unitCard.addView(UiKit.subLabel(this, "Temperature Unit"));
        boolean useF = UiKit.useFahrenheit(this);
        unitCard.addView(UiKit.segmentedControl(this, new String[]{"Celsius (°C)", "Fahrenheit (°F)"}, useF ? 1 : 0, accent, idx -> {
            UiKit.prefs(this).edit().putBoolean("use_fahrenheit", idx == 1).apply();
            updateLivePill();
            renderCurrentTab();
        }));

        unitCard.addView(UiKit.subLabel(this, "Refresh Interval"));
        int[] rates = {500, 1000, 1500, 3000, 5000};
        int ms = UiKit.refreshMs(this);
        int rIdx = 2;
        for (int i = 0; i < rates.length; i++) if (rates[i] == ms) rIdx = i;
        unitCard.addView(UiKit.segmentedControl(this, new String[]{"0.5s", "1.0s", "1.5s", "3.0s", "5.0s"}, rIdx, accent, idx -> setRefresh(rates[idx])));

        unitCard.addView(UiKit.subLabel(this, "Battery Charge Limit Alarm"));
        int[] lims = {0, 80, 85, 90};
        int chLim = UiKit.prefs(this).getInt("charge_alarm_pct", 85);
        int lIdx = 2;
        for (int i = 0; i < lims.length; i++) if (lims[i] == chLim) lIdx = i;
        unitCard.addView(UiKit.segmentedControl(this, new String[]{"Off", "80%", "85%", "90%"}, lIdx, greenCol, idx -> setChargeLimit(lims[idx])));

        unitCard.addView(UiKit.subLabel(this, "Overheat Warning Threshold"));
        int[] warns = {0, 42, 45, 48};
        int warnC = UiKit.prefs(this).getInt("thermal_warn_c", 45);
        int wIdx = 2;
        for (int i = 0; i < warns.length; i++) if (warns[i] == warnC) wIdx = i;
        unitCard.addView(UiKit.segmentedControl(this, new String[]{"Off", "42°C", "45°C", "48°C"}, wIdx, UiKit.red(), idx -> setThermalWarn(warns[idx])));

        boolean thermVib = UiKit.prefs(this).getBoolean("thermal_vibrate", false);
        unitCard.addView(UiKit.rowDivider(this));
        unitCard.addView(UiKit.settingToggleRow(this, "Overheat Alert Vibration", "Vibrate once when device crosses thermal limit", thermVib, UiKit.red(), v -> {
            UiKit.prefs(this).edit().putBoolean("thermal_vibrate", !thermVib).apply();
            renderCurrentTab();
        }));

        unitCard.addView(UiKit.subLabel(this, "Accessibility & Scheduled Reports"));
        unitCard.addView(UiKit.buttonRow(this,
                UiKit.neonButton(this, "Voice Readout", magCol, v -> speakSummary()),
                UiKit.neonButton(this, "Daily Health Notif", greenCol, v -> scheduleHealthSummary(AlarmManager.INTERVAL_DAY))));
        contentContainer.addView(unitCard);

        // 5. PRIVACY, DATA & ABOUT
        LinearLayout legalCard = UiKit.card(this, accent);
        legalCard.addView(UiKit.cardTitle(this, "PRIVACY, DATA & ABOUT", accent));
        boolean safeMode = UiKit.prefs(this).getBoolean("privacy_safe_mode", false);
        legalCard.addView(UiKit.settingToggleRow(this, "Privacy Safe Mode", "Mask IP, Wi-Fi SSID, Build ID & Bootloader for screenshots", safeMode, accent, v -> {
            UiKit.prefs(this).edit().putBoolean("privacy_safe_mode", !safeMode).apply();
            renderCurrentTab();
        }));
        legalCard.addView(UiKit.rowDivider(this));
        legalCard.addView(UiKit.kvRow(this, "App Version", getAppVersionLabel()));
        legalCard.addView(UiKit.kvRow(this, "Package ID", getPackageName()));
        legalCard.addView(UiKit.kvRow(this, "Compatibility", "Android 5.0–15+ (API 21–34)"));
        legalCard.addView(UiKit.kvRow(this, "Updates", "In-Place Upgrade Ready", greenCol));
        legalCard.addView(UiKit.kvRow(this, "Data Privacy", "100% On-Device • Zero Tracking", greenCol));
        legalCard.addView(UiKit.buttonRow(this,
                UiKit.neonButton(this, "Export JSON", accent, v -> {
                    try {
                        File f = HardwareCollector.exportReport(this, "json");
                        Toast.makeText(this, "Saved: " + f.getName(), Toast.LENGTH_LONG).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Export error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }),
                UiKit.neonButton(this, "Clear Cache", UiKit.amber(), v -> clearAppCache()),
                UiKit.neonButton(this, "Check Updates", greenCol, v -> checkGitHubUpdates())));
        legalCard.addView(UiKit.buttonRow(this,
                UiKit.neonButton(this, "Privacy Policy", greenCol, v -> showPrivacyPolicy()),
                UiKit.neonButton(this, "Onboarding", accent, v -> showOnboardingDialog()),
                UiKit.neonButton(this, "Reset All", UiKit.red(), v -> resetAllSettings())));
        contentContainer.addView(legalCard);
    }

    private String getAppVersionLabel() {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            long vc = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            return "SpecLab v" + pi.versionName + " (Build " + vc + ")";
        } catch (Exception e) {
            return "SpecLab v1.1.0.0";
        }
    }

    private void checkGitHubUpdates() {
        Toast.makeText(this, "Checking GitHub Releases...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                java.net.URL url = new java.net.URL("https://api.github.com/repos/suryaavx/SpecLab/releases/latest");
                java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "SpecLab-Android");
                int code = conn.getResponseCode();
                if (code != 200) throw new Exception("HTTP " + code);
                java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
                org.json.JSONObject obj = new org.json.JSONObject(sb.toString());
                String latestTag = obj.optString("tag_name", "").trim();
                String htmlUrl = obj.optString("html_url", "https://github.com/suryaavx/SpecLab/releases");
                String currentVer = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                String cleanLatest = latestTag.startsWith("v") ? latestTag.substring(1) : latestTag;
                boolean newer = !cleanLatest.isEmpty() && !cleanLatest.equals(currentVer);
                liveHandler.post(() -> {
                    AlertDialog.Builder dlg = new AlertDialog.Builder(MainActivity.this);
                    if (newer) {
                        dlg.setTitle("Update Available: " + latestTag)
                           .setMessage("Installed: v" + currentVer + "\nLatest on GitHub: " + latestTag + "\n\nOpen GitHub Releases to download the latest signed APK?")
                           .setPositiveButton("Open GitHub", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl))))
                           .setNegativeButton("Later", null);
                    } else {
                        dlg.setTitle("SpecLab is Up to Date")
                           .setMessage("You are running v" + currentVer + " (latest GitHub release: " + (latestTag.isEmpty() ? "v" + currentVer : latestTag) + ").")
                           .setPositiveButton("View Releases", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl))))
                           .setNegativeButton("Close", null);
                    }
                    dlg.show();
                });
            } catch (Exception e) {
                liveHandler.post(() -> Toast.makeText(MainActivity.this, "Update check failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void clearAppCache() {
        long freed = 0L;
        try {
            File[] files = getCacheDir().listFiles();
            if (files != null) {
                for (File f : files) {
                    freed += f.length();
                    f.delete();
                }
            }
        } catch (Exception ignored) {}
        Toast.makeText(this, "Cleared cache (" + (freed / 1024L) + " KB freed)", Toast.LENGTH_SHORT).show();
    }

    private void setLiveMetric(int idx) {
        UiKit.prefs(this).edit().putInt("live_pill_metric", idx).apply();
        updateLivePill();
        renderCurrentTab();
    }

    private void setChargeLimit(int pct) {
        UiKit.prefs(this).edit().putInt("charge_alarm_pct", pct).apply();
        Toast.makeText(this, pct == 0 ? "Charge limit alarm off" : ("Charge limit alarm set to " + pct + "%"), Toast.LENGTH_SHORT).show();
        renderCurrentTab();
    }

    private void setThermalWarn(int c) {
        UiKit.prefs(this).edit().putInt("thermal_warn_c", c).apply();
        updateLivePill();
        renderCurrentTab();
    }

    private void resetAllSettings() {
        UiKit.prefs(this).edit().clear().putBoolean("onboarding_done", true).apply();
        Toast.makeText(this, "Settings reset to defaults", Toast.LENGTH_SHORT).show();
        buildShell();
        renderCurrentTab();
    }

    private void switchAppIcon(int idx) {
        String[] aliases = {"com.speclab.app.LauncherNeon", "com.speclab.app.LauncherMinimal", "com.speclab.app.LauncherClassic"};
        PackageManager pm = getPackageManager();
        for (int i = 0; i < aliases.length; i++) {
            pm.setComponentEnabledSetting(new ComponentName(getPackageName(), aliases[i]),
                    i == idx ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
        }
        UiKit.prefs(this).edit().putInt("app_icon", idx).apply();
        Toast.makeText(this, "App icon updated! Launcher will refresh shortly.", Toast.LENGTH_LONG).show();
        renderCurrentTab();
    }

    private void toggleCard(String key, boolean current) {
        UiKit.prefs(this).edit().putBoolean(key, !current).apply();
        renderCurrentTab();
    }

    private void scheduleHealthSummary(long intervalMs) {
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(this, HealthSummaryReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(this, 808, i, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        if (am != null) {
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 5000L, intervalMs, pi);
            Toast.makeText(this, "Daily health summary notification scheduled!", Toast.LENGTH_LONG).show();
        }
    }

    private void setThemeMode(int mode) {
        UiKit.prefs(this).edit().putInt("theme_mode", mode).apply();
        buildShell();
        renderCurrentTab();
    }

    private void setAccent(int idx) {
        UiKit.prefs(this).edit().putInt("accent_idx", idx).apply();
        buildShell();
        renderCurrentTab();
    }

    private void setRefresh(int ms) {
        UiKit.prefs(this).edit().putInt("refresh_ms", ms).apply();
        renderCurrentTab();
    }

    private void showOnboardingDialog() {
        OnboardingLangKt.showWelcomeWizard(this, () -> {
            buildShell();
            renderCurrentTab();
        });
    }

    private void showPrivacyPolicy() {
        new AlertDialog.Builder(this)
                .setTitle("SpecLab Privacy Policy")
                .setMessage("• All hardware telemetry, permission audits, benchmarks, and CSV/PDF/JSON reports stay strictly on your device.\n\n• SpecLab never uploads personal or device data without your explicit action.\n\n• Optional permissions (Mic, BLE Scan, Location, Overlay, Notifications) and root mode are strictly opt-in.")
                .setPositiveButton("Close", null)
                .show();
    }
}
