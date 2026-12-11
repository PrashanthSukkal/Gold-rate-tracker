package com.goldrate.chennai;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fetches and stores Chennai gold rates.
 * Today: goodreturns.in (same as their site). Past days: LiveChennai monthly history.
 * History is kept in SharedPreferences as {"YYYY-MM-DD": [g24, g22]} per gram.
 */
final class Data {
    static final String PAGE = "https://www.goodreturns.in/gold-rates/chennai.html";
    static final String HIST_URL = "https://www.livechennai.com/get_goldrate_history.asp?monthno=%d&yearno=%d";
    static final int HISTORY_MONTHS = 13;
    private static final String CHANNEL = "alerts";
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private static final Pattern RATE = Pattern.compile(
            "stands at\\s*<strong>\\s*(?:&#x20b9;|\u20b9)\\s*([\\d,]+)\\s*</strong>\\s*per gram for 24 karat"
                    + "[\\s\\S]{0,200}?<strong>\\s*(?:&#x20b9;|\u20b9)\\s*([\\d,]+)\\s*</strong>\\s*per gram for 22 karat",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern HIST_ROW = Pattern.compile(
            "(\\d{2})/([A-Za-z]+)/(\\d{4}) \\| ([\\d.,]+) \\| ([\\d.,]+)");

    private Data() {}

    static final class Day {
        String date;
        int g24, g22;
    }

    // ------------------------------------------------------------------ storage
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("gold", Context.MODE_PRIVATE);
    }

