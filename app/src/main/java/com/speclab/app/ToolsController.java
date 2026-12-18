package com.speclab.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.speclab.app.kt.AudioLabKt;
import com.speclab.app.kt.CameraFpsLabKt;
import com.speclab.app.kt.CryptoVaultLabKt;
import com.speclab.app.kt.DevRadioLabKt;
import com.speclab.app.kt.DeveloperExtrasKt;
import com.speclab.app.kt.FieldToolsKt;
import com.speclab.app.kt.GpsNavLabKt;
import com.speclab.app.kt.MediaCodecLabKt;
import com.speclab.app.kt.MotionLabKt;
import com.speclab.app.kt.NetProLabKt;
import com.speclab.app.kt.NfcToolsKt;
import com.speclab.app.kt.OfflineLabKt;
import com.speclab.app.kt.AppStringsKt;
import com.speclab.app.kt.OnboardingLangKt;
import com.speclab.app.kt.PerformanceV4Kt;
import com.speclab.app.kt.PowerUserKt;
import com.speclab.app.kt.PrivacySecurityV4Kt;
import com.speclab.app.kt.ProSystemKt;
import com.speclab.app.kt.QrLightLabKt;
import com.speclab.app.kt.RfSignalLabKt;
import com.speclab.app.kt.RootLabKt;
import com.speclab.app.kt.SmartToolsKt;
import com.speclab.app.kt.SpeedTestKt;
import com.speclab.app.kt.StorageLabKt;
import com.speclab.app.kt.ThermalStressLabKt;
import com.speclab.app.kt.UsbOtgLabKt;
import com.speclab.app.kt.BenchmarkSuiteKt;
import com.speclab.app.kt.BenchHistoryKt;
import com.speclab.app.kt.ChargeLoggerKt;
import com.speclab.app.kt.FloatingHudKt;
import com.speclab.app.kt.Gpu3DBenchKt;
import com.speclab.app.kt.OfflineHardwareDbKt;
import com.speclab.app.kt.StudioCalibrationKt;
import com.speclab.app.kt.ProToolsV2Kt;
import com.speclab.app.kt.MegaToolsV3Kt;
import com.speclab.app.kt.ScreenOledLabKt;
import com.speclab.app.kt.ToolGuidesKt;
import com.speclab.app.kt.ToolIconView;
import com.speclab.app.kt.UtilitiesV4Kt;
import com.speclab.app.kt.LinuxTerminalActivity;
import com.speclab.app.kt.MotionKitKt;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;

public class ToolsController {
    private final Activity activity;
    private int activePack = -1; // -1 = Visual 2-Column Tool Hub Grid
    private int activeFilter = 0; // 0=All, 1=Root & System, 2=Hardware, 3=Network, 4=Utilities
    private final String[] filterLabels = { "All (44)", "Root & System", "Hardware", "Network", "Utilities" };
    // Category per module (1=Root & System, 2=Hardware, 3=Network, 4=Utilities)
    private final int[] packCats = {
        3, 2, 3, 2,
        2, 3, 2, 2,
        2, 1, 2, 3,
        4, 4, 2, 1,
        1, 4, 4, 1,
        4, 1, 1, 4,
        2, 4,
        4, 2, 2,
        2, 4, 2,
        2, 2, 3, 3,
        4, 3, 2, 2,
        4, 1, 1, 3
    };

    private final String[] packTitles = {
        "Speed Test", "NFC Tools", "RF & Signal", "Motion Lab",
        "Display & Cam", "Net & WoL", "Media & DRM", "USB & Gamepad",
        "Storage & Hash", "Dev & RF Kit", "Thermal Stress", "GPS Speed & Pin",
        "Crypto & Vault", "QR & Light Lab", "Audio Lab", "Root Lab",
        "Pro System", "Offline DB", "Field Tools", "Power Tools",
        "Smart & Buyer", "Performance", "Privacy Audit", "Utilities & Dev",
        "Screen & OLED Lab", "Benchmark Suite",
        "Bench History & Card", "Floating Perf HUD", "Charge & Health Log",
        "3D GPU Benchmark", "Hardware DB (65K)", "Studio Calibration",
        "Chip & ISA Decoder", "Cache & RAM Latency", "LAN & Port Scanner", "Bluetooth & BLE Radar",
        "PCI, BT & IANA DB", "5G/4G RF Band Atlas", "Hi-Res 48kHz DAC Lab", "4K Optical & OLED Charts",
        "RF & Electronics Calc", "APK & Binary Hex Lab", "Kernel & Thermal Zones", "HTTPS & TLS Cert Lab"
    };

