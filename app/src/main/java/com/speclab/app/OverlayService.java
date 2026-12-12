package com.speclab.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

public class OverlayService extends Service {
    public static final String ACTION_START_OVERLAY = "com.devicelens.START_OVERLAY";
    public static final String ACTION_STOP_OVERLAY = "com.devicelens.STOP_OVERLAY";
    public static final String ACTION_START_NOTIF = "com.devicelens.START_NOTIF";
    public static final String ACTION_STOP_NOTIF = "com.devicelens.STOP_NOTIF";

    private static final String CHANNEL_ID = "devicelens_monitor";
    private static final int NOTIF_ID = 707;

    public static boolean overlayActive = false;
    public static boolean notifActive = false;

    private WindowManager wm;
    private TextView overlayView;
    private WindowManager.LayoutParams overlayParams;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int frameCount = 0;
    private int currentFps = 60;
    private long lastFpsNs = 0;

    private final Choreographer.FrameCallback fpsCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (!overlayActive) return;
            if (lastFpsNs == 0) lastFpsNs = frameTimeNanos;
            frameCount++;
            long diff = frameTimeNanos - lastFpsNs;
            if (diff >= 1_000_000_000L) {
                currentFps = (int) (frameCount * 1_000_000_000L / diff);
                frameCount = 0;
                lastFpsNs = frameTimeNanos;
            }
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    private final Runnable updater = new Runnable() {
        @Override
        public void run() {
            if (!overlayActive && !notifActive) {
                stopSelf();
                return;
            }
            long cpuMhz = HardwareCollector.getAvgCpuMHz();
            int ramPct = HardwareCollector.getRamUsedPercent(OverlayService.this);
            int bat = HardwareCollector.getBatteryLevel(OverlayService.this);
            String temp = UiKit.formatTemp(OverlayService.this, HardwareCollector.getCpuTempCelsius(OverlayService.this));

            String pill = "SpecLab  |  " + currentFps + " FPS  |  " + (cpuMhz > 0 ? cpuMhz + "MHz" : "CPU") + "  |  " + temp;
            
            int alarmPct = UiKit.prefs(OverlayService.this).getInt("charge_alarm_pct", 0);
            if (alarmPct > 0 && bat >= alarmPct) {
                pill = "⚡ BATTERY " + bat + "% (TARGET " + alarmPct + "% REACHED)";
            }
            if (overlayActive && overlayView != null) {
                overlayView.setText(pill);
            }
            if (notifActive || overlayActive) {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (nm != null) {
                    nm.notify(NOTIF_ID, buildNotification("CPU: " + (cpuMhz > 0 ? cpuMhz + " MHz" : "Active") +
                            " • RAM: " + ramPct + "% • BAT: " + bat + "% • " + temp));
                }
            }
            handler.postDelayed(this, UiKit.refreshMs(OverlayService.this));
        }
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        ensureChannel();
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_START_OVERLAY.equals(action)) {
            if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)) {
                overlayActive = true;
                showOverlay();
                Choreographer.getInstance().postFrameCallback(fpsCallback);
            }
        } else if (ACTION_STOP_OVERLAY.equals(action)) {
            overlayActive = false;
            removeOverlay();
        } else if (ACTION_START_NOTIF.equals(action)) {
            notifActive = true;
        } else if (ACTION_STOP_NOTIF.equals(action)) {
            notifActive = false;
        }

        if (overlayActive || notifActive) {
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    startForeground(NOTIF_ID, buildNotification("SpecLab live hardware monitor active"),
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
                } else {
                    startForeground(NOTIF_ID, buildNotification("SpecLab live hardware monitor active"));
                }
            } catch (Throwable ignored) {}
            handler.removeCallbacks(updater);
            handler.post(updater);
        } else {
            stopForeground(true);
            stopSelf();
        }
        return START_STICKY;
    }

    private void showOverlay() {
        if (overlayView != null) return;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        overlayView = new TextView(this);
        overlayView.setText("SpecLab LIVE");
        overlayView.setTextColor(UiKit.accentPrimary(this));
        overlayView.setTextSize(11f);
        overlayView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        overlayView.setPadding(22, 12, 22, 12);
        overlayView.setBackground(UiKit.roundedRect(Color.argb(225, 10, 14, 26), UiKit.accentPrimary(this), 16, 1, this));

        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        overlayParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        overlayParams.gravity = Gravity.TOP | Gravity.START;
        overlayParams.x = 24;
        overlayParams.y = 140;

        overlayView.setOnTouchListener(new View.OnTouchListener() {
            int initX, initY;
            float touchX, touchY;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    initX = overlayParams.x; initY = overlayParams.y;
                    touchX = e.getRawX(); touchY = e.getRawY();
                    return true;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    overlayParams.x = initX + (int) (e.getRawX() - touchX);
                    overlayParams.y = initY + (int) (e.getRawY() - touchY);
                    wm.updateViewLayout(overlayView, overlayParams);
                    return true;
                }
                return false;
            }
        });
        wm.addView(overlayView, overlayParams);
    }

    private void removeOverlay() {
        if (overlayView != null && wm != null) {
            try { wm.removeView(overlayView); } catch (Exception ignored) {}
            overlayView = null;
        }
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "SpecLab Live Monitor", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(String text) {
        Intent i = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        return b.setContentTitle("SpecLab Hardware Monitor")
                .setContentText(text)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(updater);
        removeOverlay();
        overlayActive = false;
        notifActive = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
