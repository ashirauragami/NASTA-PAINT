package com.virtixstudio.nastapaint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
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
        float u = Math.min(w, h) / 50f;
        final String name = "NASTA PAINT";


        // 2) Pastille en bas à droite : logo rond + nom, lisible sur n'importe quel fond
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        t.setTextSize(u * 1.5f);
        t.setLetterSpacing(0.12f);
        t.setColor(0xFFFFFFFF);
        t.setShadowLayer(u * 0.25f, 0, u * 0.08f, 0xCC000000);
        float tw = t.measureText(name);
        float ic = u * 2.4f, pad = u * 0.6f, gap = u * 0.7f, padR = u * 1.1f;
        float bw = pad + ic + gap + tw + padR;
        float bh = ic + pad * 2f;
        float right = w - u, bottom = h - u;
        RectF r = new RectF(right - bw, bottom - bh, right, bottom);

        Bitmap logo = BitmapFactory.decodeResource(c.getResources(), R.mipmap.nasta_icon);
        if (logo != null) {
            float ix = r.left + pad, iy = r.top + pad;
            Path circle = new Path();
            circle.addCircle(ix + ic / 2f, iy + ic / 2f, ic / 2f, Path.Direction.CW);
            cv.save();
            cv.clipPath(circle);
            Rect d = new Rect((int) ix, (int) iy, (int) (ix + ic), (int) (iy + ic));
            cv.drawBitmap(logo, null, d, new Paint(Paint.FILTER_BITMAP_FLAG));
            cv.restore();
        }
        float ty = r.centerY() - (t.ascent() + t.descent()) / 2f;
        cv.drawText(name, r.left + pad + ic + gap, ty, t);
        return out;
    }
}