    private final String[] packSubs = {
        "Mbps, Ping, Jitter & ISP", "Read, Write, Clone & Lock", "Wi-Fi, 5G Tower, LAN, GNSS", "Seismometer, G-Force, Baro",
        "Live FPS, Lenses & Color", "Wake-on-LAN, SSL & CIDR", "Widevine L1, Codecs & BT", "OTG Flash, Fastboot, Sticks & Cable",
        "UFS Speed, Hash & Mounts", "Hidden Menus, Logcat & RF", "CPU Throttle & Thermal Map", "Speedometer, 0-100 & Pin",
        "StrongBox, AES-GCM & Certs", "Offline QR, Lux & Morse", "dB Meter, Eject & Tone Gen", "SU, Modules, Kernel, ADB & Tweaks",
        "Private DNS, ADB & /proc", "SoC DB, ARFCN & Hash", "Metal, Level, Loupe & QR", "APK Extractor & USB-OTG",
        "Health Score & Buyer Mode", "Game FPS, Cache & Pin", "Security Patch & Perms", "Ruler, SOS, Export & Logs",
        "Touch Hz, FPS & OLED Check", "CPU, Crypto & RAM Bench",
        "Run Diff, PNG Card & CSV", "Live FPS, Temp & Watt Pill", "Charging Curve & mAh Health",
        "OpenGL ES 2K PBR Shaders", "40K MAC OUI, 25K USB & SoC", "Lossless WAV & 4K OLED",
        "64-Chip DB, ARMv9 ISA & Mitigations", "L1/L2/L3/DRAM Pointer-Chase ns", "/24 Subnet Hosts & TCP Ports", "BLE 5.x PHY, Coded & Paired",
        "PCI-SIG, 12K Ports & BT SIG IDs", "n1-n261, B1-B41 & MCC-MNC", "6 Lossless 48kHz WAVs & DAC", "ISO-12233, ColorChecker & 10-Bit",
        "Ohm, dBm, mW & FSPL Loss", "SHA-256, Magic & Hex Dump", "All Thermal Zones & /proc/mem", "TLS Cipher, Cert Expiry & TTFB"
    };

    public ToolsController(Activity activity) {
        this.activity = activity;
    }

    public void stopLiveLabs() {
        AudioLabKt.stopAll();
        RfSignalLabKt.stopAll();
        FieldToolsKt.stopAll();
        MotionLabKt.stopAll();
        CameraFpsLabKt.stopAll();
        UsbOtgLabKt.stopAll();
        ThermalStressLabKt.stopAll();
        GpsNavLabKt.stopAll();
        QrLightLabKt.stopAll();
        ScreenOledLabKt.stopAll();
        Gpu3DBenchKt.stopAll();
        StudioCalibrationKt.stopAll();
        MegaToolsV3Kt.stopAll();
    }

    private Runnable lastRender = null;

    public void openPack(int packIdx) {
        this.activePack = packIdx;
    }

    public boolean handleBackPress() {
        if (activePack >= 0) {
            activePack = -1;
            if (lastRender != null) lastRender.run();
            return true;
        }
        return false;
    }

    public View buildView() {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);

