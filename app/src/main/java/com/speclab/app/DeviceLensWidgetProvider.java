package com.speclab.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public class DeviceLensWidgetProvider extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        int ramPct = HardwareCollector.getRamUsedPercent(context);
        int batLvl = HardwareCollector.getBatteryLevel(context);
        String temp = UiKit.formatTemp(context, HardwareCollector.getCpuTempCelsius(context));
        long cpuMhz = HardwareCollector.getAvgCpuMHz();

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        for (int widgetId : appWidgetIds) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_devicelens);
            views.setTextViewText(R.id.widget_stats, "RAM: " + ramPct + "%  |  BAT: " + batLvl + "%  |  " + temp);
            views.setTextViewText(R.id.widget_cpu, "CPU Avg: " + (cpuMhz > 0 ? cpuMhz + " MHz" : "Active"));
            views.setOnClickPendingIntent(R.id.widget_root, pi);
            appWidgetManager.updateAppWidget(widgetId, views);
        }
    }
}