    static synchronized TreeMap<String, int[]> load(Context c) {
        TreeMap<String, int[]> m = new TreeMap<>();
        try {
            JSONObject o = new JSONObject(prefs(c).getString("hist", "{}"));
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONArray a = o.getJSONArray(k);
                m.put(k, new int[]{a.getInt(0), a.getInt(1)});
            }
        } catch (JSONException ignored) {
        }
        return m;
    }

    static synchronized void save(Context c, TreeMap<String, int[]> m) {
        JSONObject o = new JSONObject();
        try {
            for (Map.Entry<String, int[]> e : m.entrySet()) {
                JSONArray a = new JSONArray();
                a.put(e.getValue()[0]);
                a.put(e.getValue()[1]);
                o.put(e.getKey(), a);
            }
        } catch (JSONException ignored) {
        }
        prefs(c).edit().putString("hist", o.toString()).apply();
    }

    /** Latest saved rate on or before {@code days} days ago. */
    static Map.Entry<String, int[]> ago(TreeMap<String, int[]> h, int days) {
        return h.floorEntry(LocalDate.now().minusDays(days).toString());
    }

    // ------------------------------------------------------------------ network
    private static String get(String url, boolean xhr) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(20000);
        h.setReadTimeout(20000);
        h.setRequestProperty("User-Agent", "Mozilla/5.0");
        if (xhr) {
            h.setRequestProperty("X-Requested-With", "XMLHttpRequest");
            h.setRequestProperty("X-OIGT-Header", "GITPL");
        }
        try {
            int code = h.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            try (InputStream in = h.getInputStream(); ByteArrayOutputStream b = new ByteArrayOutputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                return new String(b.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            h.disconnect();
        }
    }

    private static int num(String s) {
        return Integer.parseInt(s.replaceAll("[^0-9]", ""));
    }

    static Day fetchToday() throws Exception {
        Day d = new Day();
        try {
            JSONObject j = new JSONObject(get(PAGE + "?gr_db_dynamic_content=metal_past_price&date="
                    + LocalDate.now(), true));
            d.date = LocalDate.parse(j.getString("current_date").trim(), LONG_DATE).toString();
            d.g24 = num(j.getString("gold_price_24K"));
            d.g22 = num(j.getString("gold_price_22K"));
        } catch (Exception e) {
            Matcher m = RATE.matcher(get(PAGE, false));   // fallback: today's sentence on the page
            if (!m.find()) throw e;
            d.date = LocalDate.now().toString();
            d.g24 = num(m.group(1));
            d.g22 = num(m.group(2));
        }
        if (!(d.g22 > 1000 && d.g22 < d.g24)) throw new IOException("Unexpected values");
        return d;
    }

    private static int findIgnoreCase(String s, String what, int from) {
        for (int i = from, last = s.length() - what.length(); i <= last; i++) {
            if (s.regionMatches(true, i, what, 0, what.length())) return i;
        }
        return -1;
    }

    /**
     * Page text as "cell | cell | cell": drops script/style blocks, turns tags into
     * separators and trims empty pieces. A plain loop, because regexes over a
     * 500 KB page can overflow the stack on Android.
     */
    static String pageText(String s) {
        StringBuilder raw = new StringBuilder(s.length() / 2);
        int i = 0, n = s.length();
        while (i < n) {
            char ch = s.charAt(i);
            if (ch != '<') {
                raw.append(ch);
                i++;
                continue;
            }
            String close = s.regionMatches(true, i, "<script", 0, 7) ? "</script>"
                    : s.regionMatches(true, i, "<style", 0, 6) ? "</style>" : null;
            int end;
            if (close != null) {
                end = findIgnoreCase(s, close, i);
                end = end < 0 ? n : end + close.length();
            } else {
                end = s.indexOf('>', i);
                end = end < 0 ? n : end + 1;
            }
            raw.append('|');
            i = end;
        }
        StringBuilder out = new StringBuilder(raw.length());
        int start = 0;
        for (int k = 0; k <= raw.length(); k++) {
            if (k == raw.length() || raw.charAt(k) == '|') {
                String piece = raw.substring(start, k).trim();
                if (!piece.isEmpty()) {
                    if (out.length() > 0) out.append(" | ");
                    out.append(piece);
                }
                start = k + 1;
            }
        }
        return out.toString();
    }

    static TreeMap<String, int[]> fetchMonth(int year, int month) throws IOException {
        String t = pageText(get(String.format(Locale.US, HIST_URL, month, year), false));
        TreeMap<String, int[]> out = new TreeMap<>();
        Matcher m = HIST_ROW.matcher(t);
        while (m.find()) {
            try {
                LocalDate d = LocalDate.parse(m.group(1) + " " + m.group(2) + " " + m.group(3), LONG_DATE);
                int g24 = (int) Math.round(Double.parseDouble(m.group(4).replace(",", "")));
                int g22 = (int) Math.round(Double.parseDouble(m.group(5).replace(",", "")));
                if (g22 > 1000 && g22 < g24) out.put(d.toString(), new int[]{g24, g22});
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    /**
     * Fetch today's rate and any missing history. Finished months are fetched once;
     * the current month once per day. Returns true if today's rate was fetched.
     */
    static synchronized boolean refresh(Context c) {
        TreeMap<String, int[]> h = load(c);
        SharedPreferences p = prefs(c);
        String today = LocalDate.now().toString();
        boolean ok = false;
        try {
            Day d = fetchToday();
            h.put(d.date, new int[]{d.g24, d.g22});
            ok = true;
        } catch (Throwable ignored) {      // Throwable: also covers StackOverflowError etc.
        }

        Set<String> done = new HashSet<>(p.getStringSet("months_done", new HashSet<>()));
        boolean curDone = today.equals(p.getString("month_day", ""));
        YearMonth now = YearMonth.now();
        for (int i = 0; i < HISTORY_MONTHS; i++) {
            YearMonth ym = now.minusMonths(i);
            boolean cur = i == 0;
            if (cur ? curDone : done.contains(ym.toString())) continue;
            try {
                TreeMap<String, int[]> rows = fetchMonth(ym.getYear(), ym.getMonthValue());
                for (Map.Entry<String, int[]> e : rows.entrySet()) {
                    // keep Goodreturns' live value for today if we have it
                    if (!(ok && e.getKey().equals(today))) h.put(e.getKey(), e.getValue());
                }
                if (!rows.isEmpty()) {
                    if (cur) curDone = true;
                    else done.add(ym.toString());
                }
            } catch (Throwable ignored) {
            }
        }
        h.headMap(LocalDate.now().minusDays(HISTORY_MONTHS * 31L).toString()).clear();
        save(c, h);

        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH));
        p.edit()
                .putStringSet("months_done", done)
                .putString("month_day", curDone ? today : p.getString("month_day", ""))
                .putString("status", ok
                        ? "Today: Goodreturns \u00b7 History: LiveChennai \u00b7 " + time
                        : "Offline, showing last saved rate \u00b7 " + time)
                .apply();
        return ok;
    }

    // ------------------------------------------------------------------ alert
    static float alertTarget(Context c) {
        return prefs(c).getFloat("alert", 0f);
    }

    static boolean alertFired(Context c) {
        return prefs(c).getBoolean("alert_fired", false);
    }

    static void setAlert(Context c, float target) {
        prefs(c).edit().putFloat("alert", target).putBoolean("alert_fired", false).apply();
    }

    static void clearAlert(Context c) {
        prefs(c).edit().remove("alert").remove("alert_fired").apply();
    }

    /** Notify once when the latest 22K / 1 g price is at or below the target. */
    static void checkAlert(Context c) {
        float t = alertTarget(c);
        if (t <= 0 || alertFired(c)) return;
        TreeMap<String, int[]> h = load(c);
        if (h.isEmpty()) return;
        int g22 = h.lastEntry().getValue()[1];
        if (g22 > t) return;
        prefs(c).edit().putBoolean("alert_fired", true).apply();

        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Price alerts",
                NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Gold price alert")
                .setContentText("22K / 1 g is " + Render.inr(g22) + ", at or below your target "
                        + Render.inr(Math.round(t)))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        nm.notify(1, n);
    }
}
