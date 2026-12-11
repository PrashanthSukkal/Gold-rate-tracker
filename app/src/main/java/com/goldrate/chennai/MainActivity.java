package com.goldrate.chennai;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/** Full view: today / yesterday / 1 week / 1 month table, 1W–1Y graph, and the price alert. */
public class MainActivity extends Activity {
    private static final int[] RANGE_DAYS = {7, 30, 90, 365};
    private static final String[] RANGE_NAMES = {"1W", "1M", "3M", "1Y"};
    private static final String[] ROW_NAMES = {"22K / 1 g", "24K / 1 g", "22K / 10 g", "24K / 10 g"};
    private static final int[][] ROW_SPEC = {{1, 1}, {0, 1}, {1, 10}, {0, 10}};   // {index, multiplier}

    private final TextView[][] cells = new TextView[4][4];
    private final TextView[] colDates = new TextView[4];
    private final Button[] rangeBtns = new Button[4];
    private TextView summary, status, alertNote;
    private EditText target;
    private ChartView chart;
    private int rangeDays = 30;
    private float dp;

    private LinearLayout box;
    private boolean built;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        try {
            build();
            built = true;
        } catch (Throwable t) {           // show the problem instead of closing
            showFatal(App.trace(t));
            return;
        }
        java.io.File crash = App.crashFile(this);
        if (crash.exists()) {
            try {
                showError("Last crash report:\n" + new String(java.nio.file.Files.readAllBytes(crash.toPath()),
                        java.nio.charset.StandardCharsets.UTF_8));
            } catch (Throwable ignored) {
            }
            //noinspection ResultOfMethodCallIgnored
            crash.delete();
        }
    }

    private void showFatal(String trace) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Render.BG);
        TextView t = new TextView(this);
        t.setTextColor(Render.FG);
        t.setTextIsSelectable(true);
        t.setPadding(px(16), px(16), px(16), px(16));
        t.setText("GoldHawk could not start. Please send a screenshot of this to Prashanth.\n\n" + trace);
        sv.addView(t);
        setContentView(sv);
    }

    private void showError(String trace) {
        TextView t = label("Something went wrong (screenshot this and send it):\n" + trace, 0xFFFF8A8A, 10, false);
        t.setTextIsSelectable(true);
        t.setPadding(0, px(8), 0, px(8));
        box.addView(t, 1);
    }

    private void safeRender() {
        try {
            render();
        } catch (Throwable t) {
            showError(App.trace(t));
        }
    }

    private void build() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Render.BG);
        sv.setFillViewport(true);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = px(16);
        box.setPadding(pad, pad, pad, pad);
        sv.addView(box);
        setContentView(sv);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView title = label("GoldHawk", Render.GOLD, 24, true);
        title.setLetterSpacing(0.04f);
        brand.addView(title);
        brand.addView(label("by Prashanth Sukkal \u00b7 Chennai gold rates", Render.MUTED, 12, false));
        box.addView(brand);

        // ---- table: Today / Yesterday / 1 week ago / 1 month ago
        String[] heads = {"Today", "Yesterday", "1 week ago", "1 month ago"};
        LinearLayout head = row();
        head.addView(cell("", Render.MUTED, 11, false, 1.15f));
        for (String h : heads) head.addView(cell(h, Render.MUTED, 11, false, 1f));
        head.setPadding(0, px(12), 0, 0);
        box.addView(head);
        LinearLayout dates = row();
        dates.addView(cell("", Render.MUTED, 10, false, 1.15f));
        for (int i = 0; i < 4; i++) {
            colDates[i] = cell("", 0xFF6B7178, 10, false, 1f);
            dates.addView(colDates[i]);
        }
        box.addView(dates);
        for (int r = 0; r < 4; r++) {
            LinearLayout rr = row();
            rr.setPadding(0, px(5), 0, 0);
            rr.addView(cell(ROW_NAMES[r], Render.MUTED, 12, false, 1.15f));
            for (int k = 0; k < 4; k++) {
                cells[r][k] = cell("\u2026", Render.FG, 12, k == 0, 1f);
                rr.addView(cells[r][k]);
            }
            box.addView(rr);
        }

        // ---- range buttons + summary
        LinearLayout ranges = row();
        ranges.setPadding(0, px(16), 0, 0);
        for (int i = 0; i < 4; i++) {
            final int days = RANGE_DAYS[i];
            Button btn = new Button(this);
            btn.setText(RANGE_NAMES[i]);
            btn.setAllCaps(false);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            btn.setMinWidth(0);
            btn.setMinimumWidth(0);
            btn.setPadding(px(14), 0, px(14), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, px(38));
            lp.setMarginEnd(px(8));
            btn.setLayoutParams(lp);
            btn.setOnClickListener(v -> {
                rangeDays = days;
                render();
            });
            rangeBtns[i] = btn;
            ranges.addView(btn);
        }
        box.addView(ranges);
        summary = label("", Render.MUTED, 12, false);
        summary.setPadding(0, px(8), 0, 0);
        box.addView(summary);

        chart = new ChartView(this);
        chart.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(270)));
        chart.setPadding(0, px(8), 0, 0);
        box.addView(chart);

        status = label("", Render.MUTED, 11, false);
        status.setPadding(0, px(8), 0, 0);
        box.addView(status);

        Button refresh = new Button(this);
        refresh.setText("Refresh now");
        refresh.setAllCaps(false);
        refresh.setOnClickListener(v -> refresh());
        box.addView(refresh);

        // ---- alert
        TextView at = label("Price alert: notify when 22K / 1 g falls to or below", Render.GOLD, 13, true);
        at.setPadding(0, px(18), 0, px(4));
        box.addView(at);
        target = new EditText(this);
        target.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        target.setHint("e.g. 11500");
        target.setTextColor(Render.FG);
        target.setHintTextColor(0xFF6B7178);
        box.addView(target);
        LinearLayout ab = row();
        Button set = new Button(this);
        set.setText("Set alert");
        set.setAllCaps(false);
        set.setOnClickListener(v -> setAlert());
        Button clear = new Button(this);
        clear.setText("Clear alert");
        clear.setAllCaps(false);
        clear.setOnClickListener(v -> {
            Data.clearAlert(this);
            target.setText("");
            render();
            GoldWidget.updateAll(this);
        });
        ab.addView(set);
        ab.addView(clear);
        box.addView(ab);
        alertNote = label("", Render.MUTED, 12, false);
        box.addView(alertNote);

        TextView foot = label("Add the home-screen widget: long-press the home screen \u2192 Widgets \u2192 "
                + "Gold Rate Chennai. It refreshes about every 30 minutes, and alerts work with the app closed.\n"
                + "Today's rate: goodreturns.in. History: livechennai.com.", 0xFF6B7178, 11, false);
        foot.setPadding(0, px(18), 0, 0);
        box.addView(foot);

        float t = Data.alertTarget(this);
        if (t > 0) target.setText(String.valueOf(Math.round(t)));

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        try {
            RefreshJob.schedule(this);
        } catch (Throwable ex) {
            showError(App.trace(ex));
        }
        safeRender();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (built) refresh();
    }

    private void refresh() {
        status.setText("Updating\u2026");
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            String err = null;
            try {
                Data.refresh(app);
                Data.checkAlert(app);
                GoldWidget.updateAll(app);
            } catch (Throwable t) {
                err = App.trace(t);
            }
            final String e = err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                safeRender();
                if (e != null) showError(e);
            });
        }).start();
    }

    private void setAlert() {
        float v;
        try {
            v = Float.parseFloat(target.getText().toString().trim());
        } catch (NumberFormatException e) {
            v = 0;
        }
        if (v <= 0) {
            Toast.makeText(this, "Enter a valid price", Toast.LENGTH_SHORT).show();
            return;
        }
        Data.setAlert(this, v);
        Data.checkAlert(this);
        render();
        GoldWidget.updateAll(this);
        Toast.makeText(this, "Alert set", Toast.LENGTH_SHORT).show();
    }

    private void render() {
        TreeMap<String, int[]> h = Data.load(this);
        status.setText(Data.prefs(this).getString("status", "Loading\u2026"));

        float t = Data.alertTarget(this);
        if (t <= 0) alertNote.setText("No alert set.");
        else if (Data.alertFired(this))
            alertNote.setText("Triggered: price reached " + Render.inr(Math.round(t)) + ". Set a new alert to re-arm.");
        else alertNote.setText("Armed: alert when 22K / 1 g \u2264 " + Render.inr(Math.round(t)) + ".");

        for (int i = 0; i < 4; i++) {
            boolean on = RANGE_DAYS[i] == rangeDays;
            rangeBtns[i].setBackgroundColor(on ? Render.LINE : 0xFF22272E);
            rangeBtns[i].setTextColor(on ? 0xFF0B0B0B : Render.FG);
        }
        if (h.isEmpty()) return;

        Map.Entry<String, int[]> today = h.lastEntry();
        @SuppressWarnings("unchecked")
        Map.Entry<String, int[]>[] cols = new Map.Entry[]{
                today, h.lowerEntry(today.getKey()), Data.ago(h, 7), Data.ago(h, 30)};
        DateTimeFormatter df = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
        for (int k = 0; k < 4; k++) {
            Map.Entry<String, int[]> e = cols[k];
            colDates[k].setText(e == null || k == 0 ? "" : LocalDate.parse(e.getKey()).format(df));
            for (int r = 0; r < 4; r++) {
                TextView tv = cells[r][k];
                if (e == null) {
                    tv.setText("\u2013");
                    continue;
                }
                int idx = ROW_SPEC[r][0], mult = ROW_SPEC[r][1];
                tv.setText(Render.inr((long) e.getValue()[idx] * mult));
                // past value is green if today is higher than it, red if lower
                tv.setTextColor(k == 0 ? Render.FG
                        : Render.changeColor(today.getValue()[idx] - e.getValue()[idx]));
            }
        }

        SortedMap<String, int[]> s = h.tailMap(LocalDate.now().minusDays(rangeDays).toString());
        int n = s.size();
        String[] d = new String[n];
        int[] a24 = new int[n], a22 = new int[n];
        int i = 0;
        for (Map.Entry<String, int[]> e : s.entrySet()) {
            d[i] = e.getKey();
            a24[i] = e.getValue()[0];
            a22[i] = e.getValue()[1];
            i++;
        }
        chart.setData(d, a24, a22, rangeDays > 90);
        if (n >= 2) {
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int v : a22) {
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
            }
            long chg = a22[n - 1] - a22[0];
            summary.setText("22K  Low " + Render.inr(lo) + "  \u00b7  High " + Render.inr(hi)
                    + "  \u00b7  " + Render.arrow(chg) + " " + Render.inr(Math.abs(chg)));
            summary.setTextColor(Render.changeColor(chg));
        } else {
            summary.setText("");
        }
    }

    // ---- small view helpers
    private int px(int v) {
        return Math.round(v * dp);
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private TextView label(String s, int color, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView cell(String s, int color, int sp, boolean bold, float weight) {
        TextView t = label(s, color, sp, bold);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight));
        t.setSingleLine(true);
        return t;
    }
}
