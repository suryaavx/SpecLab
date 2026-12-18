package com.speclab.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.widget.RemoteViews;

public class SpecLabBatteryWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "com.speclab.app.WIDGET_BATTERY_REFRESH";

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_REFRESH.equals(intent.getAction())) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, SpecLabBatteryWidgetProvider.class));
            onUpdate(context, mgr, ids);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        Intent batIntent = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int lvl = HardwareCollector.getBatteryLevel(context);
        int mv = batIntent != null ? batIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) : 0;
        int tempTenths = batIntent != null ? batIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) : 0;
        int status = batIntent != null ? batIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1) : -1;
        int health = batIntent != null ? batIntent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) : -1;

        String tempStr = tempTenths > 0
                ? UiKit.formatTemp(context, tempTenths / 10f)
                : UiKit.formatTemp(context, HardwareCollector.getCpuTempCelsius(context));
        String statusStr = (status == BatteryManager.BATTERY_STATUS_CHARGING) ? "Charging"
                : (status == BatteryManager.BATTERY_STATUS_FULL) ? "Full" : "Discharging";
        String healthStr = (health == BatteryManager.BATTERY_HEALTH_GOOD) ? "Good"
                : (health == BatteryManager.BATTERY_HEALTH_OVERHEAT) ? "Warm" : "OK";

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.putExtra("open_tab", "battery");
        PendingIntent openPi = PendingIntent.getActivity(context, 200, openIntent, flags);

        Intent refreshIntent = new Intent(context, SpecLabBatteryWidgetProvider.class);
        refreshIntent.setAction(ACTION_REFRESH);
        PendingIntent refreshPi = PendingIntent.getBroadcast(context, 201, refreshIntent, flags);

        for (int widgetId : appWidgetIds) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_battery_pill);
            views.setTextViewText(R.id.bat_widget_pct, lvl + "%  •  " + tempStr);
            views.setTextViewText(R.id.bat_widget_sub, statusStr + (mv > 0 ? "  •  " + mv + " mV" : "") + "  •  " + healthStr);
            views.setOnClickPendingIntent(R.id.bat_widget_root, openPi);
            views.setOnClickPendingIntent(R.id.bat_widget_refresh, refreshPi);
            appWidgetManager.updateAppWidget(widgetId, views);
        }
    }
}
