package com.goldrate.chennai;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/** Home-screen tile: 22K / 1 g, change vs yesterday, 30-day graph behind it. Tap opens the app. */
public class GoldWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        updateAll(c);
        RefreshJob.schedule(c);
        RefreshJob.runNow(c);
    }

    static void updateAll(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(c, GoldWidget.class));
        if (ids == null || ids.length == 0) return;

        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget);
        TreeMap<String, int[]> h = Data.load(c);
        float target = Data.alertTarget(c);
        boolean fired = target > 0 && Data.alertFired(c);

        if (!h.isEmpty()) {
            Map.Entry<String, int[]> today = h.lastEntry();
            Map.Entry<String, int[]> yest = h.lowerEntry(today.getKey());
            rv.setTextViewText(R.id.price, Render.inr(today.getValue()[1]));
            if (fired) {
                rv.setTextViewText(R.id.sub, "ALERT: at/below " + Render.inr(Math.round(target)));
                rv.setTextColor(R.id.sub, Render.FG);
            } else if (yest != null) {
                long d = today.getValue()[1] - yest.getValue()[1];
                rv.setTextViewText(R.id.sub, Render.arrow(d) + " " + Render.inr(Math.abs(d))
                        + "  \u00b7  Yest " + Render.inr(yest.getValue()[1]));
                rv.setTextColor(R.id.sub, Render.changeColor(d));
            }
            int[] v = h.tailMap(LocalDate.now().minusDays(30).toString()).values().stream()
                    .mapToInt(a -> a[1]).toArray();
            rv.setImageViewBitmap(R.id.chart, Render.sparkline(v, 480, 160));
        }
        rv.setInt(R.id.root, "setBackgroundResource", fired ? R.drawable.bg_alert : R.drawable.bg_widget);
        rv.setTextViewText(R.id.label, "GOLDHAWK \u00b7 22K \u00b7 1 g");

        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        rv.setOnClickPendingIntent(R.id.root, open);
        mgr.updateAppWidget(ids, rv);
    }
}
