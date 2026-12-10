package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;

/** Filigrane NASTA PAINT : activé par défaut, réglage caché. */
public class Watermark {
    private static final String P = "nasta_wm";

    public static boolean isOn(Context c) {
        return c.getSharedPreferences(P, 0).getBoolean("on", true);
    }

    public static boolean toggle(Context c) {
        boolean v = !isOn(c);
        c.getSharedPreferences(P, 0).edit().putBoolean("on", v).apply();
        return v;
    }

    public static Bitmap apply(Context c, Bitmap src) {
        if (src == null || !isOn(c)) return src;
        Bitmap out = src.isMutable() ? src : src.copy(Bitmap.Config.ARGB_8888, true);
        if (out == null) return src;
        Canvas cv = new Canvas(out);
        float w = out.getWidth(), h = out.getHeight();
        float u = Math.min(w, h) / 40f;
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        t.setTextSize(u * 1.7f);
        t.setColor(0xDDFFFFFF);
        t.setShadowLayer(u * 0.35f, 0, 0, 0xCC000000);
        String s = "Nasta Paint ";
        float x = w - u - t.measureText(s);
        float y = h - u;
        cv.drawText(s, x, y, t);
        Bitmap logo = BitmapFactory.decodeResource(c.getResources(), R.mipmap.nasta_icon);
        if (logo != null) {
            float ic = u * 2.6f;
            Rect d = new Rect((int) (x - ic - u * 0.5f), (int) (y - ic * 0.85f),
                    (int) (x - u * 0.5f), (int) (y + ic * 0.15f));
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            p.setAlpha(220);
            cv.drawBitmap(logo, null, d, p);
        }
        return out;
    }
}
