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
import com.speclab.app.kt.InfoTabsProKt;
import com.speclab.app.kt.NfcToolsKt;
import com.speclab.app.kt.AppStringsKt;
import com.speclab.app.kt.AutoUpdaterKt;
import com.speclab.app.kt.LinuxTerminalActivity;
import com.speclab.app.kt.MotionKitKt;
import com.speclab.app.kt.OnboardingLangKt;
import com.speclab.app.kt.SmartToolsKt;
import com.speclab.app.kt.StorageLabKt;
import com.speclab.app.kt.UsbFlashLabKt;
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
        "Overview", "All Specs", "CPU", "Thermal", "GPU", "Memory", "Battery", "Display", "Camera", "Network", "Sensors", "Apps", "USB & Audio"
    };

    private LinearLayout rootLayout;
    private ScrollView mainScroll;
    private boolean isUserTouchingScroll = false;
    private LinearLayout contentContainer;
    private LinearLayout subTabBar;
    private HorizontalScrollView subTabScroll;
    private LinearLayout bottomNav;
    private TextView livePill;
    private LinearLayout updateBanner;
    private TextView updateBannerText;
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
            if (!isUserTouchingScroll && currentTab == 0 && (currentInfoSub == 0 || currentInfoSub == 2 || currentInfoSub == 3 || currentInfoSub == 5 || currentInfoSub == 6)) {
                int sy = mainScroll != null ? mainScroll.getScrollY() : 0;
                UiKit.isLiveTick = true;
                try { renderInfoSubTab(); } finally { UiKit.isLiveTick = false; }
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
        else if ("battery".equals(openTab)) { currentTab = 0; currentInfoSub = 5; }
        else if ("terminal".equals(openTab)) { startActivity(new Intent(this, LinuxTerminalActivity.class)); }

        sampleLiveTelemetry();
        sampleLiveTelemetry();

        SmartToolsKt.logBatterySnapshot(this);
        buildShell();
        renderCurrentTab();

        if (!UiKit.prefs(this).getBoolean("onboarding_done", false)) {
            showOnboardingDialog();
        } else {
            AutoUpdaterKt.setBannerListener(tag -> runOnUiThread(() -> showUpdateBanner(tag)));
            String cachedUpd = AutoUpdaterKt.getCachedUpdateTag(this);
            if (cachedUpd != null) showUpdateBanner(cachedUpd);
            AutoUpdaterKt.autoCheckOnLaunch(this);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == StorageLabKt.REQ_PICK_HASH_FILE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            StorageLabKt.onFilePicked(this, data.getData());
            return;
        }
        if ((requestCode == UsbFlashLabKt.REQ_PICK_USB_OS_IMAGE || requestCode == UsbFlashLabKt.REQ_PICK_FASTBOOT_IMG)
                && resultCode == RESULT_OK && data != null && data.getData() != null) {
            UsbFlashLabKt.onImagePicked(this, requestCode, data.getData());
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
        String openTab = intent != null ? intent.getStringExtra("open_tab") : null;
        if (openTab != null) {
            if ("1".equals(openTab)) currentTab = 1;
            else if ("2".equals(openTab)) currentTab = 2;
            else if ("battery".equals(openTab)) { currentTab = 0; currentInfoSub = 5; }
            else if ("terminal".equals(openTab)) { startActivity(new Intent(this, LinuxTerminalActivity.class)); return; }
            refreshNavBars();
            renderCurrentTab();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        NfcToolsKt.enableForegroundDispatch(this);
        AutoUpdaterKt.resumePendingInstall(this);
        liveHandler.removeCallbacks(liveRefresher);
        if (UiKit.prefs(this).getBoolean("auto_refresh", true)) liveHandler.postDelayed(liveRefresher, UiKit.refreshMs(this));
    }

    @Override
    protected void onPause() {
        NfcToolsKt.disableForegroundDispatch(this);
        liveHandler.removeCallbacks(liveRefresher);
        if (toolsController != null) toolsController.stopLiveLabs();
        BatteryProKt.stopChargeCurve();
        try {
            sendBroadcast(new Intent(this, DeviceLensWidgetProvider.class).setAction(DeviceLensWidgetProvider.ACTION_REFRESH));
            sendBroadcast(new Intent(this, SpecLabBatteryWidgetProvider.class).setAction(SpecLabBatteryWidgetProvider.ACTION_REFRESH));
        } catch (Exception ignored) {}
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
        AppStringsKt.applyLayoutDirection(this);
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

        TextView verChip = new TextView(this);
        verChip.setText(UiKit.appVersionShort(this));
        verChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        verChip.setTypeface(Typeface.DEFAULT_BOLD);
        int accHdr = UiKit.accentPrimary(this);
        verChip.setTextColor(accHdr);
        verChip.setPadding(UiKit.dp(this, 7), UiKit.dp(this, 2), UiKit.dp(this, 7), UiKit.dp(this, 2));
        verChip.setBackground(UiKit.roundedRect(
                Color.argb(24, Color.red(accHdr), Color.green(accHdr), Color.blue(accHdr)),
                Color.argb(90, Color.red(accHdr), Color.green(accHdr), Color.blue(accHdr)), 10, 1, this));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.leftMargin = UiKit.dp(this, 6);
        verChip.setLayoutParams(vlp);

        header.addView(logo);
        header.addView(brand);
        header.addView(brandZ);
        header.addView(verChip);
        header.addView(spacer);
        header.addView(livePill);
        rootLayout.addView(header);

        // Persistent Update Reminder Banner (auto-shown whenever installed version < latest GitHub release)
        updateBanner = new LinearLayout(this);
        updateBanner.setOrientation(LinearLayout.HORIZONTAL);
        updateBanner.setGravity(Gravity.CENTER_VERTICAL);
        updateBanner.setVisibility(View.GONE);
        int coral = UiKit.accentSecondary(this);
        updateBanner.setBackground(UiKit.roundedRect(
                Color.argb(UiKit.isLight(this) ? 24 : 38, Color.red(coral), Color.green(coral), Color.blue(coral)),
                Color.argb(140, Color.red(coral), Color.green(coral), Color.blue(coral)), 16, 1, this));
        updateBanner.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 9), UiKit.dp(this, 14), UiKit.dp(this, 9));
        LinearLayout.LayoutParams ublp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ublp.leftMargin = UiKit.dp(this, 16);
        ublp.rightMargin = UiKit.dp(this, 16);
        ublp.bottomMargin = UiKit.dp(this, 8);
        updateBanner.setLayoutParams(ublp);

        updateBannerText = new TextView(this);
        updateBannerText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        updateBannerText.setTypeface(Typeface.DEFAULT_BOLD);
        updateBannerText.setTextColor(coral);
        updateBannerText.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView updAction = new TextView(this);
        updAction.setText(AppStringsKt.tr(this, "upd_btn_short"));
        updAction.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        updAction.setTypeface(Typeface.DEFAULT_BOLD);
        updAction.setTextColor(Color.WHITE);
        updAction.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 4), UiKit.dp(this, 10), UiKit.dp(this, 4));
        updAction.setBackground(UiKit.roundedRect(coral, coral, 12, 0, this));

        updateBanner.addView(updateBannerText);
        updateBanner.addView(updAction);
        updateBanner.setOnClickListener(v -> AutoUpdaterKt.openCachedOrCheckUpdate(MainActivity.this));
        rootLayout.addView(updateBanner);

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

        // Studio Docked Bottom Navigation Bar with crisp top divider and active tab capsules
        LinearLayout navWrapper = new LinearLayout(this);
        navWrapper.setOrientation(LinearLayout.VERTICAL);
        navWrapper.setBackgroundColor(UiKit.cardColor(this));
        navWrapper.setElevation(UiKit.dp(this, 12));

        View topHairline = new View(this);
        topHairline.setBackgroundColor(UiKit.borderColor(this));
        topHairline.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 1)));
        navWrapper.addView(topHairline);

        bottomNav = new LinearLayout(this);
        bottomNav.setOrientation(LinearLayout.HORIZONTAL);
        bottomNav.setGravity(Gravity.CENTER_VERTICAL);
        bottomNav.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 8), UiKit.dp(this, 10), UiKit.dp(this, 10));
        navWrapper.addView(bottomNav);

        FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        outerFrame.addView(navWrapper, dockLp);

        setContentView(outerFrame);
        MotionKitKt.startLivePulse(livePill);
        refreshNavBars();
    }

    private void refreshNavBars() {
        subTabScroll.setVisibility(currentTab == 0 ? View.VISIBLE : View.GONE);
        subTabBar.removeAllViews();
        int accent = UiKit.accentPrimary(this);
        String[] localizedInfoTabs = AppStringsKt.infoSubTabs(this);
        for (int i = 0; i < localizedInfoTabs.length; i++) {
            final int idx = i;
            TextView chip = new TextView(this);
            chip.setText(localizedInfoTabs[i]);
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
            if (sel) OnboardingLangKt.animatePillPop(chip);
            chip.setOnClickListener(v -> {
                int dir = idx - currentInfoSub;
                currentInfoSub = idx;
                refreshNavBars();
                renderInfoSubTab();
                MotionKitKt.animateTabChoreography(contentContainer, dir);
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

            item.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
            LinearLayout iconPill = new LinearLayout(this);
            iconPill.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(UiKit.dp(this, 56), UiKit.dp(this, 30));
            pillLp.gravity = Gravity.CENTER_HORIZONTAL;
            iconPill.setLayoutParams(pillLp);
            if (sel) {
                int pillFill = UiKit.isLight(this)
                        ? Color.argb(30, Color.red(accent), Color.green(accent), Color.blue(accent))
                        : Color.argb(44, Color.red(accent), Color.green(accent), Color.blue(accent));
                iconPill.setBackground(UiKit.roundedRect(pillFill, 0, 16, 0, this));
                OnboardingLangKt.animatePillPop(iconPill);
            }
            int iconCol = sel ? accent : UiKit.textSecondary(this);
            UiKit.NavIconView icon = new UiKit.NavIconView(this, i, iconCol);
            icon.setLayoutParams(new LinearLayout.LayoutParams(UiKit.dp(this, 20), UiKit.dp(this, 20)));
            iconPill.addView(icon);

            TextView navLbl = new TextView(this);
            navLbl.setText(navLabels[i]);
            navLbl.setGravity(Gravity.CENTER);
            navLbl.setSingleLine(true);
            navLbl.setEllipsize(android.text.TextUtils.TruncateAt.END);
            navLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            navLbl.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            navLbl.setTextColor(sel ? accent : UiKit.textSecondary(this));
            LinearLayout.LayoutParams lblLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lblLp.gravity = Gravity.CENTER_HORIZONTAL;
            lblLp.topMargin = UiKit.dp(this, 3);
            navLbl.setLayoutParams(lblLp);

            item.addView(iconPill);
            item.addView(navLbl);
            item.setOnClickListener(v -> {
                int dir = idx - currentTab;
                if (currentTab == 1 && idx != 1) testsController.cleanup();
                if (currentTab == 2 && idx != 2 && toolsController != null) toolsController.stopLiveLabs();
                BatteryProKt.stopChargeCurve();
                currentTab = idx;
                refreshNavBars();
                renderCurrentTab();
                MotionKitKt.animateTabChoreography(contentContainer, dir);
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
        MotionKitKt.animateCardCascade(contentContainer);
    }

    private void openToolDirectly(int packIdx) {
        if (toolsController != null) toolsController.openPack(packIdx);
        currentTab = 2;
        refreshNavBars();
        renderCurrentTab();
        MotionKitKt.animateTabChoreography(contentContainer, 1);
    }

    private void renderOverviewDashboard() {
        int accent = UiKit.accentPrimary(this);
        boolean showGauges = UiKit.prefs(this).getBoolean("card_gauges", true);
        boolean showKpi = UiKit.prefs(this).getBoolean("card_kpi", true);
        boolean showDevice = UiKit.prefs(this).getBoolean("card_device", true);
        int pinnedGraph = UiKit.prefs(this).getInt("pinned_graph", 1);

        // SpecLab 2.0 Material 3 Bento Hero + Quick-Launch Suite
        LinearLayout bentoBanner = UiKit.card(this, accent);
        bentoBanner.addView(UiKit.cardTitle(this, "QUICK LAUNCH  •  " + Build.MANUFACTURER.toUpperCase(Locale.US) + " " + Build.MODEL, accent));
        bentoBanner.addView(UiKit.buttonRow(this,
                UiKit.neonButton(this, "Linux Terminal", UiKit.green(), v -> startActivity(new Intent(this, LinuxTerminalActivity.class))),
                UiKit.neonButton(this, "3D GPU Bench", accent, v -> openToolDirectly(29))));
        bentoBanner.addView(UiKit.buttonRow(this,
                UiKit.neonButton(this, "Hardware Database", UiKit.accentSecondary(this), v -> openToolDirectly(30)),
                UiKit.neonButton(this, "Quick Tools", accent, v -> { currentTab = 2; refreshNavBars(); renderCurrentTab(); MotionKitKt.animateTabChoreography(contentContainer, 1); })));
        bentoBanner.addView(UiKit.buttonRow(this,
                UiKit.neonButton(this, "Display & Audio Cal", UiKit.green(), v -> openToolDirectly(31)),
                UiKit.neonButton(this, "Floating HUD", UiKit.amber(), v -> openToolDirectly(27))));
        contentContainer.addView(bentoBanner);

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
            g.setUnits("°C", "%");
            g.setXLabels("-60s", "-30s", "Now");
            if (pinnedGraph == 1) {
                g.setLabels("CPU Temp (" + UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this)) + ")",
                        "Clock (" + (int) HardwareCollector.getCpuFreqPercent() + "%)");
                g.setHistory(cpuTempHist, cpuFreqHist);
            } else {
                g.setLabels("Bat Temp (" + UiKit.formatTemp(this, HardwareCollector.getBatteryTempCelsius(this)) + ")",
                        "Charge (" + HardwareCollector.getBatteryLevel(this) + "%)");
                g.setHistory(batTempHist, batLvlHist);
            }
            g.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 162)));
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
        g.setUnits("°C", "%");
        g.setXLabels("-60s", "-30s", "Now");
        g.setLabels("CPU Temp (" + UiKit.formatTemp(this, HardwareCollector.getCpuTempCelsius(this)) + ")",
                "Avg Clock (" + (int) HardwareCollector.getCpuFreqPercent() + "%)");
        g.setHistory(cpuTempHist, cpuFreqHist);
        g.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 168)));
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
        bg.setUnits("°C", "%");
        bg.setXLabels("-60s", "-30s", "Now");
        bg.setLabels("Bat Temp (" + UiKit.formatTemp(this, batTemp) + ")", "Charge (" + batPct + "%)");
        bg.setHistory(batTempHist, batLvlHist);
        LinearLayout.LayoutParams bglp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 160));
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
            case 5: renderMemoryTab(accent); break;
            case 6: renderBatteryTab(); break;
            case 7: contentContainer.addView(InfoTabsProKt.buildDisplayProTab(this)); break;
            case 8: contentContainer.addView(InfoTabsProKt.buildCameraProTab(this)); break;
            case 9: contentContainer.addView(InfoTabsProKt.buildNetworkProTab(this)); break;
            case 10: contentContainer.addView(InfoTabsProKt.buildSensorsProTab(this)); break;
            case 11: contentContainer.addView(InfoTabsProKt.buildAppsProTab(this)); break;
            case 12: contentContainer.addView(InfoTabsProKt.buildUsbAudioProTab(this)); break;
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
        prefCard.addView(UiKit.cardTitle(this, AppStringsKt.tr(this, "appearance"), accent));

        prefCard.addView(UiKit.subLabel(this, "Theme Style"));
        int theme = UiKit.prefs(this).getInt("theme_mode", 2);
        prefCard.addView(UiKit.buttonRow(this,
                UiKit.themePreviewCard(this, "Obsidian", Color.parseColor("#0B0E13"), Color.parseColor("#151B24"),
                        Color.parseColor("#2DD4BF"), theme == 0, accent, v -> setThemeMode(0)),
                UiKit.themePreviewCard(this, "AMOLED", Color.parseColor("#000000"), Color.parseColor("#111622"),
                        Color.parseColor("#00FF9D"), theme == 1, accent, v -> {
                            UiKit.prefs(this).edit().putInt("refresh_ms", 3000).apply();
                            setThemeMode(1);
                        })));
        prefCard.addView(UiKit.buttonRow(this,
                UiKit.themePreviewCard(this, "Studio Light", Color.parseColor("#F6F4EF"), Color.parseColor("#FFFFFF"),
                        Color.parseColor("#0D9488"), theme == 2, accent, v -> setThemeMode(2)),
                UiKit.themePreviewCard(this, "Midnight", Color.parseColor("#0F172A"), Color.parseColor("#273449"),
                        Color.parseColor("#F59E0B"), theme == 3, accent, v -> setThemeMode(3))));

        prefCard.addView(UiKit.subLabel(this, "Accent Color"));
        int accIdx = UiKit.prefs(this).getInt("accent_idx", 0);
        prefCard.addView(UiKit.buttonRow(this,
                UiKit.colorSwatch(this, "Teal", Color.parseColor("#0D9488"), accIdx == 0, v -> setAccent(0)),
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
        dispCard.addView(UiKit.cardTitle(this, AppStringsKt.tr(this, "display_behavior"), accent));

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
        AppStringsKt.applyLayoutDirection(this);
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
        boolean fluidAnim = UiKit.prefs(this).getBoolean("smooth_animations", true);
        dispCard.addView(UiKit.rowDivider(this));
        dispCard.addView(UiKit.settingToggleRow(this, "Smooth Animations", "Enable screen transitions and animated meters", fluidAnim, accent, v -> {
            UiKit.prefs(this).edit().putBoolean("smooth_animations", !fluidAnim).apply();
            MotionKitKt.startLivePulse(livePill);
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
        homeCard.addView(UiKit.cardTitle(this, AppStringsKt.tr(this, "home_layout"), accent));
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
        legalCard.addView(UiKit.cardTitle(this, AppStringsKt.tr(this, "privacy_about"), accent));
        boolean safeMode = UiKit.prefs(this).getBoolean("privacy_safe_mode", false);
        legalCard.addView(UiKit.settingToggleRow(this, "Privacy Safe Mode", "Mask IP, Wi-Fi SSID, Build ID & Bootloader for screenshots", safeMode, accent, v -> {
            UiKit.prefs(this).edit().putBoolean("privacy_safe_mode", !safeMode).apply();
            renderCurrentTab();
        }));
        legalCard.addView(UiKit.rowDivider(this));
        boolean autoUpd = UiKit.prefs(this).getBoolean("auto_check_updates", true);
        legalCard.addView(UiKit.settingToggleRow(this, AppStringsKt.tr(this, "auto_check_updates"), AppStringsKt.tr(this, "auto_check_sub"), autoUpd, greenCol, v -> {
            UiKit.prefs(this).edit().putBoolean("auto_check_updates", !autoUpd).apply();
            renderCurrentTab();
        }));
        legalCard.addView(UiKit.rowDivider(this));
        legalCard.addView(UiKit.kvRow(this, "App Version", getAppVersionLabel()));
        legalCard.addView(UiKit.kvRow(this, "Package ID", getPackageName()));
        legalCard.addView(UiKit.kvRow(this, "Compatibility", "Android 5.0–16+ (API 21–36)"));
        legalCard.addView(UiKit.kvRow(this, "Updates", "In-place upgrade supported", greenCol));
        legalCard.addView(UiKit.kvRow(this, "Data Privacy", "On-device only", greenCol));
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
                UiKit.neonButton(this, AppStringsKt.tr(this, "check_updates"), greenCol, v -> checkGitHubUpdates())));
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
            return "SpecLab v" + UiKit.appVersionName(this);
        }
    }

    private static int compareSemVer(String a, String b) {
        String[] pa = a.replaceAll("[^0-9.]", "").split("\\.");
        String[] pb = b.replaceAll("[^0-9.]", "").split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = 0; try { if (i < pa.length && !pa[i].isEmpty()) va = Integer.parseInt(pa[i]); } catch (NumberFormatException ignored) {}
            int vb = 0; try { if (i < pb.length && !pb[i].isEmpty()) vb = Integer.parseInt(pb[i]); } catch (NumberFormatException ignored) {}
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private void showUpdateBanner(String latestTag) {
        if (updateBanner == null || updateBannerText == null) return;
        updateBannerText.setText(AppStringsKt.tr(this, "upd_banner_prefix") + latestTag);
        updateBanner.setVisibility(View.VISIBLE);
    }

    private void checkGitHubUpdates() {
        AutoUpdaterKt.checkForUpdates(this, false);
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
        UiKit.dialogBuilder(this)
                .setTitle("SpecLab Privacy Policy")
                .setMessage("• All hardware telemetry, permission audits, benchmarks, and CSV/PDF/JSON reports stay strictly on your device.\n\n• SpecLab never uploads personal or device data without your explicit action.\n\n• Optional permissions (Mic, BLE Scan, Location, Overlay, Notifications) and root mode are strictly opt-in.")
                .setPositiveButton("Close", null)
                .show();
    }
}
