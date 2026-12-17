package com.monad.dualcityclock;

import android.app.PendingIntent;
import android.app.AlarmManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public class DualClockWidgetProvider extends AppWidgetProvider {
    private static final String REFRESH_DATE = "com.monad.dualcityclock.REFRESH_DATE";
    private static final ZoneId TEHRAN = ZoneId.of("Asia/Tehran");

    private static PendingIntent dateAlarm(Context context) {
        Intent intent = new Intent(context, DualClockWidgetProvider.class).setAction(REFRESH_DATE);
        return PendingIntent.getBroadcast(context, 31, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void scheduleDateRefresh(Context context) {
        AlarmManager alarm = context.getSystemService(AlarmManager.class);
        if (alarm == null) return;
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, DualClockWidgetProvider.class));
        boolean tehranSelected = CityDate.isTehran(CityCatalog.CITIES[CityCatalog.firstIndex(context)].zone)
            || CityDate.isTehran(CityCatalog.CITIES[CityCatalog.secondIndex(context)].zone);
        if (ids.length == 0 || !tehranSelected) {
            alarm.cancel(dateAlarm(context));
            return;
        }
        long midnight = ZonedDateTime.now(TEHRAN).toLocalDate().plusDays(1)
            .atStartOfDay(TEHRAN).toInstant().toEpochMilli();
        // Non-wakeup alarm: no exact-alarm permission or background service.
        alarm.setAndAllowWhileIdle(AlarmManager.RTC, midnight, dateAlarm(context));
    }

    @Override
    public void onDisabled(Context context) {
        AlarmManager alarm = context.getSystemService(AlarmManager.class);
        if (alarm != null) alarm.cancel(dateAlarm(context));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (REFRESH_DATE.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
            || Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
            || Intent.ACTION_BOOT_COMPLETED.equals(action)) updateAll(context);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] widgetIds) {
        for (int id : widgetIds) updateOne(context, manager, id);
        scheduleDateRefresh(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
            int widgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, manager, widgetId, newOptions);
        updateOne(context, manager, widgetId);
    }

    static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        ComponentName provider = new ComponentName(context, DualClockWidgetProvider.class);
        for (int id : manager.getAppWidgetIds(provider)) updateOne(context, manager, id);
        scheduleDateRefresh(context);
    }

    private static void setDateFormat(RemoteViews views, int viewId, String zone, long now) {
        String format = CityDate.clockFormat(zone, now);
        views.setCharSequence(viewId, "setFormat12Hour", format);
        views.setCharSequence(viewId, "setFormat24Hour", format);
    }

    private static void updateOne(Context context, AppWidgetManager manager, int widgetId) {
        CityCatalog.City first = CityCatalog.CITIES[CityCatalog.firstIndex(context)];
        CityCatalog.City second = CityCatalog.CITIES[CityCatalog.secondIndex(context)];
        boolean stacked = ClockSettings.stacked(context);
        int layout = stacked ? R.layout.widget_dual_clock : R.layout.widget_dual_clock_horizontal;
        RemoteViews views = new RemoteViews(context.getPackageName(), layout);
        views.setTextViewText(R.id.city_left, first.label);
        views.setTextViewText(R.id.city_right, second.label);
        views.setString(R.id.clock_left, "setTimeZone", first.zone);
        views.setString(R.id.clock_right, "setTimeZone", second.zone);
        views.setString(R.id.date_left, "setTimeZone", first.zone);
        views.setString(R.id.date_right, "setTimeZone", second.zone);
        long now = System.currentTimeMillis();
        setDateFormat(views, R.id.date_left, first.zone, now);
        setDateFormat(views, R.id.date_right, second.zone, now);

        Bundle options = manager.getAppWidgetOptions(widgetId);
        float widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
        float heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180);
        if (widthDp < 100) widthDp = 250;
        if (heightDp < 70) heightDp = 180;
        float clockWidth = stacked ? widthDp - 28f : (widthDp - 38f) / 2f;
        float dateHeight = 28f * context.getResources().getDisplayMetrics().scaledDensity / context.getResources().getDisplayMetrics().density;
        float clockHeight = (stacked ? (heightDp - 31f) / 2f - 19f : heightDp - 40f) - dateHeight;
        float displaySize = ClockSettings.fittedSp(context, ClockSettings.fontSize(context),
            Math.max(clockWidth, 40f), Math.max(clockHeight, 30f));
        views.setTextViewTextSize(R.id.clock_left, TypedValue.COMPLEX_UNIT_SP, displaySize);
        views.setTextViewTextSize(R.id.clock_right, TypedValue.COMPLEX_UNIT_SP, displaySize);

        Intent intent = new Intent(context, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent settings = PendingIntent.getActivity(context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, settings);
        manager.updateAppWidget(widgetId, views);
    }
}
