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
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.speclab.app.kt.DeveloperExtrasKt;
import com.speclab.app.kt.PerformanceV4Kt;
import com.speclab.app.kt.PrivacySecurityV4Kt;
import com.speclab.app.kt.SmartToolsKt;
import com.speclab.app.kt.NfcToolsKt;
import com.speclab.app.kt.SpeedTestKt;
import com.speclab.app.kt.UtilitiesV4Kt;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;

public class ToolsController {
    private final Activity activity;
    private int subTab = 0; // 0=Smart, 1=Performance, 2=Privacy, 3=Utilities, 4=Dev
    private final String[] subLabels = {"Smart", "Speed Test", "NFC Tools", "Performance", "Privacy", "Utilities", "Dev & Export"};

    public ToolsController(Activity activity) {
        this.activity = activity;
    }

    public View buildView() {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);

        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(activity);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(0, 0, 0, UiKit.dp(activity, 12));
        hsv.addView(strip);

        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);

        Runnable render = new Runnable() {
            @Override
            public void run() {
                strip.removeAllViews();
                int accent = UiKit.accentPrimary(activity);
                for (int i = 0; i < subLabels.length; i++) {
                    final int idx = i;
                    TextView chip = new TextView(activity);
                    chip.setText(subLabels[i]);
                    boolean sel = (i == subTab);
                    chip.setTextColor(sel ? (UiKit.isLight(activity) ? Color.WHITE : Color.parseColor("#080C16")) : UiKit.textSecondary(activity));
                    chip.setTypeface(Typeface.DEFAULT_BOLD);
                    chip.setTextSize(12f);
                    chip.setPadding(UiKit.dp(activity, 14), UiKit.dp(activity, 7), UiKit.dp(activity, 14), UiKit.dp(activity, 7));
                    chip.setBackground(UiKit.roundedRect(sel ? accent : UiKit.cardColor(activity),
                            sel ? accent : UiKit.borderColor(activity), 20, 1, activity));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = UiKit.dp(activity, 8);
                    chip.setLayoutParams(lp);
                    chip.setOnClickListener(v -> {
                        subTab = idx;
                        run();
                    });
                    strip.addView(chip);
                }

                body.removeAllViews();
                if (subTab == 0) {
                    SmartToolsKt.appendSmartTools(activity, body);
                } else if (subTab == 1) {
                    body.addView(SpeedTestKt.buildSpeedTestView(activity));
                } else if (subTab == 2) {
                    body.addView(NfcToolsKt.buildNfcToolsView(activity));
                } else if (subTab == 3) {
                    body.addView(PerformanceV4Kt.buildPerformanceView(activity));
                } else if (subTab == 4) {
                    body.addView(PrivacySecurityV4Kt.buildPrivacyView(activity));
                } else if (subTab == 5) {
                    body.addView(UtilitiesV4Kt.buildUtilitiesView(activity));
                } else {
                    appendOverlayExportAndDev(body);
                }
            }
        };

        root.addView(hsv);
        root.addView(body);
        render.run();
        return root;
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
