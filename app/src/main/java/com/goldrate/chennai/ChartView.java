package com.goldrate.chennai;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** 22K price graph with grid, axis labels and a touch tooltip showing 24K and 22K for that day. */
public class ChartView extends View {
    private String[] dates = new String[0];
    private int[] g24 = new int[0], g22 = new int[0];
    private boolean longRange;
    private int hover = -1;
    private final float dp;
    private final Paint line, area, grid, text, tipBg, tipBorder, dot, cursor;

    public ChartView(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(Render.LINE);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * dp);
        line.setStrokeJoin(Paint.Join.ROUND);
        area = new Paint(Paint.ANTI_ALIAS_FLAG);
        area.setColor(Render.AREA);
        grid = new Paint();
        grid.setColor(Render.GRID);
        grid.setStrokeWidth(dp);
        text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(Render.MUTED);
        text.setTextSize(11 * dp);
        tipBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        tipBg.setColor(0xFF0F1A24);
        tipBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        tipBorder.setColor(Render.LINE);
        tipBorder.setStyle(Paint.Style.STROKE);
        tipBorder.setStrokeWidth(dp);
        dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(Render.FG);
        dot.setStyle(Paint.Style.STROKE);
        dot.setStrokeWidth(2 * dp);
        cursor = new Paint();
        cursor.setColor(0xFFCFD3D8);
        cursor.setStrokeWidth(dp);
    }

    void setData(String[] d, int[] a24, int[] a22, boolean isLongRange) {
        dates = d;
        g24 = a24;
        g22 = a22;
        longRange = isLongRange;
        hover = -1;
        invalidate();
    }

    private float left() { return 4 * dp; }
    private float right() { return getWidth() - 66 * dp; }
    private float top() { return 8 * dp; }
    private float bottom() { return getHeight() - 24 * dp; }

    private float xAt(int i) {
        return left() + (right() - left()) * i / (float) Math.max(g22.length - 1, 1);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (g22.length < 2) {
            text.setTextAlign(Paint.Align.CENTER);
            c.drawText("Loading price history\u2026", getWidth() / 2f, getHeight() / 2f, text);
            return;
        }
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int v : g22) {
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        float pad = Math.max((hi - lo) * 0.12f, 50f);
        float min = lo - pad, max = hi + pad;
        float L = left(), R = right(), T = top(), B = bottom();

        text.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < 4; i++) {
            float y = T + (B - T) * i / 3f;
            c.drawLine(L, y, R, y, grid);
            c.drawText(Render.inr(Math.round(max - (max - min) * i / 3f)), R + 6 * dp, y + 4 * dp, text);
        }

        Path p = new Path(), a = new Path();
        float[] ys = new float[g22.length];
        for (int i = 0; i < g22.length; i++) {
            float x = xAt(i);
            ys[i] = B - (B - T) * (g22[i] - min) / (max - min);
            if (i == 0) {
                p.moveTo(x, ys[i]);
                a.moveTo(x, B);
                a.lineTo(x, ys[i]);
            } else {
                p.lineTo(x, ys[i]);
                a.lineTo(x, ys[i]);
            }
        }
        a.lineTo(xAt(g22.length - 1), B);
        a.close();
        c.drawPath(a, area);
        c.drawPath(p, line);

        DateTimeFormatter xf = DateTimeFormatter.ofPattern(longRange ? "MMM ''yy" : "dd MMM", Locale.ENGLISH);
        int[] idx = {0, g22.length / 2, g22.length - 1};
        Paint.Align[] al = {Paint.Align.LEFT, Paint.Align.CENTER, Paint.Align.RIGHT};
        for (int k = 0; k < 3; k++) {
            text.setTextAlign(al[k]);
            c.drawText(LocalDate.parse(dates[idx[k]]).format(xf), xAt(idx[k]), B + 16 * dp, text);
        }

        if (hover >= 0 && hover < g22.length) {
            float hx = xAt(hover), hy = ys[hover];
            c.drawLine(hx, T, hx, B, cursor);
            c.drawCircle(hx, hy, 4.5f * dp, tipBg);
            c.drawCircle(hx, hy, 4.5f * dp, dot);
            float tw = 140 * dp, th = 58 * dp;
            float tx = hx < (L + R) / 2 ? hx + 10 * dp : hx - tw - 10 * dp;
            RectF r = new RectF(tx, T + 4 * dp, tx + tw, T + 4 * dp + th);
            c.drawRoundRect(r, 6 * dp, 6 * dp, tipBg);
            c.drawRoundRect(r, 6 * dp, 6 * dp, tipBorder);
            text.setTextAlign(Paint.Align.LEFT);
            String day = LocalDate.parse(dates[hover])
                    .format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH));
            c.drawText(day, tx + 8 * dp, r.top + 16 * dp, text);
            int old = text.getColor();
            text.setColor(Render.FG);
            text.setFakeBoldText(true);
            c.drawText("24K: " + Render.inr(g24[hover]), tx + 8 * dp, r.top + 33 * dp, text);
            c.drawText("22K: " + Render.inr(g22[hover]), tx + 8 * dp, r.top + 50 * dp, text);
            text.setFakeBoldText(false);
            text.setColor(old);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (g22.length < 2) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                getParent().requestDisallowInterceptTouchEvent(true);   // don't let the page scroll
                float f = (e.getX() - left()) / Math.max(right() - left(), 1f);
                int i = Math.round(f * (g22.length - 1));
                hover = Math.max(0, Math.min(g22.length - 1, i));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                performClick();
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