        Runnable render = new Runnable() {
            @Override
            public void run() {
                stopLiveLabs();
                root.removeAllViews();

                if (activePack < 0) {
                    buildHubGrid(root, this);
                    OnboardingLangKt.animateContentEntrance(root);
                } else {
                    LinearLayout hdr = new LinearLayout(activity);
                    hdr.setOrientation(LinearLayout.HORIZONTAL);
                    hdr.setGravity(Gravity.CENTER_VERTICAL);
                    LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    hlp.bottomMargin = UiKit.dp(activity, 12);
                    hdr.setLayoutParams(hlp);

                    TextView backBtn = new TextView(activity);
                    backBtn.setText(OnboardingLangKt.allToolsBackLabel(activity));
                    backBtn.setTextSize(12f);
                    backBtn.setTypeface(Typeface.DEFAULT_BOLD);
                    int acc = UiKit.accentPrimary(activity);
                    backBtn.setTextColor(UiKit.isLight(activity) ? Color.WHITE : Color.parseColor("#080C16"));
                    backBtn.setPadding(UiKit.dp(activity, 14), UiKit.dp(activity, 8), UiKit.dp(activity, 14), UiKit.dp(activity, 8));
                    backBtn.setBackground(UiKit.roundedRect(acc, acc, 18, 1, activity));
                    backBtn.setOnClickListener(v -> {
                        activePack = -1;
                        run();
                    });
                    hdr.addView(backBtn);

                    TextView title = new TextView(activity);
                    title.setText(packTitles[activePack]);
                    title.setTextSize(16f);
                    title.setTypeface(Typeface.DEFAULT_BOLD);
                    title.setTextColor(UiKit.textPrimary(activity));
                    title.setPadding(UiKit.dp(activity, 12), 0, UiKit.dp(activity, 8), 0);
                    title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    hdr.addView(title);

                    final int guidePackIdx = activePack;
                    TextView guideBtn = new TextView(activity);
                    guideBtn.setText(AppStringsKt.tr(activity, "guide"));
                    guideBtn.setTextSize(12f);
                    guideBtn.setTypeface(Typeface.DEFAULT_BOLD);
                    guideBtn.setTextColor(acc);
                    guideBtn.setPadding(UiKit.dp(activity, 14), UiKit.dp(activity, 7), UiKit.dp(activity, 14), UiKit.dp(activity, 7));
                    int tintFill = Color.argb(UiKit.isLight(activity) ? 22 : 34, Color.red(acc), Color.green(acc), Color.blue(acc));
                    guideBtn.setBackground(UiKit.roundedRect(tintFill, acc, 16, 1, activity));
                    OnboardingLangKt.attachPressBounce(guideBtn);
                    guideBtn.setOnClickListener(v -> ToolGuidesKt.showGuide(activity, guidePackIdx));
                    hdr.addView(guideBtn);

                    root.addView(hdr);

                    switch (activePack) {
                        case 0: root.addView(SpeedTestKt.buildSpeedTestView(activity)); break;
                        case 1: root.addView(NfcToolsKt.buildNfcToolsView(activity)); break;
                        case 2: root.addView(RfSignalLabKt.buildRfSignalView(activity)); break;
                        case 3: root.addView(MotionLabKt.buildMotionLabView(activity)); break;
                        case 4: root.addView(CameraFpsLabKt.buildCameraFpsView(activity)); break;
                        case 5: root.addView(NetProLabKt.buildNetProView(activity)); break;
                        case 6: root.addView(MediaCodecLabKt.buildMediaCodecView(activity)); break;
                        case 7: root.addView(UsbOtgLabKt.buildUsbOtgView(activity)); break;
                        case 8: root.addView(StorageLabKt.buildStorageLabView(activity)); break;
                        case 9: root.addView(DevRadioLabKt.buildDevRadioView(activity)); break;
                        case 10: root.addView(ThermalStressLabKt.buildThermalStressView(activity)); break;
                        case 11: root.addView(GpsNavLabKt.buildGpsNavView(activity)); break;
                        case 12: root.addView(CryptoVaultLabKt.buildCryptoVaultView(activity)); break;
                        case 13: root.addView(QrLightLabKt.buildQrLightView(activity)); break;
                        case 14: root.addView(AudioLabKt.buildAudioLabView(activity)); break;
                        case 15: root.addView(RootLabKt.buildRootLabView(activity)); break;
                        case 16: root.addView(ProSystemKt.buildProSystemView(activity)); break;
                        case 17: root.addView(OfflineLabKt.buildOfflineLabView(activity)); break;
                        case 18: root.addView(FieldToolsKt.buildFieldToolsView(activity)); break;
                        case 19: root.addView(PowerUserKt.buildPowerUserView(activity)); break;
                        case 20: SmartToolsKt.appendSmartTools(activity, root); break;
                        case 21: root.addView(PerformanceV4Kt.buildPerformanceView(activity)); break;
                        case 22: root.addView(PrivacySecurityV4Kt.buildPrivacyView(activity)); break;
                        case 23:
                            root.addView(UtilitiesV4Kt.buildUtilitiesView(activity));
                            appendOverlayExportAndDev(root);
                            break;
                        case 24: root.addView(ScreenOledLabKt.buildScreenOledView(activity)); break;
                        case 25: root.addView(BenchmarkSuiteKt.buildBenchmarkView(activity)); break;
                        case 26: root.addView(BenchHistoryKt.buildHistoryAndCardView(activity)); break;
                        case 27: root.addView(FloatingHudKt.buildHudView(activity)); break;
                        case 28: root.addView(ChargeLoggerKt.buildChargeLoggerView(activity)); break;
                        case 29: root.addView(Gpu3DBenchKt.buildGpu3DBenchView(activity)); break;
                        case 30: root.addView(OfflineHardwareDbKt.buildHardwareDbView(activity)); break;
                        case 31: root.addView(StudioCalibrationKt.buildStudioCalibrationView(activity)); break;
                        case 32: root.addView(ProToolsV2Kt.buildChipIsaDecoderView(activity)); break;
                        case 33: root.addView(ProToolsV2Kt.buildCacheLatencyLabView(activity)); break;
                        case 34: root.addView(ProToolsV2Kt.buildLanPortScannerView(activity)); break;
                        case 35: root.addView(ProToolsV2Kt.buildBluetoothRadarView(activity)); break;
                        case 36: root.addView(MegaToolsV3Kt.buildPciBtDbView(activity)); break;
                        case 37: root.addView(MegaToolsV3Kt.buildRfBandAtlasView(activity)); break;
                        case 38: root.addView(MegaToolsV3Kt.buildAudiophileLabView(activity)); break;
                        case 39: root.addView(MegaToolsV3Kt.buildChartViewerView(activity)); break;
                        case 40: root.addView(MegaToolsV3Kt.buildEngCalcView(activity)); break;
                        case 41: root.addView(MegaToolsV3Kt.buildHexInspectorView(activity)); break;
                        case 42: root.addView(MegaToolsV3Kt.buildKernelExplorerView(activity)); break;
                        default: root.addView(MegaToolsV3Kt.buildHttpTlsLabView(activity)); break;
                    }
                    if (root.getChildCount() > 1 && root.getChildAt(1) instanceof ViewGroup) {
                        MotionKitKt.animateCardCascade((ViewGroup) root.getChildAt(1));
                    }
                }
            }
        };

