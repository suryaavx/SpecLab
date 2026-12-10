package com.speclab.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.speclab.app.kt.SmartToolsKt;

public class HealthSummaryReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID = "devicelens_health_summary";

    @Override
    public void onReceive(Context context, Intent intent) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "SpecLab Health Summary", NotificationManager.IMPORTANCE_DEFAULT));
        }
        kotlin.Triple<Integer, String, String> health = SmartToolsKt.computeHealthScore(context);
        String msg = "Score: " + health.getFirst() + "/100 (" + health.getSecond() + ") • Battery " +
                HardwareCollector.getBatteryLevel(context) + "% • Temp " +
                UiKit.formatTemp(context, HardwareCollector.getCpuTempCelsius(context));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(context, CHANNEL_ID) : new Notification.Builder(context);
        nm.notify(808, b.setContentTitle("SpecLab Health Summary")
                .setContentText(msg)
                .setSmallIcon(R.mipmap.ic_launcher)
                .build());
    }
}
