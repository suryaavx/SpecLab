package com.speclab.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.RemoteViews;

public class DeviceLensWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "com.speclab.app.WIDGET_TELEMETRY_REFRESH";

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_REFRESH.equals(intent.getAction())) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, DeviceLensWidgetProvider.class));
            onUpdate(context, mgr, ids);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        int ramPct = HardwareCollector.getRamUsedPercent(context);
        int batLvl = HardwareCollector.getBatteryLevel(context);
        String temp = UiKit.formatTemp(context, HardwareCollector.getCpuTempCelsius(context));
        long cpuMhz = HardwareCollector.getAvgCpuMHz();
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(context, 100, openIntent, flags);

        Intent refreshIntent = new Intent(context, DeviceLensWidgetProvider.class);
        refreshIntent.setAction(ACTION_REFRESH);
        PendingIntent refreshPi = PendingIntent.getBroadcast(context, 101, refreshIntent, flags);

        String modelTitle = "SPECLAB • " + Build.MODEL;

        for (int widgetId : appWidgetIds) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_devicelens);
            views.setTextViewText(R.id.widget_title, modelTitle);
            views.setTextViewText(R.id.widget_temp_pill, temp);
            views.setTextViewText(R.id.widget_cpu, "CPU Avg: " + (cpuMhz > 0 ? cpuMhz + " MHz" : "Active") + "  •  " + Runtime.getRuntime().availableProcessors() + " Cores");
            views.setTextViewText(R.id.widget_ram_label, "RAM " + ramPct + "%");
            views.setProgressBar(R.id.widget_ram_bar, 100, ramPct, false);
            views.setTextViewText(R.id.widget_bat_label, "BAT " + batLvl + "%");
            views.setProgressBar(R.id.widget_bat_bar, 100, batLvl, false);
            views.setTextViewText(R.id.widget_stats, "Android " + Build.VERSION.RELEASE + " • Tap card to open • ↻ to refresh");
            views.setOnClickPendingIntent(R.id.widget_root, openPi);
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshPi);
            appWidgetManager.updateAppWidget(widgetId, views);
        }
    }
}
