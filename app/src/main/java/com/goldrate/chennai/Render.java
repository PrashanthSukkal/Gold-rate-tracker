package com.goldrate.chennai;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Shared colours, rupee formatting and the widget's background graph. */
final class Render {
    static final int BG = 0xFF15181D, FG = 0xFFF2F2F2, GOLD = 0xFFFFD700, MUTED = 0xFF9AA0A6;
    static final int LINE = 0xFF19C37D, AREA = 0xFF123326, GRID = 0xFF262B33;
    static final int UP = 0xFF19C37D, DOWN = 0xFFFF5C5C;

    private Render() {}

    /** Indian digit grouping: 117800 -> ₹1,17,800. */
    static String inr(long n) {
        boolean neg = n < 0;
        String s = Long.toString(Math.abs(n));
        if (s.length() > 3) {
            String head = s.substring(0, s.length() - 3), tail = s.substring(s.length() - 3);
            StringBuilder b = new StringBuilder();
            while (head.length() > 2) {
                b.insert(0, "," + head.substring(head.length() - 2));
                head = head.substring(0, head.length() - 2);
            }
            s = head + b + "," + tail;
        }
        return (neg ? "-" : "") + "\u20b9" + s;
    }

    static int changeColor(long diff) {
        return diff > 0 ? UP : diff < 0 ? DOWN : MUTED;
    }

    static String arrow(long diff) {
        return diff > 0 ? "\u25b2" : diff < 0 ? "\u25bc" : "\u25a0";
    }

    /** Filled line graph used behind the widget text. */
    static Bitmap sparkline(int[] v, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        if (v.length < 2) return bmp;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int x : v) {
            lo = Math.min(lo, x);
            hi = Math.max(hi, x);
        }
        float pad = Math.max((hi - lo) * 0.12f, 50f);
        float min = lo - pad, max = hi + pad;
        Path line = new Path(), area = new Path();
        for (int i = 0; i < v.length; i++) {
            float x = w * i / (float) (v.length - 1);
            float y = h - h * (v[i] - min) / (max - min);
            if (i == 0) {
                line.moveTo(x, y);
                area.moveTo(x, h);
                area.lineTo(x, y);
            } else {
                line.lineTo(x, y);
                area.lineTo(x, y);
            }
        }
        area.lineTo(w, h);
        area.close();
        Canvas c = new Canvas(bmp);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(AREA);
        c.drawPath(area, fill);
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setColor(LINE);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(h / 45f);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(line, stroke);
        return bmp;
    }
}
