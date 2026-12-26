package com.speclab.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.RemoteViews;
import com.speclab.app.kt.LinuxTerminalActivity;

public class SpecLabDockWidgetProvider extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);

        Intent termIntent = new Intent(context, LinuxTerminalActivity.class);
        termIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent termPi = PendingIntent.getActivity(context, 301, termIntent, flags);

        Intent benchIntent = new Intent(context, MainActivity.class);
        benchIntent.putExtra("open_tab", "1");
        PendingIntent benchPi = PendingIntent.getActivity(context, 302, benchIntent, flags);

        Intent dispIntent = new Intent(context, DisplayTestActivity.class);
        dispIntent.putExtra(DisplayTestActivity.EXTRA_MODE, "pixels");
        dispIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent dispPi = PendingIntent.getActivity(context, 303, dispIntent, flags);

        Intent toolsIntent = new Intent(context, MainActivity.class);
        toolsIntent.putExtra("open_tab", "2");
        PendingIntent toolsPi = PendingIntent.getActivity(context, 304, toolsIntent, flags);

        for (int widgetId : appWidgetIds) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_quick_dock);
            views.setOnClickPendingIntent(R.id.dock_btn_terminal, termPi);
            views.setOnClickPendingIntent(R.id.dock_btn_bench, benchPi);
            views.setOnClickPendingIntent(R.id.dock_btn_display, dispPi);
            views.setOnClickPendingIntent(R.id.dock_btn_tools, toolsPi);
            appWidgetManager.updateAppWidget(widgetId, views);
        }
    }
}
