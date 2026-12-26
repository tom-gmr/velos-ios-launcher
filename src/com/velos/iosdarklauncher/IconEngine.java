package com.velos.iosdarklauncher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.LruCache;

/**
 * Dynamically converts any installed Android app icon into an iOS 18 Dark squircle,
 * iOS 18 Tinted monochrome-accent squircle, or pure OLED black icon with rim sheen.
 */
public class IconEngine {
    private final PackageManager pm;
    private final LruCache<String, Bitmap> cache;

    public IconEngine(Context ctx) {
        this.pm = ctx.getPackageManager();
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024);
        int cacheKb = Math.max(4096, Math.min(24576, maxKb / 8));
        this.cache = new LruCache<String, Bitmap>(cacheKb) {
            @Override
            protected int sizeOf(String key, Bitmap bmp) {
                return bmp.getByteCount() / 1024;
            }
        };
    }

    public void clearCache() {
        cache.evictAll();
    }

    public Bitmap getIcon(AppEntry entry, int sizePx, String mode, int tintColor) {
        String key = entry.packageName + ":" + entry.activityName + ":" + sizePx + ":" + mode + ":" + tintColor;
        Bitmap cached = cache.get(key);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }

        Drawable raw = null;
        try {
            raw = pm.getActivityIcon(entry.component);
        } catch (Throwable ignored) {}
        if (raw == null) {
            try {
                raw = pm.getApplicationIcon(entry.packageName);
            } catch (Throwable ignored) {}
        }

        Bitmap rendered = renderIosSquircle(raw, sizePx, mode, tintColor);
        cache.put(key, rendered);
        return rendered;
    }

    private Bitmap renderIosSquircle(Drawable raw, int size, String mode, int tintColor) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);

        float radius = size * 0.235f; // Authentic iOS 18 squircle corner ratio
        RectF bounds = new RectF(1f, 1f, size - 1f, size - 1f);
        Path clip = new Path();
        clip.addRoundRect(bounds, radius, radius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(clip);

        // 1. Draw iOS 18 dark obsidian background gradient
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (Prefs.MODE_OLED.equals(mode)) {
            bg.setColor(0xFF050507);
        } else if (Prefs.MODE_TINTED.equals(mode)) {
            bg.setShader(new LinearGradient(0, 0, 0, size, 0xFF1A1A20, 0xFF0C0C10, Shader.TileMode.CLAMP));
        } else {
            bg.setShader(new LinearGradient(0, 0, 0, size, 0xFF1D1D24, 0xFF0E0E12, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, size, size, bg);

        // 2. Render source app logo nicely centered with padding
        if (raw != null) {
            boolean usedFg = false;
            int innerSize = Math.round(size * 0.72f);
            int pad = (size - innerSize) / 2;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && raw instanceof AdaptiveIconDrawable) {
                Drawable fg = ((AdaptiveIconDrawable) raw).getForeground();
                if (fg != null) {
                    Bitmap fgBmp = drawableToBitmap(fg, Math.round(size * 1.12f));
                    drawStyledGlyph(canvas, fgBmp, size, mode, tintColor, true);
                    fgBmp.recycle();
                    usedFg = true;
                }
            }

            if (!usedFg) {
                Bitmap full = drawableToBitmap(raw, innerSize);
                if (Prefs.MODE_TINTED.equals(mode)) {
                    drawStyledGlyph(canvas, full, size, mode, tintColor, false);
                } else if (Prefs.MODE_OLED.equals(mode)) {
                    drawStyledGlyph(canvas, full, size, mode, tintColor, false);
                } else {
                    // iOS 18 Dark: slight contrast boost & rounded inner mask
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                    ColorMatrix cm = new ColorMatrix();
                    cm.setSaturation(1.08f);
                    p.setColorFilter(new ColorMatrixColorFilter(cm));
                    RectF inner = new RectF(pad, pad, pad + innerSize, pad + innerSize);
                    Path innerClip = new Path();
                    float ir = innerSize * 0.22f;
                    innerClip.addRoundRect(inner, ir, ir, Path.Direction.CW);
                    canvas.save();
                    canvas.clipPath(innerClip);
                    canvas.drawBitmap(full, null, inner, p);
                    canvas.restore();
                }
                full.recycle();
            }
        }

        canvas.restore();

        // 3. Subtle iOS specular glass rim highlight around the squircle edge
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1.5f, size * 0.015f));
        if (Prefs.MODE_TINTED.equals(mode)) {
            int softTint = Color.argb(95, Color.red(tintColor), Color.green(tintColor), Color.blue(tintColor));
            rim.setShader(new LinearGradient(0, 0, 0, size, softTint, 0x22FFFFFF, Shader.TileMode.CLAMP));
        } else if (Prefs.MODE_OLED.equals(mode)) {
            rim.setColor(0xFF282830);
        } else {
            rim.setShader(new LinearGradient(0, 0, 0, size, 0x45FFFFFF, 0x10FFFFFF, Shader.TileMode.CLAMP));
        }
        canvas.drawRoundRect(bounds, radius, radius, rim);

        return out;
    }

    private void drawStyledGlyph(Canvas canvas, Bitmap src, int size, String mode, int tintColor, boolean isAdaptiveFg) {
        int drawW = isAdaptiveFg ? Math.round(size * 0.96f) : Math.round(size * 0.68f);
        int left = (size - drawW) / 2;
        int top = (size - drawW) / 2;
        RectF dst = new RectF(left, top, left + drawW, top + drawW);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (Prefs.MODE_TINTED.equals(mode) || Prefs.MODE_OLED.equals(mode)) {
            // Convert glyph to crisp tinted iOS 18 monochrome silhouette/highlights
            int tr = Color.red(tintColor);
            int tg = Color.green(tintColor);
            int tb = Color.blue(tintColor);
            if (isAdaptiveFg) {
                // Keep icon alpha mask & tint proportionally
                p.setColorFilter(new PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN));
            } else {
                // High-contrast luminance matrix tinted toward chosen swatch
                ColorMatrix lum = new ColorMatrix(new float[]{
                    0.299f * (tr / 255f), 0.587f * (tr / 255f), 0.114f * (tr / 255f), 0, 12,
                    0.299f * (tg / 255f), 0.587f * (tg / 255f), 0.114f * (tg / 255f), 0, 12,
                    0.299f * (tb / 255f), 0.587f * (tb / 255f), 0.114f * (tb / 255f), 0, 12,
                    0, 0, 0, 1, 0
                });
                p.setColorFilter(new ColorMatrixColorFilter(lum));
                // Soft inner squircle clip so legacy square icons stay refined
                Path ic = new Path();
                ic.addRoundRect(dst, drawW * 0.22f, drawW * 0.22f, Path.Direction.CW);
                canvas.save();
                canvas.clipPath(ic);
                canvas.drawBitmap(src, null, dst, p);
                canvas.restore();
                return;
            }
        } else {
            // Vibrant iOS 18 Dark adaptive foreground slightly brightened
            ColorMatrix boost = new ColorMatrix();
            boost.setSaturation(1.15f);
            p.setColorFilter(new ColorMatrixColorFilter(boost));
        }

        canvas.drawBitmap(src, null, dst, p);
    }

    private Bitmap drawableToBitmap(Drawable d, int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        d.setBounds(0, 0, size, size);
        d.draw(c);
        return bmp;
    }
}
