package com.velos.iosdarklauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

public class BatteryRingView extends View {
    private int level = 85;
    private boolean charging = false;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    public BatteryRingView(Context ctx) {
        super(ctx);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setColor(0xFF282832);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);

        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);

        textPaint.setColor(0xFFF5F5F7);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));

        subPaint.setColor(0xFF8E8E98);
        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
    }

    public void setBattery(int pct, boolean isCharging) {
        this.level = Math.max(0, Math.min(100, pct));
        this.charging = isCharging;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float size = Math.min(w, h);
        float stroke = Math.max(8f, size * 0.11f);
        float pad = stroke / 2f + 4f;
        oval.set((w - size) / 2f + pad, (h - size) / 2f + pad, (w + size) / 2f - pad, (h + size) / 2f - pad);

        trackPaint.setStrokeWidth(stroke);
        arcPaint.setStrokeWidth(stroke);
        int color = charging ? 0xFF30D158 : (level <= 15 ? 0xFFFF453A : (level <= 35 ? 0xFFFF9F0A : 0xFF30D158));
        arcPaint.setColor(color);

        canvas.drawArc(oval, 0, 360, false, trackPaint);
        float sweep = 360f * (level / 100f);
        canvas.drawArc(oval, -90, sweep, false, arcPaint);

        textPaint.setTextSize(size * 0.25f);
        subPaint.setTextSize(size * 0.115f);
        float cx = w / 2f;
        float cy = h / 2f + textPaint.getTextSize() * 0.2f;
        canvas.drawText(level + "%", cx, cy, textPaint);
        canvas.drawText(charging ? "CHARGING" : "BATTERY", cx, cy + subPaint.getTextSize() * 1.45f, subPaint);
    }
}