        lastRender = render;
        render.run();
        return root;
    }

    private void buildHubGrid(LinearLayout root, Runnable render) {
        int[] palette = {
            UiKit.accentPrimary(activity),
            UiKit.accentSecondary(activity),
            UiKit.green(),
            UiKit.amber()
        };

        TextView hubHdr = new TextView(activity);
        hubHdr.setText("SPECLAB 2.1 STUDIO  •  45 MODULES");
        hubHdr.setTextSize(11f);
        hubHdr.setTypeface(Typeface.DEFAULT_BOLD);
        hubHdr.setLetterSpacing(0.08f);
        hubHdr.setTextColor(UiKit.textSecondary(activity));
        hubHdr.setPadding(UiKit.dp(activity, 4), 0, 0, UiKit.dp(activity, 8));
        root.addView(hubHdr);

        // Featured Linux Terminal Hero Card (Termux-style BusyBox 1.37 + Alpine 3.21)
        LinearLayout termCard = UiKit.card(activity, UiKit.green());
        termCard.addView(UiKit.cardTitle(activity, "LINUX TERMINAL", UiKit.green()));
        TextView termSub = new TextView(activity);
        termSub.setText("Local BusyBox ash + Alpine 3.21 shell with multi-session tabs and hardware keys.");
        termSub.setTextSize(12f);
        termSub.setTextColor(UiKit.textSecondary(activity));
        termCard.addView(termSub);
        termCard.addView(UiKit.neonButton(activity, "Open Terminal", UiKit.green(), v ->
                activity.startActivity(new Intent(activity, LinuxTerminalActivity.class))));
        root.addView(termCard);

        android.widget.HorizontalScrollView filterScroll = new android.widget.HorizontalScrollView(activity);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filterRow = new LinearLayout(activity);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setPadding(0, 0, 0, UiKit.dp(activity, 12));
        int accCol = UiKit.accentPrimary(activity);
        String[] locFilters = AppStringsKt.toolFilterLabels(activity);
        for (int fIdx = 0; fIdx < locFilters.length; fIdx++) {
            final int fi = fIdx;
            boolean sel = (activeFilter == fi);
            TextView pill = new TextView(activity);
            pill.setText(locFilters[fi]);
            pill.setTextSize(12f);
            pill.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            pill.setTextColor(sel ? (UiKit.isLight(activity) ? Color.WHITE : Color.parseColor("#080C16")) : UiKit.textPrimary(activity));
            pill.setPadding(UiKit.dp(activity, 14), UiKit.dp(activity, 7), UiKit.dp(activity, 14), UiKit.dp(activity, 7));
            pill.setBackground(UiKit.roundedRect(sel ? accCol : UiKit.cardColor(activity), sel ? accCol : UiKit.borderColor(activity), 16, 1, activity));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.rightMargin = UiKit.dp(activity, 8);
            pill.setLayoutParams(plp);
            pill.setOnClickListener(v -> {
                activeFilter = fi;
                render.run();
            });
            filterRow.addView(pill);
        }
        filterScroll.addView(filterRow);
        root.addView(filterScroll);

        java.util.List<Integer> visible = new java.util.ArrayList<>();
        for (int k = 0; k < packTitles.length; k++) {
            if (activeFilter == 0 || packCats[k] == activeFilter) visible.add(k);
        }

        int gap = UiKit.dp(activity, 10);
        for (int i = 0; i < visible.size(); i += 2) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = gap;
            row.setLayoutParams(rlp);

            for (int c = 0; c < 2; c++) {
                if (i + c >= visible.size()) break;
                int idx = visible.get(i + c);
                int col = palette[idx % palette.length];

                LinearLayout tile = new LinearLayout(activity);
                tile.setOrientation(LinearLayout.VERTICAL);
                int pad = UiKit.dp(activity, 14);
                tile.setPadding(pad, pad, pad, pad);
                tile.setBackground(UiKit.roundedRect(UiKit.cardColor(activity), UiKit.borderColor(activity), 20, 1, activity));
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (c == 0) tlp.rightMargin = gap / 2;
                else tlp.leftMargin = gap / 2;
                tile.setLayoutParams(tlp);

                LinearLayout topBadgeRow = new LinearLayout(activity);
                topBadgeRow.setOrientation(LinearLayout.HORIZONTAL);
                topBadgeRow.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams bRowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                bRowLp.bottomMargin = UiKit.dp(activity, 10);
                topBadgeRow.setLayoutParams(bRowLp);

                int dispCol = UiKit.adaptColor(activity, col);
                String[] catTags = { "ALL", "SYS", "HW", "NET", "UTIL" };
                int catId = (idx < packCats.length) ? packCats[idx] : 4;

                LinearLayout iconBadge = new LinearLayout(activity);
                iconBadge.setGravity(Gravity.CENTER);
                iconBadge.setBackground(UiKit.roundedRect(
                        Color.argb(UiKit.isLight(activity) ? 24 : 38, Color.red(dispCol), Color.green(dispCol), Color.blue(dispCol)),
                        Color.argb(95, Color.red(dispCol), Color.green(dispCol), Color.blue(dispCol)), 11, 1, activity));
                iconBadge.setLayoutParams(new LinearLayout.LayoutParams(UiKit.dp(activity, 34), UiKit.dp(activity, 34)));
                ToolIconView vecIcon = new ToolIconView(activity, idx, dispCol);
                vecIcon.setLayoutParams(new LinearLayout.LayoutParams(UiKit.dp(activity, 20), UiKit.dp(activity, 20)));
                iconBadge.addView(vecIcon);
                topBadgeRow.addView(iconBadge);

                View sp = new View(activity);
                sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                topBadgeRow.addView(sp);

                TextView catPill = new TextView(activity);
                catPill.setText(catTags[catId]);
                catPill.setTextSize(9.5f);
                catPill.setTypeface(Typeface.DEFAULT_BOLD);
                catPill.setLetterSpacing(0.06f);
                catPill.setTextColor(UiKit.textSecondary(activity));
                catPill.setPadding(UiKit.dp(activity, 7), UiKit.dp(activity, 2), UiKit.dp(activity, 7), UiKit.dp(activity, 2));
                catPill.setBackground(UiKit.roundedRect(UiKit.tileColor(activity), UiKit.borderColor(activity), 8, 1, activity));
                topBadgeRow.addView(catPill);
                tile.addView(topBadgeRow);

                TextView tTitle = new TextView(activity);
                tTitle.setText(packTitles[idx]);
                tTitle.setTextSize(14f);
                tTitle.setTypeface(Typeface.DEFAULT_BOLD);
                tTitle.setTextColor(UiKit.textPrimary(activity));
                tile.addView(tTitle);

                TextView tSub = new TextView(activity);
                tSub.setText(packSubs[idx]);
                tSub.setTextSize(11f);
                tSub.setTextColor(UiKit.textSecondary(activity));
                tSub.setPadding(0, UiKit.dp(activity, 4), 0, 0);
                tile.addView(tSub);

                final int targetIdx = idx;
                tile.setOnClickListener(v -> {
                    activePack = targetIdx;
                    render.run();
                });
                row.addView(tile);
            }
            root.addView(row);
        }
    }

    private void appendOverlayExportAndDev(LinearLayout target) {
        LinearLayout ovCard = UiKit.card(activity, UiKit.accentPrimary(activity));
        ovCard.addView(UiKit.cardTitle(activity, "LIVE OVERLAY & MONITOR", UiKit.accentPrimary(activity)));
        ovCard.addView(UiKit.kvRow(activity, "Floating Overlay", OverlayService.overlayActive ? "ACTIVE" : "OFF",
                OverlayService.overlayActive ? UiKit.green() : UiKit.textSecondary(activity)));
        ovCard.addView(UiKit.buttonRow(activity,
                UiKit.neonButton(activity, OverlayService.overlayActive ? "Stop Overlay" : "Start Overlay", UiKit.accentPrimary(activity), v -> toggleOverlay()),
                UiKit.neonButton(activity, OverlayService.notifActive ? "Stop Notif" : "Notif Monitor", UiKit.accentSecondary(activity), v -> toggleNotif())));
        target.addView(ovCard);

        LinearLayout expCard = UiKit.card(activity, UiKit.accentSecondary(activity));
        expCard.addView(UiKit.cardTitle(activity, "EXPORT & SHARE REPORT", UiKit.accentSecondary(activity)));
        expCard.addView(UiKit.buttonRow(activity,
                UiKit.neonButton(activity, "PDF", UiKit.accentSecondary(activity), v -> doExport("pdf")),
                UiKit.neonButton(activity, "TXT", UiKit.accentPrimary(activity), v -> doExport("txt")),
                UiKit.neonButton(activity, "JSON", UiKit.green(), v -> doExport("json"))));
        target.addView(expCard);

        LinearLayout cmpCard = UiKit.card(activity, UiKit.accentPrimary(activity));
        cmpCard.addView(UiKit.cardTitle(activity, "BENCHMARK SCORE HISTORY", UiKit.accentPrimary(activity)));
        populateHistory(cmpCard);
        target.addView(cmpCard);

        DeveloperExtrasKt.appendDeveloperAndAlerts(activity, target);

        LinearLayout widCard = UiKit.card(activity, UiKit.amber());
        widCard.addView(UiKit.cardTitle(activity, "WIDGETS & SHORTCUTS", UiKit.amber()));
        TextView wTxt = new TextView(activity);
        wTxt.setText("• Home Widget: Long-press home screen → Widgets → SpecLab Live Monitor.\n• Quick Settings Tile: Pull down shade → Edit → add SpecLab Monitor.\n• App Shortcuts: Long-press the SpecLab icon for instant Benchmarks, Display Test, or Buyer Mode.");
        wTxt.setTextColor(UiKit.textSecondary(activity));
        wTxt.setTextSize(12f);
        widCard.addView(wTxt);
        target.addView(widCard);
    }

    private void populateHistory(LinearLayout card) {
        try {
            JSONArray arr = new JSONArray(UiKit.prefs(activity).getString("bench_history", "[]"));
            if (arr.length() == 0) {
                TextView empty = new TextView(activity);
                empty.setText("No benchmark scores saved yet. Run the Full Benchmark Suite in Tests.");
                empty.setTextColor(UiKit.textSecondary(activity));
                empty.setTextSize(12f);
                card.addView(empty);
            } else {
                for (int i = arr.length() - 1; i >= Math.max(0, arr.length() - 6); i--) {
                    JSONObject o = arr.getJSONObject(i);
                    card.addView(UiKit.kvRow(activity, o.optString("date"),
                            "1C " + o.optInt("single") + " • MC " + o.optInt("multi") + " • RAM " + o.optInt("ram") + " MB/s"));
                }
            }
        } catch (Exception ignored) {}
    }

    private void toggleOverlay() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(activity)) {
            Toast.makeText(activity, "Enable 'Display over other apps' for SpecLab", Toast.LENGTH_LONG).show();
            activity.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + activity.getPackageName())));
            return;
        }
        Intent svc = new Intent(activity, OverlayService.class);
        svc.setAction(OverlayService.overlayActive ? OverlayService.ACTION_STOP_OVERLAY : OverlayService.ACTION_START_OVERLAY);
        if (Build.VERSION.SDK_INT >= 26) activity.startForegroundService(svc);
        else activity.startService(svc);
        Toast.makeText(activity, OverlayService.overlayActive ? "Overlay stopped" : "Overlay started", Toast.LENGTH_SHORT).show();
    }

    private void toggleNotif() {
        if (Build.VERSION.SDK_INT >= 33 &&
                activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 103);
            return;
        }
        Intent svc = new Intent(activity, OverlayService.class);
        svc.setAction(OverlayService.notifActive ? OverlayService.ACTION_STOP_NOTIF : OverlayService.ACTION_START_NOTIF);
        if (Build.VERSION.SDK_INT >= 26) activity.startForegroundService(svc);
        else activity.startService(svc);
        Toast.makeText(activity, OverlayService.notifActive ? "Notification monitor stopped" : "Notification monitor active", Toast.LENGTH_SHORT).show();
    }

    private void doExport(String fmt) {
        try {
            File f = HardwareCollector.exportReport(activity, fmt);
            Uri uri = ReportContentProvider.getUriForFile(f);
            String mime = "pdf".equals(fmt) ? "application/pdf" : ("json".equals(fmt) ? "application/json" : "text/plain");
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(mime);
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_SUBJECT, "SpecLab Hardware Report (" + fmt.toUpperCase() + ")");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(Intent.createChooser(share, "Share SpecLab Report"));
        } catch (Exception e) {
            Toast.makeText(activity, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
